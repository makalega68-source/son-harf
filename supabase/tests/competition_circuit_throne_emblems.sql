SAVEPOINT club_throne_qa;
-- Isolated acceptance: all fixtures are rolled back by the arena workflow.
DO $test$
DECLARE a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); c uuid:=gen_random_uuid(); d uuid:=gen_random_uuid();
 u uuid; wk date:=date_trunc('week',now() AT TIME ZONE 'Europe/Istanbul')::date; rid uuid; result jsonb;
BEGIN
 SELECT id INTO u FROM public.profiles LIMIT 1;
 PERFORM set_config('request.jwt.claim.sub',u::text,true);
 INSERT INTO public.clubs(id,name,tag) VALUES(a,'Throne North','TN'),(b,'Throne South','TS'),(c,'Throne East','TE'),(d,'Throne West','TW');
 UPDATE tahti_competition.club_throne_policy SET starts_week=wk-21;
 -- Week -21: no wars. Week -14: two tied clubs, no territory. Week -7: A has
 -- two distinct wins, B one; a false individual or unqualified result is ignored.
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-14,least(a,c),greatest(a,c),a);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-14,least(b,d),greatest(b,d),b);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(a,b),greatest(a,b),a);
 INSERT INTO tahti_competition.war_map VALUES(wk-7,1,a,rid);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(a,c),greatest(a,c),a);
 INSERT INTO tahti_competition.war_map VALUES(wk-7,2,a,rid);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(b,c),greatest(b,c),b);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('throne','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(b,d),greatest(b,d),b);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','participation') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk-7,least(c,d),greatest(c,d),c);
 IF EXISTS(SELECT 1 FROM tahti_competition.club_throne_standings(wk-7) WHERE club_id=c) THEN RAISE EXCEPTION 'unqualified counted'; END IF;
 INSERT INTO tahti_competition.club_emblems(club_id,symbol,tone) VALUES(a,'castle','forest'),(c,'bolt','ocean');
 result:=public.tahti_club_throne_v1();
 IF result->'owner'->>'symbol' IS DISTINCT FROM 'castle' OR result->'owner'->>'tone' IS DISTINCT FROM 'forest' THEN RAISE EXCEPTION 'crown emblem missing'; END IF;
 UPDATE tahti_competition.club_emblems SET symbol='star',tone='ember' WHERE club_id=a;
 IF result->'owner'->>'club_id' IS DISTINCT FROM a::text OR result->'owner'->>'wins' IS DISTINCT FROM '2' THEN RAISE EXCEPTION 'not club winner: %',result; END IF;
 IF result->'owner' ? 'user_id' THEN RAISE EXCEPTION 'personal owner exposed'; END IF;
 IF (SELECT outcome FROM tahti_competition.club_throne_history WHERE war_week=wk-21)<>'no_wars' OR (SELECT outcome FROM tahti_competition.club_throne_history WHERE war_week=wk-14)<>'contested' THEN RAISE EXCEPTION 'ambiguous past result'; END IF;
 IF (SELECT count(*) FROM tahti_competition.club_throne_history)<>3 THEN RAISE EXCEPTION 'missing history'; END IF;
 UPDATE public.clubs SET name='Renamed North' WHERE id=a;
 result:=public.tahti_club_throne_v1();
 IF result->'owner'->>'name' IS DISTINCT FROM 'Throne North' OR (SELECT count(*) FROM tahti_competition.club_throne_history)<>3 THEN RAISE EXCEPTION 'snapshot not immutable'; END IF;
 IF result->'owner'->>'symbol' IS DISTINCT FROM 'castle' OR result->'history'->0->>'tone' IS DISTINCT FROM 'forest' THEN RAISE EXCEPTION 'historic crest changed'; END IF;
 -- Current week: equal wins, regions decide; current standings never become the current owner early.
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk,least(c,a),greatest(c,a),c);
 INSERT INTO tahti_competition.war_map VALUES(wk,7,c,rid);
 INSERT INTO tahti_competition.rooms(format,language,status,reward_reason) VALUES('clubs','tr','finished','awarded') RETURNING id INTO rid;
 INSERT INTO tahti_competition.war_results VALUES(rid,wk,least(b,d),greatest(b,d),b);
 result:=public.tahti_club_throne_v1();
 IF result->'owner'->>'club_id' IS DISTINCT FROM a::text OR result->'standings'->0->>'club_id' IS DISTINCT FROM c::text THEN RAISE EXCEPTION 'current ranking or current owner wrong'; END IF;
 IF result->'standings'->0->>'symbol' IS DISTINCT FROM 'bolt' THEN RAISE EXCEPTION 'current crest missing'; END IF;
 result:=public.tahti_club_war_map_v1();
 IF result->'regions'->7->>'symbol' IS DISTINCT FROM 'bolt' OR result->'regions'->7->>'tone' IS DISTINCT FROM 'ocean' THEN RAISE EXCEPTION 'map crest missing'; END IF;
 PERFORM set_config('request.jwt.claim.sub','',true);
 BEGIN PERFORM public.tahti_club_throne_v1(); RAISE EXCEPTION 'anonymous accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'unauthorized' THEN RAISE; END IF; END;
 IF has_function_privilege('anon','public.tahti_club_throne_v1()','execute') OR has_function_privilege('authenticated','tahti_competition.finalize_club_throne_weeks()','execute') OR has_table_privilege('authenticated','tahti_competition.club_throne_history','INSERT') THEN RAISE EXCEPTION 'privilege boundary'; END IF;
END $test$;
SELECT 'club-only crown, weekly ranking, tie, snapshot and access accepted' AS result;

ROLLBACK TO SAVEPOINT club_throne_qa;
RELEASE SAVEPOINT club_throne_qa;
