-- Preserve the selected crest when a club is crowned; current standings/map show live crest.
ALTER TABLE tahti_competition.club_throne_history ADD COLUMN IF NOT EXISTS symbol text NOT NULL DEFAULT 'shield' CHECK(symbol IN ('shield','castle','bolt','flag','star','crown')), ADD COLUMN IF NOT EXISTS tone text NOT NULL DEFAULT 'gold' CHECK(tone IN ('gold','forest','ocean','ember','violet','slate'));

CREATE OR REPLACE FUNCTION tahti_competition.finalize_club_throne_weeks()
RETURNS void LANGUAGE plpgsql SET search_path TO ''
AS $$
DECLARE first_week date; current_week date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date;
 wk date; n integer; champion record; crest_symbol text; crest_tone text;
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
   SELECT symbol,tone INTO crest_symbol,crest_tone FROM tahti_competition.club_emblems WHERE club_id=champion.club_id;
   INSERT INTO tahti_competition.club_throne_history(war_week,club_id,club_name,club_tag,wins,regions,outcome,symbol,tone)
   VALUES(wk,champion.club_id,champion.name,champion.tag,champion.wins,champion.regions,'crowned',coalesce(crest_symbol,'shield'),coalesce(crest_tone,'gold'));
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
   'club_id',h.club_id,'name',h.club_name,'tag',h.club_tag,'wins',h.wins,'regions',h.regions,'war_week',h.war_week,'symbol',h.symbol,'tone',h.tone) END,
  CASE WHEN h.outcome='crowned' AND h.club_id IS NULL THEN 'vacant' ELSE h.outcome END
 INTO owner,state FROM tahti_competition.club_throne_history h WHERE h.war_week=wk-7;
 SELECT coalesce(jsonb_agg(to_jsonb(s) ORDER BY s.rank,s.name,s.club_id),'[]'::jsonb) INTO standings
 FROM (SELECT st.*,coalesce(e.symbol,'shield') AS symbol,coalesce(e.tone,'gold') AS tone FROM tahti_competition.club_throne_standings(wk) st LEFT JOIN tahti_competition.club_emblems e ON e.club_id=st.club_id ORDER BY st.rank,st.name,st.club_id LIMIT 30) s;
 SELECT coalesce(jsonb_agg(to_jsonb(h) ORDER BY h.war_week DESC),'[]'::jsonb) INTO history
 FROM (SELECT war_week,club_id,club_name,club_tag,wins,regions,outcome,symbol,tone FROM tahti_competition.club_throne_history ORDER BY war_week DESC LIMIT 12) h;
 RETURN jsonb_build_object('week',wk,'starts_week',first_week,'resets_at',(wk+7)::timestamp AT TIME ZONE 'Europe/Istanbul',
  'server_time',now(),'my_club_id',mine,'owner',owner,'state',coalesce(state,'first_season'),'standings',standings,'history',history);
END $$;
REVOKE ALL ON FUNCTION tahti_competition.club_throne_standings(date),tahti_competition.finalize_club_throne_weeks() FROM PUBLIC,anon,authenticated;
REVOKE ALL ON FUNCTION public.tahti_club_throne_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.tahti_club_throne_v1() TO authenticated;

create or replace function public.tahti_club_war_map_v1() returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();wk date:=date_trunc('week',clock_timestamp() at time zone 'Europe/Istanbul')::date;
begin
 if u is null then raise exception 'unauthorized';end if;
 return jsonb_build_object('week',wk,'resets_at',(wk+7)::timestamp at time zone 'Europe/Istanbul',
  'regions',(select coalesce(jsonb_agg(jsonb_build_object('region',g,'owner',m.owner,'name',coalesce(c.name,''),'symbol',coalesce(e.symbol,'shield'),'tone',coalesce(e.tone,'gold')) order by g),'[]') from generate_series(0,8)g left join tahti_competition.war_map m on m.week_start=wk and m.region=g left join public.clubs c on c.id=m.owner left join tahti_competition.club_emblems e on e.club_id=c.id),
  'standings',(select coalesce(jsonb_agg(to_jsonb(v)),'[]') from (select c.id,c.name,sum(case when c.id=w.winner then 3 else 1 end)::integer trophies,coalesce(e.symbol,'shield') symbol,coalesce(e.tone,'gold') tone from tahti_competition.war_results w join public.clubs c on c.id in(w.club0,w.club1) left join tahti_competition.club_emblems e on e.club_id=c.id where w.week_start=wk group by c.id,c.name,e.symbol,e.tone order by trophies desc,c.name limit 20)v));
end $$;


REVOKE ALL ON FUNCTION public.tahti_club_war_map_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.tahti_club_war_map_v1() TO authenticated;
