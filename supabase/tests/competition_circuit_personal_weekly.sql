SAVEPOINT arena_personal_weekly_qa;
DO $test$
DECLARE u uuid; v uuid; w uuid; rid uuid; f text; a record; result jsonb; report jsonb;
BEGIN
 SELECT id INTO u FROM public.profiles ORDER BY id LIMIT 1;
 SELECT id INTO v FROM public.profiles WHERE id<>u ORDER BY id LIMIT 1;
 SELECT id INTO w FROM public.profiles WHERE id NOT IN(u,v) ORDER BY id LIMIT 1;
 IF u IS NULL OR v IS NULL OR w IS NULL THEN RAISE EXCEPTION 'fixture missing'; END IF;
 PERFORM set_config('request.jwt.claim.sub',u::text,true);
 -- Real room result shape; no wallet, rankings or war map writes in this test.
 FOR a IN SELECT * FROM (VALUES
 ('deathmatch','tr','finished',0,0,7, true,true),
 ('deathmatch','tr','finished',1,0,14,true,true),
 ('deathmatch','tr','finished',-1,0,2,true,true),
 ('deathmatch','tr','finished',0,0,-1,true,true),
 ('deathmatch','tr','cancelled',0,0,1,true,true),
 ('mind','tr','finished',1,1,1,true,true),
 ('castles','tr','finished',0,1,1,true,true),
 ('throne','tr','finished',0,0,1,true,true),
 ('clubs','tr','finished',0,0,1,true,true),
 ('mind','en','finished',0,0,1,true,true),
 ('mind','tr','finished',0,0,1,false,true),
 ('mind','tr','finished',0,0,1,true,false)
 ) AS x(format,language,status,winner,side,days,has_opponent,started)
 LOOP
 INSERT INTO tahti_competition.rooms(format,language,status,winner,starts_at,finished_at)
 VALUES(a.format,a.language,a.status,a.winner,case when a.started then now()-make_interval(days=>a.days)-interval '2 minutes' end,now()-make_interval(days=>a.days)) RETURNING id INTO rid;
 INSERT INTO tahti_competition.players(room_id,user_id,side) VALUES(rid,u,a.side);
 IF a.has_opponent THEN INSERT INTO tahti_competition.players(room_id,user_id,side) VALUES(rid,v,1-a.side); END IF;
 END LOOP;
 result:=public.tahti_personal_weekly_v1('tr');
 IF jsonb_array_length(result->'modes')<>5 THEN RAISE EXCEPTION 'mode list: %',result; END IF;
 SELECT j INTO report FROM jsonb_array_elements(result->'modes') j WHERE j->>'format'='deathmatch';
 IF report->'current' IS DISTINCT FROM '{"matches":2,"wins":1}'::jsonb OR report->'previous' IS DISTINCT FROM '{"matches":1,"wins":0}'::jsonb THEN RAISE EXCEPTION 'period boundaries or draw: %',report; END IF;
 FOR f IN SELECT unnest(ARRAY['mind','castles','throne','clubs']) LOOP
 SELECT j INTO report FROM jsonb_array_elements(result->'modes') j WHERE j->>'format'=f;
 IF (report->'current'->>'matches')::int<>1 OR (report->'current'->>'wins')::int<>(case when f='castles' then 0 else 1 end) THEN RAISE EXCEPTION 'mode totals: %',report; END IF;
 END LOOP;
 result:=public.tahti_personal_weekly_v1('en');
 IF result->'modes'->1->'current' IS DISTINCT FROM '{"matches":1,"wins":1}'::jsonb THEN RAISE EXCEPTION 'language mismatch'; END IF;
 PERFORM set_config('request.jwt.claim.sub',w::text,true);
 result:=public.tahti_personal_weekly_v1('tr');
 IF EXISTS(SELECT 1 FROM jsonb_array_elements(result->'modes') j WHERE (j->'current'->>'matches')::int<>0 OR (j->'previous'->>'matches')::int<>0) THEN RAISE EXCEPTION 'foreign account result'; END IF;
 BEGIN PERFORM public.tahti_personal_weekly_v1('de'); RAISE EXCEPTION 'invalid language accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_language' THEN RAISE; END IF; END;
 PERFORM set_config('request.jwt.claim.sub','',true);
 BEGIN PERFORM public.tahti_personal_weekly_v1('tr'); RAISE EXCEPTION 'anonymous accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'unauthorized' THEN RAISE; END IF; END;
 IF has_function_privilege('anon','public.tahti_personal_weekly_v1(text)','execute') OR NOT has_function_privilege('authenticated','public.tahti_personal_weekly_v1(text)','execute') THEN RAISE EXCEPTION 'report ACL'; END IF;
END $test$;
SELECT 'five arena modes, exact windows, draws, language, incomplete/foreign room exclusion and account privacy accepted' AS result;
ROLLBACK TO SAVEPOINT arena_personal_weekly_qa;
RELEASE SAVEPOINT arena_personal_weekly_qa;
