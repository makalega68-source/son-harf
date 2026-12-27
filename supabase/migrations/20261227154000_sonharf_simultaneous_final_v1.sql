-- Explicit per-room opt-in: old app versions keep the existing third-round flow.
-- Final words stay in a private table until the same server deadline closes both entries.
ALTER TABLE public.game_rooms
  ADD COLUMN IF NOT EXISTS final_v1_host_ready boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS final_v1_guest_ready boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS final_v1_start_at timestamptz,
  ADD COLUMN IF NOT EXISTS final_v1_host_locked boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS final_v1_guest_locked boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS final_v1_host_word text,
  ADD COLUMN IF NOT EXISTS final_v1_guest_word text;

CREATE TABLE private.sonharf_final_v1 (
  room_id uuid PRIMARY KEY REFERENCES public.game_rooms(id) ON DELETE CASCADE,
  prompt text NOT NULL CHECK(char_length(prompt)=1),
  host_word text,
  guest_word text,
  host_attempts integer NOT NULL DEFAULT 0,
  guest_attempts integer NOT NULL DEFAULT 0
);
ALTER TABLE private.sonharf_final_v1 ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON private.sonharf_final_v1 FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.register_sonharf_final_v1(p_room_id uuid)
RETURNS public.game_rooms LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $fn$
DECLARE r public.game_rooms; u uuid:=auth.uid();
BEGIN
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF u IS NULL OR (u<>r.host_id AND u IS DISTINCT FROM r.guest_id) THEN RAISE EXCEPTION 'not_participant'; END IF;
  IF r.status NOT IN ('waiting','playing') OR r.round_no>=3 THEN RETURN r; END IF;
  IF (u=r.host_id AND r.final_v1_host_ready) OR (u=r.guest_id AND r.final_v1_guest_ready) THEN RETURN r; END IF;
  UPDATE public.game_rooms SET
    final_v1_host_ready=final_v1_host_ready OR u=host_id,
    final_v1_guest_ready=final_v1_guest_ready OR coalesce(u=guest_id,false)
  WHERE id=r.id RETURNING * INTO r;
  RETURN r;
END $fn$;

-- The trigger is ordered after the existing round preparation/action triggers.
-- It intercepts only the transition from round two to three at exactly 1–1.
CREATE OR REPLACE FUNCTION private.sonharf_final_transition_v1()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $fn$
DECLARE letter text; rival_word text;
BEGIN
  IF OLD.final_v1_start_at IS NOT NULL THEN
    -- Do not let a legacy pause/resume, bot retry or turn reset extend the common window.
    IF OLD.status='sudden_death' AND NEW.status NOT IN ('finished','cancelled') THEN
      NEW.status:=OLD.status;
      NEW.turn_deadline:=OLD.turn_deadline;
      NEW.current_player_id:=OLD.current_player_id;
      NEW.bot_turn:=false;
      NEW.final_v1_start_at:=OLD.final_v1_start_at;
    END IF;
    RETURN NEW;
  END IF;
  IF OLD.round_no=2 AND NEW.round_no=3 AND NEW.status IN ('playing','sudden_death')
     AND NEW.host_rounds=1 AND NEW.guest_rounds=1
     AND NEW.final_v1_host_ready AND (NEW.is_bot OR NEW.final_v1_guest_ready) THEN
    letter := (ARRAY['a','b','d','k','m','s','t'])[1+floor(random()*7)::int];
    -- A bot's word is committed in advance and never chosen in response to the player's word.
    IF NEW.is_bot THEN
      SELECT d.normalized_word INTO rival_word FROM public.dictionary_words d
      WHERE d.language=NEW.language AND d.active AND d.normalized_word LIKE letter||'%'
        AND char_length(d.normalized_word) BETWEEN 4 AND 8
        AND public.sonharf_bot_word_allowed(NEW.language,d.normalized_word)
        AND NOT EXISTS (SELECT 1 FROM public.game_words w WHERE w.room_id=NEW.id AND w.normalized_word=d.normalized_word)
      ORDER BY hashtextextended(d.normalized_word,hashtextextended(NEW.id::text,0)) LIMIT 1;
    END IF;
    INSERT INTO private.sonharf_final_v1(room_id,prompt,guest_word)
    VALUES(NEW.id,letter,rival_word);
    NEW.status:='sudden_death';
    NEW.final_v1_start_at:=clock_timestamp()+interval '10 seconds';
    NEW.turn_deadline:=NEW.final_v1_start_at+interval '10 seconds';
    NEW.current_player_id:=NEW.host_id;
    NEW.bot_turn:=false;
    NEW.disconnected_player_id:=NULL;
    NEW.reconnect_deadline:=NULL;
    NEW.final_v1_host_locked:=false;
    NEW.final_v1_guest_locked:=false;
    NEW.last_event:='simultaneous_final_started';
    NEW.last_event_player_id:=NULL;
    NEW.action_seq:=OLD.action_seq+1;
  END IF;
  RETURN NEW;
