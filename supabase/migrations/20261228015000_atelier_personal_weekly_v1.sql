-- Read-only, authenticated personal report. No reward or ranking side effects.
CREATE OR REPLACE FUNCTION public.atelier_personal_weekly_v1(p_language text)
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); t timestamptz:=now(); result jsonb;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 IF p_language IS NULL OR p_language NOT IN ('tr','en') THEN RAISE EXCEPTION 'invalid_language'; END IF;
 WITH modes AS (SELECT unnest(ARRAY[60,120,180,300]) AS seconds),
 stats AS (
  SELECT r.duration_seconds AS seconds,
   count(*) FILTER(WHERE r.finished_at>=t-interval '7 days')::integer AS current_runs,
   coalesce(sum(r.words) FILTER(WHERE r.finished_at>=t-interval '7 days'),0)::integer AS current_words,
   coalesce(max(r.score) FILTER(WHERE r.finished_at>=t-interval '7 days'),0) AS current_best,
   coalesce(round(avg(r.score) FILTER(WHERE r.finished_at>=t-interval '7 days')),0)::integer AS current_avg,
   count(*) FILTER(WHERE r.finished_at<t-interval '7 days')::integer AS previous_runs,
   coalesce(sum(r.words) FILTER(WHERE r.finished_at<t-interval '7 days'),0)::integer AS previous_words,
   coalesce(max(r.score) FILTER(WHERE r.finished_at<t-interval '7 days'),0) AS previous_best,
   coalesce(round(avg(r.score) FILTER(WHERE r.finished_at<t-interval '7 days')),0)::integer AS previous_avg
  FROM public.atelier_daily_runs r
  WHERE r.user_id=u AND r.language=p_language AND r.finished_at BETWEEN t-interval '14 days' AND t
   AND r.duration_seconds IN(60,120,180,300)
  GROUP BY r.duration_seconds
 )
 SELECT jsonb_build_object('modes',coalesce(jsonb_agg(jsonb_build_object('seconds',m.seconds,
  'current',jsonb_build_object('runs',coalesce(s.current_runs,0),'words',coalesce(s.current_words,0),'best_score',coalesce(s.current_best,0),'avg_score',coalesce(s.current_avg,0)),
  'previous',jsonb_build_object('runs',coalesce(s.previous_runs,0),'words',coalesce(s.previous_words,0),'best_score',coalesce(s.previous_best,0),'avg_score',coalesce(s.previous_avg,0))) ORDER BY m.seconds),'[]'::jsonb))
 INTO result FROM modes m LEFT JOIN stats s USING(seconds);
 RETURN result;
END $$;
REVOKE ALL ON FUNCTION public.atelier_personal_weekly_v1(text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.atelier_personal_weekly_v1(text) TO authenticated;
