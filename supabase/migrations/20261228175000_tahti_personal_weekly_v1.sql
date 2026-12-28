-- Private read-only arena match totals; no trophy, score or reward changes.
CREATE OR REPLACE FUNCTION public.tahti_personal_weekly_v1(p_language text)
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); t timestamptz:=now(); result jsonb;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 IF p_language IS NULL OR p_language NOT IN ('tr','en') THEN RAISE EXCEPTION 'invalid_language'; END IF;
 WITH modes AS (
  SELECT format,ord FROM unnest(ARRAY['deathmatch','mind','castles','throne','clubs']) WITH ORDINALITY AS m(format,ord)
 ), matches AS (
  SELECT r.format,r.finished_at,r.winner=p.side AS won
  FROM tahti_competition.players p JOIN tahti_competition.rooms r ON r.id=p.room_id
  WHERE p.user_id=u AND r.language=p_language AND r.status='finished' AND r.winner IN(-1,0,1)
   AND r.starts_at IS NOT NULL AND r.finished_at BETWEEN t-interval '14 days' AND t
   AND EXISTS(SELECT 1 FROM tahti_competition.players opp WHERE opp.room_id=r.id AND opp.side<>p.side)
 ), stats AS (
  SELECT format,
   count(*) FILTER(WHERE finished_at>=t-interval '7 days') AS current_matches,
   count(*) FILTER(WHERE finished_at>=t-interval '7 days' AND won) AS current_wins,
   count(*) FILTER(WHERE finished_at<t-interval '7 days') AS previous_matches,
   count(*) FILTER(WHERE finished_at<t-interval '7 days' AND won) AS previous_wins
  FROM matches GROUP BY format
 )
 SELECT jsonb_build_object('modes',jsonb_agg(jsonb_build_object('format',m.format,
  'current',jsonb_build_object('matches',coalesce(s.current_matches,0),'wins',coalesce(s.current_wins,0)),
  'previous',jsonb_build_object('matches',coalesce(s.previous_matches,0),'wins',coalesce(s.previous_wins,0))) ORDER BY m.ord))
 INTO result FROM modes m LEFT JOIN stats s USING(format);
 RETURN result;
END $$;
REVOKE ALL ON FUNCTION public.tahti_personal_weekly_v1(text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.tahti_personal_weekly_v1(text) TO authenticated;