END $fn$;
CREATE TRIGGER zzz_sonharf_final_transition_v1 BEFORE UPDATE ON public.game_rooms
FOR EACH ROW EXECUTE FUNCTION private.sonharf_final_transition_v1();

-- No arrival-time tie-breaker: equal lengths (including both missing) are a draw.
CREATE OR REPLACE FUNCTION private.sonharf_final_resolve_v1(p_room_id uuid)
RETURNS public.game_rooms LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $fn$
DECLARE r public.game_rooms; f private.sonharf_final_v1; h int; g int; winner uuid; bot_won boolean;
BEGIN
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF r.status<>'sudden_death' OR r.final_v1_start_at IS NULL OR r.turn_deadline>clock_timestamp() THEN RETURN r; END IF;
  SELECT * INTO STRICT f FROM private.sonharf_final_v1 WHERE room_id=r.id;
  h:=coalesce(char_length(f.host_word),0); g:=coalesce(char_length(f.guest_word),0);
  winner:=CASE WHEN h>g THEN r.host_id WHEN g>h AND NOT r.is_bot THEN r.guest_id END;
  bot_won:=r.is_bot AND g>h;
  UPDATE public.profiles SET
    total_rounds=total_rounds+1,
    rounds_won=rounds_won+CASE WHEN id=winner THEN 1 ELSE 0 END,
    valid_words=valid_words+CASE WHEN (id=r.host_id AND h>0) OR (id=r.guest_id AND g>0) THEN 1 ELSE 0 END
  WHERE id=r.host_id OR (NOT r.is_bot AND id=r.guest_id);
  UPDATE public.game_rooms SET
    final_v1_host_word=f.host_word, final_v1_guest_word=f.guest_word,
    final_v1_host_locked=h>0, final_v1_guest_locked=g>0,
    host_rounds=host_rounds+CASE WHEN h>g THEN 1 ELSE 0 END,
    guest_rounds=guest_rounds+CASE WHEN g>h THEN 1 ELSE 0 END,
    action_seq=action_seq+1
  WHERE id=r.id;
  RETURN public.sonharf_finish_room(r.id,winner,bot_won,'simultaneous_final_finished');
END $fn$;

CREATE OR REPLACE FUNCTION public.get_sonharf_final_v1(p_room_id uuid)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $fn$
DECLARE r public.game_rooms; u uuid:=auth.uid(); now_at timestamptz;
BEGIN
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF u IS NULL OR (u<>r.host_id AND u IS DISTINCT FROM r.guest_id) THEN RAISE EXCEPTION 'not_participant'; END IF;
  IF r.final_v1_start_at IS NULL THEN RAISE EXCEPTION 'final_not_active'; END IF;
  r:=private.sonharf_final_resolve_v1(r.id);
  now_at:=clock_timestamp();
  RETURN jsonb_build_object(
    'room',to_jsonb(r),
    'prompt',CASE WHEN now_at>=r.final_v1_start_at THEN (SELECT prompt FROM private.sonharf_final_v1 WHERE room_id=r.id) END,
    'prep_ms',greatest(0,(extract(epoch from (r.final_v1_start_at-now_at))*1000)::bigint),
    'remaining_ms',CASE WHEN r.status='sudden_death' THEN greatest(0,(extract(epoch from (r.turn_deadline-greatest(now_at,r.final_v1_start_at)))*1000)::bigint) ELSE 0 END
  );
