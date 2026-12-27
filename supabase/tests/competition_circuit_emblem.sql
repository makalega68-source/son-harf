SAVEPOINT club_emblem_qa;
DO $test$
DECLARE a uuid;b uuid;c uuid;club uuid:=gen_random_uuid();r jsonb;before_total bigint;
BEGIN
 SELECT id INTO a FROM public.profiles ORDER BY id LIMIT 1;
 SELECT id INTO b FROM public.profiles ORDER BY id OFFSET 1 LIMIT 1;
 SELECT id INTO c FROM public.profiles ORDER BY id OFFSET 2 LIMIT 1;
 INSERT INTO public.clubs(id,name,tag,owner_id) VALUES(club,'Emblem QA','EQA',a);
 INSERT INTO public.club_members(club_id,user_id,role) VALUES(club,a,'owner'),(club,b,'member');
 SELECT sum(diamonds) INTO before_total FROM public.profiles;
 PERFORM set_config('request.jwt.claim.sub',a::text,true);
 r:=public.get_club_emblem_v1(club);
 IF r->>'symbol'<>'shield' OR r->>'tone'<>'gold' OR EXISTS(SELECT 1 FROM tahti_competition.club_emblems WHERE club_id=club) THEN RAISE EXCEPTION 'invalid default'; END IF;
 r:=public.set_my_club_emblem_v1('castle','forest');
 IF r->>'club_id' IS DISTINCT FROM club::text OR r->>'symbol'<>'castle' OR r->>'tone'<>'forest' THEN RAISE EXCEPTION 'save failed'; END IF;
 BEGIN PERFORM public.set_my_club_emblem_v1('unapproved','forest'); RAISE EXCEPTION 'invalid accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_club_emblem' THEN RAISE; END IF; END;
 PERFORM set_config('request.jwt.claim.sub',b::text,true);
 BEGIN PERFORM public.set_my_club_emblem_v1('bolt','ember'); RAISE EXCEPTION 'member accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'club_owner_required' THEN RAISE; END IF; END;
 PERFORM set_config('request.jwt.claim.sub',c::text,true);
 BEGIN PERFORM public.set_my_club_emblem_v1('bolt','ember'); RAISE EXCEPTION 'outsider accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'club_owner_required' THEN RAISE; END IF; END;
 r:=public.get_club_emblem_v1(club);
 IF r->>'symbol'<>'castle' OR r->>'tone'<>'forest' OR (SELECT sum(diamonds) FROM public.profiles)<>before_total THEN RAISE EXCEPTION 'emblem or wallet altered'; END IF;
 IF has_function_privilege('anon','public.set_my_club_emblem_v1(text,text)','execute') OR has_table_privilege('authenticated','tahti_competition.club_emblems','UPDATE') THEN RAISE EXCEPTION 'access boundary'; END IF;
END $test$;
SELECT 'club emblem owner-only validation, free cosmetics and unchanged balances accepted' AS result;
ROLLBACK TO SAVEPOINT club_emblem_qa;
RELEASE SAVEPOINT club_emblem_qa;
