-- Unify legacy compare-and-set expiry with the authoritative turn rules.
-- Sudden-death timeout must finalize stats using the same idempotent path as a valid word.
CREATE OR REPLACE FUNCTION public.claim_turn_timeout(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  r public.game_rooms;
  timed_out_player uuid;
  penalty integer;
  next_player uuid;
  reconnect_winner uuid;
  previous_round integer;
begin
  if auth.uid() is null then raise exception 'unauthorized'; end if;

  select * into r
  from public.game_rooms
  where id=p_room_id
  for update;

  if r.id is null then raise exception 'room_not_found'; end if;
  if auth.uid()<>r.host_id and (r.guest_id is null or auth.uid()<>r.guest_id) then
    raise exception 'not_participant';
  end if;
  if r.status not in ('playing','final','sudden_death') then return r; end if;

  if not r.is_bot
     and r.disconnected_player_id is not null
     and r.reconnect_deadline is not null then
    if r.reconnect_deadline <= clock_timestamp() then
      reconnect_winner := case
        when r.disconnected_player_id=r.host_id then r.guest_id
        else r.host_id
      end;
      return public.sonharf_finish_room(r.id,reconnect_winner,false,'reconnect_timeout');
    end if;

    if r.disconnected_player_id=r.current_player_id then
      return r;
    end if;
  end if;

  if r.turn_deadline is null or r.turn_deadline>=clock_timestamp() then return r; end if;

  timed_out_player:=r.current_player_id;
  penalty:=case when r.status='final' then 2 else 1 end;

  if r.status='sudden_death' then
    update public.game_rooms
    set status='finished',
        winner_id=case
          when r.is_bot and timed_out_player=r.host_id then null
          when timed_out_player=r.host_id then r.guest_id
          else r.host_id
        end,
        winner_is_bot=(r.is_bot and timed_out_player=r.host_id),
        finished_at=clock_timestamp(),
        turn_deadline=null,
        bot_turn=false,
        last_event='turn_expired',
        last_event_player_id=timed_out_player
    where id=r.id
    returning * into r;
    return public.sonharf_apply_finish(r.id);
  end if;

  if timed_out_player=r.host_id then
    update public.game_rooms
    set host_score=host_score-penalty,
        host_streak=0
    where id=r.id;
  elsif timed_out_player=r.guest_id then
    update public.game_rooms
    set guest_score=guest_score-penalty,
        guest_streak=0
    where id=r.id;
  end if;

  if r.game_mode<>'expert' and r.status='playing' then
    update public.game_rooms
    set host_round_score=host_round_score-case when timed_out_player=host_id then penalty else 0 end,
        guest_round_score=guest_round_score-case when timed_out_player=guest_id then penalty else 0 end
    where id=r.id;
    previous_round:=r.round_no;
    r:=private.sonharf_consume_missed_slot_v1(r.id,timed_out_player);
    if r.status<>'playing' or r.round_no<>previous_round then return r; end if;
  end if;

  if r.is_bot and timed_out_player=r.host_id then
    if r.guest_round_words>=10 and r.host_round_words<10 then
      update public.game_rooms
      set current_player_id=host_id,
          bot_turn=false,
          turn_deadline=public.sonharf_turn_deadline_for_round_v1(r.round_no),
          last_event='turn_expired',
          last_event_player_id=timed_out_player,
          final_moves_remaining=case
            when r.status='final' and final_moves_remaining>0 then final_moves_remaining-1
            else final_moves_remaining
          end
      where id=r.id
      returning * into r;
    else
      update public.game_rooms
      set current_player_id=null,
          bot_turn=true,
          turn_deadline=null,
          last_event='turn_expired',
          last_event_player_id=timed_out_player,
          final_moves_remaining=case
            when r.status='final' and final_moves_remaining>0 then final_moves_remaining-1
            else final_moves_remaining
          end
      where id=r.id
      returning * into r;
    end if;
  else
    next_player:=case
      when timed_out_player=r.host_id then r.guest_id
      else r.host_id
    end;
    if next_player=r.host_id and r.host_round_words>=10 then next_player:=r.guest_id; end if;
    if next_player=r.guest_id and r.guest_round_words>=10 then next_player:=r.host_id; end if;
    update public.game_rooms
    set current_player_id=next_player,
        bot_turn=false,
        turn_deadline=public.sonharf_turn_deadline_for_round_v1(r.round_no),
        last_event='turn_expired',
        last_event_player_id=timed_out_player,
        final_moves_remaining=case
          when r.status='final' and final_moves_remaining>0 then final_moves_remaining-1
          else final_moves_remaining
        end
    where id=r.id
    returning * into r;
  end if;

  return r;
end
$function$
;
CREATE OR REPLACE FUNCTION public.claim_turn_timeout_v2(
  p_room_id uuid, p_expected_player_id uuid, p_expected_deadline timestamptz
) RETURNS public.game_rooms
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE r public.game_rooms;
BEGIN
  IF auth.uid() IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF auth.uid() <> r.host_id AND (r.guest_id IS NULL OR auth.uid() <> r.guest_id) THEN
    RAISE EXCEPTION 'not_participant';
  END IF;
  IF r.current_player_id IS DISTINCT FROM p_expected_player_id
     OR r.turn_deadline IS DISTINCT FROM p_expected_deadline THEN
    RETURN r;
  END IF;
  RETURN public.claim_turn_timeout(p_room_id);
END
$function$;
REVOKE ALL ON FUNCTION public.claim_turn_timeout_v2(uuid,uuid,timestamptz) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.claim_turn_timeout_v2(uuid,uuid,timestamptz) TO authenticated;
