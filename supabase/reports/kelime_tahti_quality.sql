-- Private operator report. Run with a read-only connection in Supabase SQL editor.
-- Counts and percentages only. No user IDs, names, tokens, input words or raw traces.
-- Exclude today (in Istanbul) to avoid treating partial days as complete cohorts.
with cfg as (
  select (now() at time zone 'Europe/Istanbul')::date today
), real_players as materialized (
  select p.id from public.profiles p where not exists
    (select from public.admin_users a where a.user_id=p.id)
    and coalesce(p.display_name,'') !~ '^ArenaQA[0-9a-f]{10}$'
), ev as materialized (
  select e.user_id,e.event_name,e.event_value,e.created_at,
    (e.created_at at time zone 'Europe/Istanbul')::date local_day
  from public.app_events e join real_players p on p.id=e.user_id
  where e.event_name in ('kt_session','kt_training','kt_ai_start','kt_ai_finish',
    'kt_shop_open','kt_collection','kt_ad_impression','kt_ad_click')
), sessions as (
  select distinct user_id,local_day from ev,cfg where event_name='kt_session' and local_day<today
), first_day as (
  select user_id,min(local_day) d from sessions group by user_id
), retention as (
  select k as day_number,count(f.user_id) eligible,count(s.user_id) returned,
    round(100.0*count(s.user_id)/nullif(count(f.user_id),0),1) as pct
  from (values (1),(7),(30)) t(k) cross join cfg
  left join first_day f on f.d+k<today and f.d>=today-90
  left join sessions s on s.local_day=f.d+k and s.user_id=f.user_id group by k
), started as materialized (
  -- starts_at changes every phase, so use the last participant's arrival for queue time.
  select r.id,r.format,r.status,r.public_queue,r.finished_at,
    greatest(0,extract(epoch from max(m.joined_at)-r.created_at)) wait_s,
    max(p.rating)-min(p.rating) current_rating_gap
  from tahti_competition.rooms r join tahti_competition.players m on m.room_id=r.id
  join real_players u on u.id=m.user_id join public.profiles p on p.id=u.id
  where r.starts_at is not null and r.created_at>=now()-interval '30 days'
    and r.created_at<now()-interval '1 hour'
  group by r.id having count(*)=case when r.format='clubs' then 10 else 2 end
), arena as (
  select format,public_queue,count(*) started,count(*) filter(where status='finished') finished,
    round(100.0*count(*) filter(where status='finished')/count(*),1) completion_pct,
    round((percentile_cont(.5) within group(order by wait_s))::numeric,1) median_s,
    round((percentile_cont(.95) within group(order by wait_s))::numeric,1) p95_s,
    round(avg(current_rating_gap),1) current_rating_spread
  from started group by format,public_queue
), other_matches as (
  select 'son_harf' game,g.status,g.finished_at,g.host_id a,g.guest_id b
  from public.game_rooms g join real_players h on h.id=g.host_id join real_players j on j.id=g.guest_id
  where g.is_bot is false and g.created_at between now()-interval '30 days' and now()-interval '1 hour'
  union all
  select 'siege',g.status,g.finished_at,g.player_one_id,g.player_two_id
  from public.word_siege_games g join real_players h on h.id=g.player_one_id join real_players j on j.id=g.player_two_id
  where g.created_at between now()-interval '30 days' and now()-interval '1 hour'
), other as (
  select game,status,count(*) games from other_matches group by game,status
), completions as (
  select m.user_id,s.finished_at t from started s join tahti_competition.players m on m.room_id=s.id
  where s.status='finished'
  union all select a,finished_at from other_matches where status='finished'
  union all select b,finished_at from other_matches where status='finished'
  union all select user_id,created_at from ev where event_name='kt_ai_finish'
), funnel as (
  select count(*) accounts,count(t.stage_at) trained,count(c.stage_at) finished_after_training,
    count(next.user_id) returned_after_completion
  from first_day f cross join cfg
  left join lateral (
    select min(created_at) as stage_at from ev where user_id=f.user_id and event_name='kt_training'
      and split_part(event_value,'|',2)='2' and local_day=f.d
  ) t on true
  left join lateral (
    select min(x.t) as stage_at from completions x where x.user_id=f.user_id and x.t>=t.stage_at
      and (x.t at time zone 'Europe/Istanbul')::date=f.d
  ) c on true
  left join sessions next on next.user_id=f.user_id and next.local_day=f.d+1 and c.stage_at is not null
  where f.d>=today-29 and f.d+1<today
), events as (
  select event_name,split_part(event_value,'|',1) version,count(*) events,count(distinct user_id) accounts
  from ev,cfg where local_day>=today-30 and local_day<today group by 1,2
), issues as (
  select e.details->>'app_version' reporter_version, e.event_type,
    coalesce(substring(e.details->>'stack' from 'mode=([A-Z0-9_|]+)'),'unknown') last_screen,
    count(*) reports
  from public.system_events e join real_players p on p.id=e.user_id
  where e.created_at>=now()-interval '30 days' and e.source='android' group by 1,2,3
), receipts as (
  select count(*) recorded,count(*) filter(where status='verified' and verified_at is not null and revoked_at is null) verified,
    count(*) filter(where revoked_at is not null) revoked,
    count(distinct user_id) filter(where status='verified' and verified_at is not null and revoked_at is null) payers
  from public.purchases r join real_players p on p.id=r.user_id where r.created_at>=now()-interval '30 days'
), suggestions as (
  select r.language,count(*) submissions,count(distinct r.word) candidates
  from tahti_competition.word_reviews r join real_players p on p.id=r.user_id
  where r.created_at>=now()-interval '30 days' group by 1
)
select
  (select jsonb_agg(to_jsonb(r) order by day_number) from retention r) as observed_return,
  (select to_jsonb(f) from funnel f) as first_observed_day,
  coalesce((select jsonb_agg(to_jsonb(a)) from arena a),'[]') as arena_pvp,
  coalesce((select jsonb_agg(to_jsonb(o)) from other o),'[]') as classic_pvp,
  coalesce((select jsonb_agg(to_jsonb(e)) from events e),'[]') as events,
  coalesce((select jsonb_agg(to_jsonb(i)) from issues i),'[]') as android,
  (select to_jsonb(r) from receipts r) as receipts,
  coalesce((select jsonb_agg(to_jsonb(s)) from suggestions s),'[]') as dictionary_queue;
