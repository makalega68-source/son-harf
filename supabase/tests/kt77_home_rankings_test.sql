-- Exact home-screen RPCs on synthetic test rows; no production data or changed views.
DO $$
BEGIN
 IF has_function_privilege('anon','public.weekly_top(integer)','execute')
 OR has_function_privilege('anon','public.my_weekly_rp()','execute')
 OR has_function_privilege('anon','public.get_club_directory_v1(integer)','execute')
 OR has_table_privilege('authenticated','public.weekly_rp','select') THEN
  RAISE EXCEPTION 'unexpected public access';
 END IF;
 IF NOT has_function_privilege('authenticated','public.weekly_top(integer)','execute')
 OR NOT has_function_privilege('authenticated','public.my_weekly_rp()','execute')
 OR NOT has_function_privilege('authenticated','public.get_club_directory_v1(integer)','execute') THEN
  RAISE EXCEPTION 'missing member access';
 END IF;
END $$;
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000002',true);
DO $$
DECLARE names text[]; scores int[]; photos text[]; teams text[]; points bigint[];
BEGIN
 SELECT array_agg(username ORDER BY rp DESC,user_id),array_agg(rp ORDER BY rp DESC,user_id),
 array_agg(avatar_url ORDER BY rp DESC,user_id)
 INTO names,scores,photos FROM public.weekly_top(3);
 IF names IS DISTINCT FROM ARRAY['Player 1','Player 2','Player 3']
 OR scores IS DISTINCT FROM ARRAY[274,176,168]
 OR photos IS DISTINCT FROM ARRAY['photo/1',NULL,'legacy/3']::text[] THEN
  RAISE EXCEPTION 'unexpected podium: %, %, %', names,scores,photos;
 END IF;
 IF public.my_weekly_rp()<>176 THEN RAISE EXCEPTION 'unexpected own RP'; END IF;
 SELECT array_agg(name ORDER BY weekly_points DESC,member_count DESC,lower(name)),
 array_agg(weekly_points ORDER BY weekly_points DESC,member_count DESC,lower(name))
 INTO teams,points FROM public.get_club_directory_v1(3);
 IF teams IS DISTINCT FROM ARRAY['Club 1','Club 2','Club 3']
 OR points IS DISTINCT FROM ARRAY[80,50,50]::bigint[] THEN
  RAISE EXCEPTION 'unexpected club podium: %, %',teams,points;
 END IF;
END $$;
SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000006',true);
DO $$ BEGIN
 IF public.my_weekly_rp()<>0 THEN RAISE EXCEPTION 'no activity must yield zero'; END IF;
END $$;
SELECT set_config('request.jwt.claim.sub','',true);
DO $$ BEGIN
 BEGIN PERFORM public.weekly_top(3); RAISE EXCEPTION 'anonymous data exposed';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_authenticated' THEN RAISE; END IF; END;
 BEGIN PERFORM public.my_weekly_rp(); RAISE EXCEPTION 'anonymous own score exposed';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_authenticated' THEN RAISE; END IF; END;
END $$;
RESET ROLE;
SELECT 'PASS exact weekly top 3 player and club RPCs, prior week, incomplete matches, tie, privacy and own points' AS result;
ROLLBACK;
