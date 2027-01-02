-- Rollback ONLY if a confirmed regression requires it; not a pending migration.
-- Restores the exact prior round selection function. No room, score, account or purchase rows are changed.
create or replace function tahti_competition.start_round(p_id uuid,p_phase text) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; t timestamptz:=clock_timestamp()+interval '3 seconds';
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.format='clubs' and exists(select 1 from tahti_competition.players p where p.room_id=p_id and not exists(select 1 from public.club_members m where m.user_id=p.user_id and m.club_id=case p.side when 0 then r.host_club else r.guest_club end)) then raise exception 'circuit_wrong_club';end if;
 insert into tahti_competition.castles values(p_id,0,0,80,0),(p_id,1,-1,60,0),(p_id,2,1,80,0)
  on conflict(room_id,slot) do update set owner=excluded.owner,health=excluded.health,captures=0;
 update tahti_competition.rooms set status='playing',phase=p_phase,phase_no=phase_no+1,overtime=case when p_phase='final' then overtime+1 else 0 end,
  starts_at=t,ends_at=t+make_interval(secs=>case p_phase when 'final' then 10 when 'mind' then 60 when 'castles' then case when r.format='clubs' then 120 else 90 end else 60 end),
  turn_deadline=t+interval '15 seconds',
  turn_user=(select user_id from tahti_competition.players where room_id=p_id and side=case when r.round_no%2=1 then 0 else 1 end order by joined_at limit 1),
  letters=tahti_competition.letters(r.language),
  target=(case when r.language='en' then array['a','s','t','m'] else array['a','k','s','m'] end)[1+floor(random()*4)::int],
  score0=0,score1=0,flags0=0,flags1=0,last_word='',last_action='round_start',event_seq=event_seq+1 where id=p_id;
end $$;
revoke all on function tahti_competition.start_round(uuid,text) from public,anon,authenticated;
