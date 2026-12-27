DO $test$
DECLARE u uuid:='00000000-0000-0000-0000-000000000010'; other uuid:='00000000-0000-0000-0000-000000000011'; r jsonb; mode jsonb;
BEGIN
 PERFORM set_config('test.user',u::text,true);
 INSERT INTO public.atelier_daily_runs(user_id,language,day,duration_seconds,started_at,finished_at,score,words) VALUES
 (u,'tr',current_date-1,60,now()-interval '1 day 1 minute',now()-interval '1 day',200,4),
 (u,'tr',current_date-2,60,now()-interval '2 days 1 minute',now()-interval '2 days',300,6),
 (u,'tr',current_date-8,60,now()-interval '8 days 1 minute',now()-interval '8 days',100,2),
 (u,'tr',current_date-1,120,now()-interval '1 day 2 minutes',now()-interval '1 day',900,18),
 (u,'en',current_date-1,60,now()-interval '1 day 1 minute',now()-interval '1 day',500,10),
 (other,'tr',current_date-1,60,now()-interval '1 day 1 minute',now()-interval '1 day',700,14),
 (u,'tr',current_date-16,60,now()-interval '16 days 1 minute',now()-interval '16 days',700,14),
 (u,'tr',current_date-3,60,now()-interval '3 days',NULL,0,0);
 r:=public.atelier_personal_weekly_v1('tr');mode:=r->'modes'->0;
 IF mode->>'seconds'<>'60' OR mode->'current'->>'runs'<>'2' OR mode->'current'->>'words'<>'10'
 OR mode->'current'->>'avg_score'<>'250' OR mode->'current'->>'best_score'<>'300'
 OR mode->'previous'->>'runs'<>'1' OR mode->'previous'->>'avg_score'<>'100' THEN RAISE EXCEPTION 'personal isolation or arithmetic failed: %',r; END IF;
 IF r->'modes'->1->'current'->>'best_score'<>'900' THEN RAISE EXCEPTION 'duration mixed'; END IF;
 r:=public.atelier_personal_weekly_v1('en');IF r->'modes'->0->'current'->>'best_score'<>'500' THEN RAISE EXCEPTION 'language mixed'; END IF;
 PERFORM set_config('test.user',other::text,true);
 r:=public.atelier_personal_weekly_v1('tr'); IF r->'modes'->0->'current'->>'runs'<>'1' OR r->'modes'->0->'current'->>'best_score'<>'700' THEN RAISE EXCEPTION 'user isolation'; END IF;
 PERFORM set_config('test.user','',true);
 BEGIN PERFORM public.atelier_personal_weekly_v1('tr');RAISE EXCEPTION 'anonymous allowed';EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'unauthorized' THEN RAISE; END IF; END;
 IF has_function_privilege('anon','public.atelier_personal_weekly_v1(text)','execute') THEN RAISE EXCEPTION 'anonymous RPC grant'; END IF;
END $test$;
SELECT 'atelier personal weekly report: language, duration, time and user isolation accepted' AS result;
