SAVEPOINT club_season_qa;
DO $test$
DECLARE a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); c uuid:=gen_random_uuid(); d uuid:=gen_random_uuid();
 u uuid; wk date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date; rid uuid; result jsonb; prior jsonb;
BEGIN
 SELECT id INTO u FROM public.profiles WHERE NOT EXISTS(SELECT 1 FROM public.club_members m WHERE m.user_id=profiles.id) LIMIT 1;
 PERFORM set_config('request.jwt.claim.sub',u::text,true);
 INSERT INTO public.clubs(id,name,tag) VALUES(a,'Season North','SN'),(b,'Season South','SS'),(c,'Season East','SE'),(d,'Season West','SW');
 INSERT INTO public.club_members(club_id,user_id,role) VALUES(c,u,'member');
 UPDATE tahti_competition.club_throne_policy SET starts_week=wk-84;
 -- Old season empty; second season equal winners; third season unique leader.
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-56,least(a,c),greatest(a,c),a);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-49,least(b,d),greatest(b,d),b);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-28,least(a,b),greatest(a,b),a);
 INSERT INTO tahti_competition.war_map VALUES(wk-28,1,a,rid);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(a,c),greatest(a,c),a);
 INSERT INTO tahti_competition.war_map VALUES(wk-7,1,a,rid);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('throne','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(b,d),greatest(b,d),b);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','participation') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(b,c),greatest(b,c),b);
 -- Current season has a shared rank; valid territory changes break the tie.
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk,least(c,a),greatest(c,a),c);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk,least(b,d),greatest(b,d),b);
 result:=public.tahti_club_season_v1();
 IF result->>'week' IS DISTINCT FROM '1' OR result->'own'->>'club_id' IS DISTINCT FROM c::text
 OR result->'own'->>'rank' IS DISTINCT FROM '1' OR jsonb_array_length(result->'standings')<>2 THEN RAISE EXCEPTION 'current season rank: %',result; END IF;
 IF result->'history'->0->>'club_id' IS DISTINCT FROM a::text OR result->'history'->0->>'wins' IS DISTINCT FROM '2'
 OR result->'history'->0->>'regions' IS DISTINCT FROM '2'
 OR result->'history'->1->>'outcome' IS DISTINCT FROM 'contested'
 OR result->'history'->2->>'outcome' IS DISTINCT FROM 'no_wars' THEN RAISE EXCEPTION 'history: %',result; END IF;
 prior:=result->'history';
 INSERT INTO tahti_competition.war_map VALUES(wk,0,b,rid);
 UPDATE public.clubs SET name='Changed North' WHERE id=a;
 result:=public.tahti_club_season_v1();
 IF result->'standings'->0->>'club_id' IS DISTINCT FROM b::text OR result->'own'->>'rank' IS DISTINCT FROM '2'
 OR result->'history' IS DISTINCT FROM prior THEN RAISE EXCEPTION 'territory tie-break or immutable champion: %',result; END IF;
 IF (result->'history'->0) ? 'user_id' THEN RAISE EXCEPTION 'personal trophy leakage'; END IF;
 PERFORM set_config('request.jwt.claim.sub','',true);
 BEGIN PERFORM public.tahti_club_season_v1(); RAISE EXCEPTION 'anonymous accepted';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'unauthorized' THEN RAISE; END IF; END;
 IF has_function_privilege('anon','public.tahti_club_season_v1()','execute')
 OR has_function_privilege('authenticated','tahti_competition.finalize_club_seasons()','execute')
 OR has_table_privilege('authenticated','tahti_competition.club_season_history','INSERT') THEN RAISE EXCEPTION 'season permissions'; END IF;
END $test$;
SELECT '4-week league, tied ranking, eligibility, territory, immutable history and permissions accepted' AS result;
ROLLBACK TO SAVEPOINT club_season_qa;
RELEASE SAVEPOINT club_season_qa;
