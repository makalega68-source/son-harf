DO $test$
DECLARE a uuid;b uuid;until_at timestamptz;result jsonb;
BEGIN
 SELECT id INTO a FROM public.profiles ORDER BY id LIMIT 1;
 SELECT id INTO b FROM public.profiles ORDER BY id OFFSET 1 LIMIT 1;
 SELECT expires_at INTO until_at FROM tahti_competition.legacy_personal_crown WHERE singleton;
 IF private.throne_champion_at(now()) IS DISTINCT FROM a THEN RAISE EXCEPTION 'earned crown lost'; END IF;
 IF private.throne_champion_at(until_at) IS NOT NULL OR private.throne_champion_at(until_at+interval '7 days') IS NOT NULL THEN RAISE EXCEPTION 'new individual crown after cutoff'; END IF;
 result:=public.get_throne_week_v1();
 IF (result->'me'->>'xp')::int<>1700 OR result->'previous_owner'->>'user_id' IS DISTINCT FROM a::text THEN RAISE EXCEPTION 'personal XP/legacy grant changed: %',result; END IF;
 UPDATE tahti_competition.legacy_personal_crown SET expires_at=now() WHERE singleton;
 result:=public.get_throne_week_v1();
 IF result->'previous_owner'<>'null'::jsonb OR (result->'me'->>'xp')::int<>1700 OR (SELECT count(*) FROM public.throne_xp_events)<>3 THEN RAISE EXCEPTION 'new individual crown or XP loss'; END IF;
 IF has_function_privilege('anon','public.get_throne_week_v1()','execute') OR has_function_privilege('authenticated','private.throne_champion_at(timestamptz)','execute') OR has_table_privilege('authenticated','tahti_competition.legacy_personal_crown','UPDATE') THEN RAISE EXCEPTION 'privilege boundary'; END IF;
END $test$;
SELECT 'legacy individual entitlement expires; XP and records preserved' AS result;
ROLLBACK TO SAVEPOINT legacy_crown_qa;
RELEASE SAVEPOINT legacy_crown_qa;
