-- The throne belongs exclusively to clubs. Personal XP, titles already earned,
-- inventory and account data are never rewritten by this migration.
CREATE TABLE IF NOT EXISTS tahti_competition.club_throne_policy (
 singleton boolean PRIMARY KEY DEFAULT true CHECK(singleton),
 starts_week date NOT NULL,
 activated_at timestamptz NOT NULL DEFAULT now()
);
INSERT INTO tahti_competition.club_throne_policy(singleton,starts_week)
VALUES(true,date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date)
ON CONFLICT(singleton) DO NOTHING;

-- A completed week is immutable. Its name/tag snapshot survives club renaming.
CREATE TABLE IF NOT EXISTS tahti_competition.club_throne_history (
 war_week date PRIMARY KEY,
 club_id uuid REFERENCES public.clubs(id) ON DELETE SET NULL,
 club_name text NOT NULL DEFAULT '',
 club_tag text NOT NULL DEFAULT '',
 wins integer NOT NULL DEFAULT 0 CHECK(wins>=0),
 regions integer NOT NULL DEFAULT 0 CHECK(regions BETWEEN 0 AND 9),
 outcome text NOT NULL CHECK(outcome IN ('crowned','contested','no_wars')),
 recorded_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE tahti_competition.club_throne_policy ENABLE ROW LEVEL SECURITY;
ALTER TABLE tahti_competition.club_throne_history ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON tahti_competition.club_throne_policy,tahti_competition.club_throne_history FROM PUBLIC,anon,authenticated;

-- Only awarded, completed 5v5 club wars qualify. Personal matches, repeat
-- opponent rewards, draws and unqualified forfeits cannot capture the throne.
CREATE OR REPLACE FUNCTION tahti_competition.club_throne_standings(p_week date)
RETURNS TABLE(club_id uuid,name text,tag text,wins integer,regions integer,rank bigint)
LANGUAGE sql STABLE SET search_path TO ''
AS $$
 WITH won AS (
  SELECT w.winner AS club_id,count(*)::integer AS wins
  FROM tahti_competition.war_results w JOIN tahti_competition.rooms r ON r.id=w.room_id
  WHERE w.week_start=p_week AND w.winner IN(w.club0,w.club1)
   AND r.format='clubs' AND r.status='finished' AND r.reward_reason='awarded'
  GROUP BY w.winner
 ), totals AS (
  SELECT c.id AS club_id,c.name,c.tag,won.wins,
   (SELECT count(*)::integer FROM tahti_competition.war_map m WHERE m.week_start=p_week AND m.owner=c.id) AS regions
  FROM won JOIN public.clubs c ON c.id=won.club_id
 )
 SELECT t.club_id,t.name,t.tag,t.wins,t.regions,dense_rank() OVER(ORDER BY t.wins DESC,t.regions DESC)
 FROM totals t
$$;

-- Seal all missing completed weeks once. No arbitrary client date is accepted.
-- The advisory lock serializes two simultaneous first reads after a week boundary.
CREATE OR REPLACE FUNCTION tahti_competition.finalize_club_throne_weeks()
RETURNS void LANGUAGE plpgsql SET search_path TO ''
AS $$
DECLARE first_week date; current_week date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date;
 wk date; n integer; champion record;
BEGIN
 SELECT starts_week INTO STRICT first_week FROM tahti_competition.club_throne_policy WHERE singleton;
 IF NOT EXISTS(SELECT 1 FROM generate_series(first_week::timestamp,(current_week-7)::timestamp,interval '7 days') g(w)
  WHERE NOT EXISTS(SELECT 1 FROM tahti_competition.club_throne_history h WHERE h.war_week=g.w::date)) THEN RETURN; END IF;
 PERFORM pg_advisory_xact_lock(730291455);
 LOCK TABLE tahti_competition.war_results IN SHARE MODE;
 FOR wk IN SELECT g.w::date FROM generate_series(first_week::timestamp,(current_week-7)::timestamp,interval '7 days') g(w)
  WHERE NOT EXISTS(SELECT 1 FROM tahti_competition.club_throne_history h WHERE h.war_week=g.w::date)
  ORDER BY g.w
 LOOP
  SELECT count(*) INTO n FROM tahti_competition.club_throne_standings(wk) s WHERE s.rank=1;
  IF n=1 THEN
   SELECT * INTO STRICT champion FROM tahti_competition.club_throne_standings(wk) s WHERE s.rank=1;
   INSERT INTO tahti_competition.club_throne_history(war_week,club_id,club_name,club_tag,wins,regions,outcome)
   VALUES(wk,champion.club_id,champion.name,champion.tag,champion.wins,champion.regions,'crowned');
  ELSE
   INSERT INTO tahti_competition.club_throne_history(war_week,outcome) VALUES(wk,CASE WHEN n=0 THEN 'no_wars' ELSE 'contested' END);
  END IF;
 END LOOP;
END $$;

CREATE OR REPLACE FUNCTION public.tahti_club_throne_v1()
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); wk date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date; first_week date;
 mine uuid; owner jsonb; standings jsonb; history jsonb; state text;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 SELECT starts_week INTO STRICT first_week FROM tahti_competition.club_throne_policy WHERE singleton;
 PERFORM tahti_competition.finalize_club_throne_weeks();
 SELECT m.club_id INTO mine FROM public.club_members m WHERE m.user_id=u;
 SELECT CASE WHEN h.outcome='crowned' AND h.club_id IS NOT NULL THEN jsonb_build_object(
   'club_id',h.club_id,'name',h.club_name,'tag',h.club_tag,'wins',h.wins,'regions',h.regions,'war_week',h.war_week) END,
  CASE WHEN h.outcome='crowned' AND h.club_id IS NULL THEN 'vacant' ELSE h.outcome END
 INTO owner,state FROM tahti_competition.club_throne_history h WHERE h.war_week=wk-7;
 SELECT coalesce(jsonb_agg(to_jsonb(s) ORDER BY s.rank,s.name,s.club_id),'[]'::jsonb) INTO standings
 FROM (SELECT * FROM tahti_competition.club_throne_standings(wk) ORDER BY rank,name,club_id LIMIT 30) s;
 SELECT coalesce(jsonb_agg(to_jsonb(h) ORDER BY h.war_week DESC),'[]'::jsonb) INTO history
 FROM (SELECT war_week,club_id,club_name,club_tag,wins,regions,outcome FROM tahti_competition.club_throne_history ORDER BY war_week DESC LIMIT 12) h;
 RETURN jsonb_build_object('week',wk,'starts_week',first_week,'resets_at',(wk+7)::timestamp AT TIME ZONE 'Europe/Istanbul',
  'server_time',now(),'my_club_id',mine,'owner',owner,'state',coalesce(state,'first_season'),'standings',standings,'history',history);
END $$;
REVOKE ALL ON FUNCTION tahti_competition.club_throne_standings(date),tahti_competition.finalize_club_throne_weeks() FROM PUBLIC,anon,authenticated;
REVOKE ALL ON FUNCTION public.tahti_club_throne_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.tahti_club_throne_v1() TO authenticated;