END $fn$;

CREATE OR REPLACE FUNCTION public.submit_sonharf_final_v1(p_room_id uuid,p_word text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $fn$
DECLARE r public.game_rooms; f private.sonharf_final_v1; u uuid:=auth.uid(); clean text; own_word text; n int; reason text;
BEGIN
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF u IS NULL OR (u<>r.host_id AND u IS DISTINCT FROM r.guest_id) THEN RAISE EXCEPTION 'not_participant'; END IF;
  IF r.final_v1_start_at IS NULL THEN RAISE EXCEPTION 'final_not_active'; END IF;
  r:=private.sonharf_final_resolve_v1(r.id);
  IF r.status<>'sudden_death' THEN RETURN jsonb_build_object('room',to_jsonb(r),'accepted',false,'reason','turn_expired'); END IF;
  IF clock_timestamp()<r.final_v1_start_at THEN RETURN jsonb_build_object('room',to_jsonb(r),'accepted',false,'reason','preparing'); END IF;
  SELECT * INTO STRICT f FROM private.sonharf_final_v1 WHERE room_id=r.id;
  clean:=public.normalize_game_word(r.language,coalesce(p_word,''));
  own_word:=CASE WHEN u=r.host_id THEN f.host_word ELSE f.guest_word END;
  IF own_word IS NOT NULL THEN RETURN jsonb_build_object('room',to_jsonb(r),'accepted',clean=own_word,'reason','already_locked'); END IF;
  n:=CASE WHEN u=r.host_id THEN f.host_attempts ELSE f.guest_attempts END;
  IF n>=6 THEN RETURN jsonb_build_object('room',to_jsonb(r),'accepted',false,'reason','attempt_limit'); END IF;
  UPDATE private.sonharf_final_v1 SET
    host_attempts=host_attempts+CASE WHEN u=r.host_id THEN 1 ELSE 0 END,
    guest_attempts=guest_attempts+CASE WHEN u=r.host_id THEN 0 ELSE 1 END WHERE room_id=r.id;
  IF clean IS NULL OR char_length(clean) NOT BETWEEN 2 AND 40 OR NOT public.sonharf_word_allowed(r.language,clean) THEN reason:='not_in_dictionary';
  ELSIF left(clean,1)<>f.prompt THEN reason:='wrong_start_letter';
  ELSIF EXISTS(SELECT 1 FROM public.game_words WHERE room_id=r.id AND normalized_word=clean) THEN reason:='word_already_used';
  END IF;
  IF reason IS NOT NULL THEN RETURN jsonb_build_object('room',to_jsonb(r),'accepted',false,'reason',reason); END IF;
  -- The lock and deadline are checked again after validation: a slow validation cannot buy time.
  IF clock_timestamp()>=r.turn_deadline THEN
    r:=private.sonharf_final_resolve_v1(r.id);
    RETURN jsonb_build_object('room',to_jsonb(r),'accepted',false,'reason','turn_expired');
  END IF;
  UPDATE private.sonharf_final_v1 SET
    host_word=CASE WHEN u=r.host_id THEN clean ELSE host_word END,
    guest_word=CASE WHEN u=r.host_id THEN guest_word ELSE clean END WHERE room_id=r.id;
  UPDATE public.game_rooms SET
    final_v1_host_locked=final_v1_host_locked OR u=host_id,
    final_v1_guest_locked=final_v1_guest_locked OR coalesce(u=guest_id,false),
    action_seq=action_seq+1
  WHERE id=r.id RETURNING * INTO r;
  RETURN jsonb_build_object('room',to_jsonb(r),'accepted',true,'reason','accepted');
END $fn$;

REVOKE ALL ON FUNCTION private.sonharf_final_transition_v1(),private.sonharf_final_resolve_v1(uuid) FROM PUBLIC,anon,authenticated;
REVOKE ALL ON FUNCTION public.register_sonharf_final_v1(uuid),public.get_sonharf_final_v1(uuid),public.submit_sonharf_final_v1(uuid,text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.register_sonharf_final_v1(uuid),public.get_sonharf_final_v1(uuid),public.submit_sonharf_final_v1(uuid,text) TO authenticated;

-- Fence old turn APIs during the final. The existing paths otherwise remain unchanged.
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
  if r.final_v1_start_at is not null then return private.sonharf_final_resolve_v1(r.id); end if;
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

CREATE OR REPLACE FUNCTION public.submit_word_v3(p_room_id uuid,p_word text)
RETURNS public.game_rooms LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public','private','pg_temp'
AS $fn$
DECLARE r public.game_rooms;
BEGIN
  SELECT * INTO r FROM public.game_rooms WHERE id=p_room_id FOR UPDATE;
  IF r.id IS NULL THEN RAISE EXCEPTION 'room_not_found'; END IF;
  IF auth.uid() IS NULL OR (auth.uid()<>r.host_id AND auth.uid() IS DISTINCT FROM r.guest_id) THEN RAISE EXCEPTION 'not_participant'; END IF;
  IF r.final_v1_start_at IS NOT NULL AND r.status='sudden_death' THEN RAISE EXCEPTION 'simultaneous_final_only'; END IF;
  RETURN public.submit_word_v3_core_v1(p_room_id,p_word);
END $fn$;

CREATE OR REPLACE FUNCTION public.switch_turn_after_failure(p_room_id uuid, p_reason text)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  r public.game_rooms;
  next_player uuid;
  previous_round integer;
begin
  select * into r from public.game_rooms where id=p_room_id for update;
  if r.id is null then raise exception 'room_not_found'; end if;
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if r.final_v1_start_at is not null and r.status='sudden_death' then raise exception 'simultaneous_final_only'; end if;
  if r.status not in ('playing', 'sudden_death') then raise exception 'room_not_playing'; end if;
  if r.turn_deadline is not null and r.turn_deadline < clock_timestamp() then
    raise exception 'turn_expired';
  end if;

  if r.is_bot then
    if auth.uid()<>r.host_id or r.bot_turn then raise exception 'not_your_turn'; end if;
  else
    if auth.uid()<>r.current_player_id then raise exception 'not_your_turn'; end if;
  end if;

  if r.status='sudden_death' then
    return public.sonharf_finish_room(
      r.id,
      case when r.is_bot then null
           else case when auth.uid()=r.host_id then r.guest_id else r.host_id end end,
      r.is_bot and auth.uid()=r.host_id,
      p_reason
    );
  end if;

  if auth.uid()=r.host_id then
    update public.game_rooms
    set host_score=host_score-1,
        host_round_score=host_round_score-1,
        host_streak=0
    where id=r.id;
  else
    update public.game_rooms
    set guest_score=guest_score-1,
        guest_round_score=guest_round_score-1,
        guest_streak=0
    where id=r.id;
  end if;

  if r.game_mode<>'expert' and r.status='playing' then
    previous_round:=r.round_no;
    r:=private.sonharf_consume_missed_slot_v1(r.id,auth.uid());
    if r.status<>'playing' or r.round_no<>previous_round then return r; end if;
  end if;

  if r.is_bot then
    if r.guest_round_words>=10 and r.host_round_words<10 then
      update public.game_rooms
      set current_player_id=host_id,
          bot_turn=false,
          turn_deadline=public.sonharf_turn_deadline_for_round_v1(r.round_no),
          last_event=p_reason,
          last_event_player_id=auth.uid()
      where id=r.id
      returning * into r;
    else
      update public.game_rooms
      set current_player_id=null,
          bot_turn=true,
          turn_deadline=null,
          last_event=p_reason,
          last_event_player_id=auth.uid()
      where id=r.id
      returning * into r;
    end if;
  else
    next_player:=case when auth.uid()=r.host_id then r.guest_id else r.host_id end;
    if next_player=r.host_id and r.host_round_words>=10 then next_player:=r.guest_id; end if;
    if next_player=r.guest_id and r.guest_round_words>=10 then next_player:=r.host_id; end if;
    update public.game_rooms
    set current_player_id=next_player,
        bot_turn=false,
        turn_deadline=public.sonharf_turn_deadline_for_round_v1(r.round_no),
        last_event=p_reason,
        last_event_player_id=auth.uid()
    where id=r.id
    returning * into r;
  end if;

  return r;
end
$function$
;

CREATE OR REPLACE FUNCTION public.bot_take_turn(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  r public.game_rooms;
begin
  select * into r from public.game_rooms where id=p_room_id;
  if r.id is null or not r.is_bot then raise exception 'not_bot_room'; end if;
  if auth.uid() is distinct from r.host_id then raise exception 'not_participant'; end if;
  if r.final_v1_start_at is not null then return private.sonharf_final_resolve_v1(r.id); end if;

  if r.game_mode='expert' then
    return public.bot_take_turn_expert_v1(p_room_id);
  end if;
  return public.bot_take_turn_normal_v1(p_room_id);
end
$function$
;

CREATE OR REPLACE FUNCTION public.resume_premier_bot_match_v1(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  r public.game_rooms;
begin
  if auth.uid() is null then raise exception 'unauthorized'; end if;
  select * into r from public.game_rooms where id=p_room_id for update;
  if r.id is null then raise exception 'room_not_found'; end if;
  if not r.is_bot or auth.uid()<>r.host_id then raise exception 'not_participant'; end if;
  if r.final_v1_start_at is not null then return private.sonharf_final_resolve_v1(r.id); end if;
  if r.status not in ('playing','final','sudden_death') then return r; end if;

  if r.bot_turn then
    return public.bot_take_turn(p_room_id);
  end if;

  if r.status<>'sudden_death'
     and r.host_round_words>=10
     and r.guest_round_words<10 then
    update public.game_rooms
    set current_player_id=null,
        bot_turn=true,
        turn_deadline=null
    where id=r.id
    returning * into r;
    return public.bot_take_turn(p_room_id);
  end if;

  update public.game_rooms
  set current_player_id=r.host_id,
      bot_turn=false,
      turn_deadline=public.sonharf_turn_deadline_for_round_v1(r.round_no)
  where id=r.id
  returning * into r;
  return r;
end
$function$
;

CREATE OR REPLACE FUNCTION public.pause_private_room(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare r public.game_rooms; remaining_ms bigint;
begin
  select * into r from public.game_rooms where id=p_room_id for update;
  if r.id is null then raise exception 'room_not_found'; end if;
  if auth.uid() is null or (auth.uid()<>r.host_id and auth.uid() is distinct from r.guest_id) then raise exception 'not_participant'; end if;
  if r.room_mode<>'private' then raise exception 'private_room_required'; end if;
  if r.final_v1_start_at is not null then return private.sonharf_final_resolve_v1(r.id); end if;
  if r.status='paused' then return r; end if;
  if r.status not in ('playing','final','sudden_death') then return r; end if;
  remaining_ms:=case when r.turn_deadline is null then null else greatest(0,(extract(epoch from (r.turn_deadline-now()))*1000)::bigint) end;
  update public.game_rooms set status='paused',paused_at=now(),paused_by=auth.uid(),paused_turn_player_id=current_player_id,paused_turn_remaining_ms=remaining_ms,turn_deadline=null,last_event='private_room_paused',last_event_player_id=auth.uid() where id=r.id returning * into r;
  return r;
end; $function$
;

CREATE OR REPLACE FUNCTION public.heartbeat_room(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare r public.game_rooms; me uuid:=auth.uid(); opp uuid; opp_seen timestamptz;
begin
 select * into r from public.game_rooms where id=p_room_id for update;
 if r.id is null then raise exception 'room_not_found'; end if;
 if me is null or (me<>r.host_id and me is distinct from r.guest_id) then raise exception 'not_participant'; end if;
 if r.final_v1_start_at is not null then return private.sonharf_final_resolve_v1(r.id); end if;
 if r.status='finished' then return r; end if;
 if me=r.host_id then update public.game_rooms set host_last_seen_at=now() where id=r.id; opp:=r.guest_id; opp_seen:=r.guest_last_seen_at;
 else update public.game_rooms set guest_last_seen_at=now() where id=r.id; opp:=r.host_id; opp_seen:=r.host_last_seen_at; end if;
 if r.is_bot then select * into r from public.game_rooms where id=r.id; return r; end if;
 if opp is not null and opp_seen is not null and opp_seen<now()-interval '12 seconds' then
   if r.disconnected_player_id is null then update public.game_rooms set disconnected_player_id=opp,reconnect_deadline=now()+interval '60 seconds',last_event='player_disconnected' where id=r.id returning * into r;
   elsif r.disconnected_player_id=opp and r.reconnect_deadline<now() then return public.sonharf_finish_room(r.id,me,false,'reconnect_timeout'); end if;
 elsif r.disconnected_player_id is not null then update public.game_rooms set disconnected_player_id=null,reconnect_deadline=null,last_event='player_reconnected' where id=r.id returning * into r;
 else select * into r from public.game_rooms where id=r.id; end if;
 return r;
end $function$
;

-- Forfeit and hint endpoints cannot bypass the shared-window result.
CREATE OR REPLACE FUNCTION public.forfeit_room(p_room_id uuid)
 RETURNS game_rooms
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
declare r public.game_rooms; me uuid:=auth.uid(); winner uuid; winbot boolean:=false;
begin
 select * into r from public.game_rooms where id=p_room_id for update;
 if r.id is null or me is null or (me<>r.host_id and me is distinct from r.guest_id) then raise exception 'not_participant'; end if;
 if r.final_v1_start_at is not null and r.status='sudden_death' and r.turn_deadline<=clock_timestamp() then
   return private.sonharf_final_resolve_v1(r.id);
 end if;
 if r.status not in ('playing','final','sudden_death','paused','quiz') or (not r.is_bot and r.guest_id is null) then return r; end if;
 if r.is_bot and me=r.host_id then winner:=null; winbot:=true; else winner:=case when me=r.host_id then r.guest_id else r.host_id end; end if;
 return public.sonharf_finish_room(r.id,winner,winbot,'forfeit');
end $function$
;
CREATE OR REPLACE FUNCTION private.claim_last_letter_fair_hint_v1(p_room_id uuid, p_min_used integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_me uuid := auth.uid();
  v_room public.game_rooms%rowtype;
  v_used integer;
  v_min integer := greatest(0,least(3,coalesce(p_min_used,0)));
begin
  if v_me is null then raise exception 'not_authenticated'; end if;
  select * into v_room from public.game_rooms where id=p_room_id for update;
  if not found or (v_me <> v_room.host_id and v_me is distinct from v_room.guest_id) then
    raise exception 'not_room_member';
  end if;
  if v_room.final_v1_start_at is not null and v_room.status='sudden_death' then raise exception 'final_hints_disabled'; end if;
  if v_room.is_bot then raise exception 'bot_hint_uses_existing_entitlement'; end if;
  if v_room.status not in ('playing','final','sudden_death') or v_room.current_player_id is distinct from v_me
    or v_room.turn_deadline is null or v_room.turn_deadline <= clock_timestamp() then raise exception 'not_your_turn'; end if;
  if v_min >= 3 then raise exception 'hint_limit_reached'; end if;
  insert into public.last_letter_hint_usage(room_id,user_id,used) values(p_room_id,v_me,v_min+1)
    on conflict(room_id,user_id) do update set used=greatest(public.last_letter_hint_usage.used,v_min)+1
      where greatest(public.last_letter_hint_usage.used,v_min)<3
    returning used into v_used;
  if v_used is null then raise exception 'hint_limit_reached'; end if;
  return jsonb_build_object('used',v_used,'left',3-v_used);
end;
$function$
;
