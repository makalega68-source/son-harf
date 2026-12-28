-- Four-week club league; honors only, no economy or entitlement changes.
CREATE TABLE IF NOT EXISTS tahti_competition.club_season_history (
 season_start date PRIMARY KEY,
 club_id uuid REFERENCES public.clubs(id) ON DELETE SET NULL,
 club_name text NOT NULL DEFAULT '', club_tag text NOT NULL DEFAULT '',
 wins integer NOT NULL DEFAULT 0 CHECK(wins>=0),
 regions integer NOT NULL DEFAULT 0 CHECK(regions BETWEEN 0 AND 36),
 symbol text NOT NULL DEFAULT 'shield', tone text NOT NULL DEFAULT 'gold',
 outcome text NOT NULL CHECK(outcome IN ('crowned','contested','no_wars')),
 recorded_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE tahti_competition.club_season_history ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON tahti_competition.club_season_history FROM PUBLIC,anon,authenticated;

CREATE OR REPLACE FUNCTION tahti_competition.club_season_standings(p_start date)
RETURNS TABLE(club_id uuid,name text,tag text,wins integer,regions integer,rank bigint,symbol text,tone text)
LANGUAGE sql STABLE SET search_path TO '' AS $$
 WITH qualified AS (
  SELECT w.room_id,w.week_start,w.winner FROM tahti_competition.war_results w
  JOIN tahti_competition.rooms r ON r.id=w.room_id
  WHERE w.week_start>=p_start AND w.week_start<p_start+28
    AND w.winner IN(w.club0,w.club1) AND r.format='clubs'
    AND r.status='finished' AND r.reward_reason='awarded'
 ), won AS (
  SELECT winner,count(*)::integer AS wins FROM qualified GROUP BY winner
 ), territory AS (
  SELECT m.owner,count(*)::integer AS regions FROM tahti_competition.war_map m
  JOIN qualified q ON q.room_id=m.room_id AND q.week_start=m.week_start AND q.winner=m.owner
  GROUP BY m.owner
 ), totals AS (
  SELECT c.id AS club_id,c.name,c.tag,w.wins,coalesce(t.regions,0) AS regions,
    coalesce(e.symbol,'shield') AS symbol,coalesce(e.tone,'gold') AS tone
  FROM won w JOIN public.clubs c ON c.id=w.winner
  LEFT JOIN territory t ON t.owner=c.id
  LEFT JOIN tahti_competition.club_emblems e ON e.club_id=c.id
 )
 SELECT t.club_id,t.name,t.tag,t.wins,t.regions,
  dense_rank() OVER(ORDER BY t.wins DESC,t.regions DESC),t.symbol,t.tone FROM totals t
$$;

CREATE OR REPLACE FUNCTION tahti_competition.finalize_club_seasons()
RETURNS void LANGUAGE plpgsql SET search_path TO '' AS $$
DECLARE first_week date; wk date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date;
 current_start date; s date; n integer; winner record;
BEGIN
 SELECT starts_week INTO STRICT first_week FROM tahti_competition.club_throne_policy WHERE singleton;
 current_start:=first_week+greatest(0,((wk-first_week)/28))*28;
 IF NOT EXISTS(SELECT 1 FROM generate_series(first_week::timestamp,(current_start-28)::timestamp,interval '28 days') g(d)
  WHERE NOT EXISTS(SELECT 1 FROM tahti_competition.club_season_history h WHERE h.season_start=g.d::date)) THEN RETURN; END IF;
 PERFORM pg_advisory_xact_lock(730291456);
 LOCK TABLE tahti_competition.war_results IN SHARE MODE;
 FOR s IN SELECT g.d::date FROM generate_series(first_week::timestamp,(current_start-28)::timestamp,interval '28 days') g(d)
  WHERE NOT EXISTS(SELECT 1 FROM tahti_competition.club_season_history h WHERE h.season_start=g.d::date) ORDER BY g.d
 LOOP
  SELECT count(*) INTO n FROM tahti_competition.club_season_standings(s) v WHERE v.rank=1;
  IF n=1 THEN
   SELECT * INTO STRICT winner FROM tahti_competition.club_season_standings(s) v WHERE v.rank=1;
   INSERT INTO tahti_competition.club_season_history(season_start,club_id,club_name,club_tag,wins,regions,symbol,tone,outcome)
    VALUES(s,winner.club_id,winner.name,winner.tag,winner.wins,winner.regions,winner.symbol,winner.tone,'crowned');
  ELSE
   INSERT INTO tahti_competition.club_season_history(season_start,outcome)
    VALUES(s,CASE WHEN n=0 THEN 'no_wars' ELSE 'contested' END);
  END IF;
 END LOOP;
END $$;

CREATE OR REPLACE FUNCTION public.tahti_club_season_v1()
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO '' AS $$
DECLARE u uuid:=auth.uid(); wk date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date;
 first_week date; s date; mine uuid; own jsonb; standings jsonb; history jsonb;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 SELECT starts_week INTO STRICT first_week FROM tahti_competition.club_throne_policy WHERE singleton;
 s:=first_week+greatest(0,((wk-first_week)/28))*28;
 PERFORM tahti_competition.finalize_club_seasons();
 SELECT m.club_id INTO mine FROM public.club_members m WHERE m.user_id=u;
 SELECT to_jsonb(v) INTO own FROM tahti_competition.club_season_standings(s) v WHERE v.club_id=mine;
 SELECT coalesce(jsonb_agg(to_jsonb(v) ORDER BY v.rank,v.name,v.club_id),'[]'::jsonb) INTO standings
 FROM (SELECT * FROM tahti_competition.club_season_standings(s) ORDER BY rank,name,club_id LIMIT 30) v;
 SELECT coalesce(jsonb_agg(to_jsonb(h) ORDER BY h.season_start DESC),'[]'::jsonb) INTO history
 FROM (SELECT season_start,club_id,club_name,club_tag,wins,regions,symbol,tone,outcome
       FROM tahti_competition.club_season_history ORDER BY season_start DESC LIMIT 12) h;
 RETURN jsonb_build_object('season_start',s,'week',greatest(1,least(4,((wk-s)/7)+1)),
  'resets_at',(s+28)::timestamp AT TIME ZONE 'Europe/Istanbul','my_club_id',mine,'own',own,'standings',standings,'history',history);
END $$;
REVOKE ALL ON FUNCTION tahti_competition.club_season_standings(date),tahti_competition.finalize_club_seasons() FROM PUBLIC,anon,authenticated;
REVOKE ALL ON FUNCTION public.tahti_club_season_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.tahti_club_season_v1() TO authenticated;
