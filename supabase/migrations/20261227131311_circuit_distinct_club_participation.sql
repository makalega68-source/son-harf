-- Reject rollout if an existing club match would be affected.
set local lock_timeout = '3s';
lock table tahti_competition.rooms in share row exclusive mode;
do $guard$
begin
  if exists(select 1 from tahti_competition.rooms where format='clubs'
      and (status='playing' or (status='waiting' and created_at>now()-interval '15 minutes'))) then
    raise exception 'club_play_active_retry_migration';
  end if;
end $guard$;
-- Verified in isolated PostgreSQL acceptance run 52113664864.
-- Five distinct contributors per team; a player who contributed before leaving still counts.
-- No existing records are rewritten and no purchase or wallet logic is changed.
create or replace function tahti_competition.finish(p_id uuid,p_winner integer) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; p record; won boolean; wk date; inserted integer;
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.status='finished' then return;end if;
 update tahti_competition.rooms set status='finished',winner=p_winner,finished_at=clock_timestamp(),last_action='finish',event_seq=event_seq+1 where id=p_id;
 for p in select * from tahti_competition.players where room_id=p_id loop
  won:=p.side=p_winner;
  insert into tahti_competition.records(user_id,format,wins,losses,streak,best_streak)
   values(p.user_id,r.format,case when won then 1 else 0 end,case when p_winner>=0 and not won then 1 else 0 end,case when won then 1 else 0 end,case when won then 1 else 0 end)
   on conflict(user_id,format) do update set
    wins=tahti_competition.records.wins+excluded.wins,
    losses=tahti_competition.records.losses+excluded.losses,
    streak=case when won then tahti_competition.records.streak+1 when p_winner=-1 then tahti_competition.records.streak else 0 end,
    best_streak=greatest(tahti_competition.records.best_streak,case when won then tahti_competition.records.streak+1 else 0 end);
 end loop;
 if r.format='clubs' and r.host_club is not null and r.guest_club is not null then
  if exists(select 1 from generate_series(0,1) teams(side) where (select count(distinct m.user_id) from tahti_competition.moves m join tahti_competition.players mp on mp.user_id=m.user_id and mp.room_id=m.room_id where m.room_id=p_id and mp.side=teams.side)<5) then
   update tahti_competition.rooms set reward_reason='participation' where id=p_id;return;
  end if;
  wk:=date_trunc('week',clock_timestamp() at time zone 'Europe/Istanbul')::date;
  insert into tahti_competition.war_results(room_id,week_start,club0,club1,winner)
   values(p_id,wk,least(r.host_club,r.guest_club),greatest(r.host_club,r.guest_club),case p_winner when 0 then r.host_club when 1 then r.guest_club end)
   on conflict(week_start,club0,club1) do nothing;
  get diagnostics inserted=row_count;
  update tahti_competition.rooms set reward_reason=case when inserted>0 then 'awarded' else 'weekly_limit' end where id=p_id;
  if inserted>0 and p_winner>=0 then
   insert into tahti_competition.war_map values(wk,r.region,case p_winner when 0 then r.host_club else r.guest_club end,p_id)
    on conflict(week_start,region) do update set owner=excluded.owner,room_id=excluded.room_id;
  end if;
 end if;
end $$;
