-- Retire the individual crown without confiscating the currently earned term.
-- Personal XP, league ranks, all Eve shards, owned cosmetics and purchases stay intact.
CREATE TABLE IF NOT EXISTS tahti_competition.legacy_personal_crown (
 singleton boolean PRIMARY KEY DEFAULT true CHECK(singleton),
 user_id uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
 activated_at timestamptz NOT NULL,
 expires_at timestamptz NOT NULL,
 earned_week date NOT NULL
);
ALTER TABLE tahti_competition.legacy_personal_crown ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON tahti_competition.legacy_personal_crown FROM PUBLIC,anon,authenticated;

WITH old AS (
 SELECT private.throne_champion_at(now()) AS user_id,
 date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date AS week
)
INSERT INTO tahti_competition.legacy_personal_crown(singleton,user_id,activated_at,expires_at,earned_week)
SELECT true,old.user_id,now(),coalesce(
 (SELECT t.ends_at FROM private.throne_test_champion t WHERE t.user_id=old.user_id AND t.ends_at>now() ORDER BY t.created_at DESC LIMIT 1),
 (old.week+7)::timestamp AT TIME ZONE 'Europe/Istanbul'),old.week-7 FROM old
ON CONFLICT(singleton) DO NOTHING;

CREATE OR REPLACE FUNCTION private.throne_champion_at(p_at timestamptz)
RETURNS uuid LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
 SELECT CASE WHEN p_at >= (SELECT activated_at FROM tahti_competition.legacy_personal_crown WHERE singleton)
 THEN (SELECT l.user_id FROM tahti_competition.legacy_personal_crown l
       WHERE l.singleton AND p_at<l.expires_at AND NOT EXISTS(
        SELECT 1 FROM private.throne_declinations d WHERE d.user_id=l.user_id AND d.week_start=l.earned_week))
 ELSE coalesce(
 (select t.user_id from private.throne_test_champion t where p_at < t.ends_at and not exists (select 1 from private.throne_declinations d where d.user_id=t.user_id and d.week_start=date_trunc('week',p_at at time zone 'Europe/Istanbul')::date-7) order by t.created_at desc limit 1),
 (select e.user_id from public.throne_xp_events e join public.profiles p on p.id=e.user_id where e.week_start=date_trunc('week',p_at at time zone 'Europe/Istanbul')::date-7 and not exists (select 1 from private.throne_declinations d where d.user_id=e.user_id and d.week_start=e.week_start) group by e.user_id order by sum(e.xp) desc,min(e.earned_at),e.user_id limit 1)) END
$function$;
REVOKE ALL ON FUNCTION private.throne_champion_at(timestamptz) FROM PUBLIC,anon,authenticated;

-- Keep the old RPC's XP, missions and current ranking unchanged; only its legacy
-- previous_owner field stops naming new individuals after the grandfathered term.
CREATE OR REPLACE FUNCTION public.get_throne_week_v1()
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare u uuid:=auth.uid();w date:=date_trunc('week',now() at time zone 'Europe/Istanbul')::date;rows jsonb;previous jsonb;me jsonb;missions jsonb;breakdown jsonb;
begin
 if u is null then raise exception 'unauthorized'; end if;
 with totals as(select user_id,sum(xp)::bigint xp,min(earned_at) first_at from public.throne_xp_events where week_start=w group by user_id),
 ranked as(select *,row_number() over(order by xp desc,first_at,user_id)::int rank from totals)
 select (select jsonb_agg(to_jsonb(t)) from(select r.rank,r.user_id,p.display_name name,r.xp,case when p.avatar_visibility='hidden' then null else p.avatar_path end avatar_path,p.gender,p.avatar_visibility from ranked r join public.profiles p on p.id=r.user_id where rank<=50 order by rank)t),
 (select jsonb_build_object('rank',rank,'xp',xp) from ranked where user_id=u) into rows,me;
 with totals as(select user_id,sum(xp)::bigint xp,min(earned_at) first_at from public.throne_xp_events where week_start=w-7 group by user_id)
 select jsonb_build_object('user_id',p.id,'name',p.display_name,'xp',t.xp,'week_start',w-7,'expires_at',(w+7)::timestamp at time zone 'Europe/Istanbul','avatar_path',case when p.avatar_visibility='hidden' then null else p.avatar_path end,'gender',p.gender,'avatar_visibility',p.avatar_visibility) into previous from totals t join public.profiles p on p.id=t.user_id where p.id=private.throne_champion_at(now()) and not exists (select 1 from private.throne_declinations d where d.week_start=w-7 and d.user_id=t.user_id) order by t.xp desc,t.first_at,t.user_id limit 1;
 select jsonb_agg(jsonb_build_object('game',g,'xp',coalesce(x.xp,0),'rounds',coalesce(x.rounds,0),'wins',coalesce(x.wins,0),'tasks',coalesce(x.tasks,0))) into breakdown
 from unnest(array['siege','last_letter','atelier'])g left join lateral(
 select sum(xp) xp,sum(rounds) rounds,sum(wins) wins,sum(tasks) tasks from public.throne_xp_events where user_id=u and week_start=w and game=g)x on true;
 select jsonb_agg(jsonb_build_object('game',g,'id',m.id,'target',m.target,'reward',m.reward,'progress',least(m.target,coalesce(case m.id when 'rounds' then x.rounds when 'mastery' then case when g='atelier' then x.tasks else x.wins end else x.xp end,0)),
 'awarded',exists(select 1 from public.throne_xp_events where user_id=u and source='mission' and source_id=w||':'||g||':'||m.id))) into missions
 from unnest(array['siege','last_letter','atelier'])g
 cross join lateral(values('rounds',5,100),('mastery',case when g='atelier' then 12 else 3 end,150),('xp',1000,200))m(id,target,reward)
 left join lateral(select sum(rounds) rounds,sum(wins) wins,sum(tasks) tasks,sum(xp) xp from public.throne_xp_events where user_id=u and week_start=w and game=g and source<>'mission')x on true;
 return jsonb_build_object('server_time',now(),'week_start',w,'reset_at',(w+7)::timestamp at time zone 'Europe/Istanbul','rows',coalesce(rows,'[]'::jsonb),'me',coalesce(me,jsonb_build_object('rank',0,'xp',0)),
 'previous_owner',previous,'missions',coalesce(missions,'[]'::jsonb),'breakdown',coalesce(breakdown,'[]'::jsonb));
end $function$
;
REVOKE ALL ON FUNCTION public.get_throne_week_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.get_throne_week_v1() TO authenticated;
