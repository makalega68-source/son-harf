DO $test$
DECLARE u uuid:='00000000-0000-0000-0000-000000000001'; event timestamptz:=now(); result jsonb;
BEGIN
 PERFORM set_config('test.user',u::text,true);
 INSERT INTO public.atelier_tournament_runs(user_id,event_start,stage,started_at) VALUES(u,event,1,now()-interval '70 seconds');
 -- Same canonical word must not count twice.
 BEGIN PERFORM public.finish_atelier_tournament_v1(event,1,100,2,0,ARRAY['KALEM','kalem']); RAISE EXCEPTION 'duplicate tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_transcript' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_tournament_v1(event,1,200,1,0,ARRAY['kalem']); RAISE EXCEPTION 'forged score tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_tournament_v1(event,1,90,2,1,ARRAY['kalem','masa']); RAISE EXCEPTION 'missing base points tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_tournament_v1(event,1,50,1,0,ARRAY['xxxxx']); RAISE EXCEPTION 'unknown word tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_transcript' THEN RAISE; END IF; END;
 -- 50+40+50 task+10 combo = 150; combo is bounded by actual word count.
 result:=public.finish_atelier_tournament_v1(event,1,150,2,1,ARRAY['KALEM','masa']);
 IF (result->>'score')::int<>150 OR (SELECT count(*) FROM private.test_awards)<>1 THEN RAISE EXCEPTION 'valid result rejected'; END IF;
 result:=public.finish_atelier_tournament_v1(event,1,999,0,0,ARRAY[]::text[]);
 IF (result->>'score')::int<>150 OR (SELECT count(*) FROM private.test_awards)<>1 THEN RAISE EXCEPTION 'retry altered result'; END IF;
 INSERT INTO public.atelier_daily_runs(user_id,language,day,duration_seconds,started_at) VALUES(u,'tr',current_date,60,now()-interval '70 seconds');
 BEGIN PERFORM public.finish_atelier_daily_v2('tr',60,1000,0,0); RAISE EXCEPTION 'score without words tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_daily_v2('tr',60,1000,1,4); RAISE EXCEPTION 'impossible task count tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_daily_v2('tr',60,1000,1,0); RAISE EXCEPTION 'inflated daily word score tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_daily_v2('tr',60,10,1,0); RAISE EXCEPTION 'daily score below base tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 BEGIN PERFORM public.finish_atelier_daily_v2('tr',60,151,2,0); RAISE EXCEPTION 'daily combo over ceiling tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'implausible_score' THEN RAISE; END IF; END;
 result:=public.finish_atelier_daily_v2('tr',60,150,2,1);
 IF (result->>'score')::int<>150 THEN RAISE EXCEPTION 'legacy valid score rejected'; END IF;
END $test$;
SELECT 'atelier score transcript and legacy bounds accepted' AS result;
