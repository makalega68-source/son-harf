
-- Test fixture only: advance the server window using a controlled database operation.
CREATE FUNCTION private.shift_test_final(uuid,interval,interval) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
 ALTER TABLE public.game_rooms DISABLE TRIGGER zzz_sonharf_final_transition_v1;
 UPDATE public.game_rooms SET final_v1_start_at=clock_timestamp()+$2,turn_deadline=clock_timestamp()+$3 WHERE id=$1;
 ALTER TABLE public.game_rooms ENABLE TRIGGER zzz_sonharf_final_transition_v1;
END $$;
DO $test$
DECLARE h uuid:='00000000-0000-0000-0000-000000000001'; g uuid:='00000000-0000-0000-0000-000000000002';
 o uuid:='00000000-0000-0000-0000-000000000003'; rid uuid:=gen_random_uuid();
 r public.game_rooms; payload jsonb; letter text; deadline timestamptz; hword text; gword text; i int;
BEGIN
 INSERT INTO public.profiles(id) VALUES(h),(g),(o);
 -- One capable client is insufficient: retain the old round for all legacy opponents.
 INSERT INTO public.game_rooms(id,host_id,guest_id,current_player_id,turn_deadline,round_no,host_rounds,guest_rounds)
 VALUES(rid,h,g,h,clock_timestamp()+interval '10 seconds',2,1,1);
 PERFORM set_config('test.user_id',h::text,true);
 PERFORM public.register_sonharf_final_v1(rid);
 UPDATE public.game_rooms SET round_no=3 WHERE id=rid RETURNING * INTO r;
 IF r.final_v1_start_at IS NOT NULL OR r.status<>'playing' THEN RAISE EXCEPTION 'legacy client opted in without consent'; END IF;
 -- New room, both opt in.
 rid:=gen_random_uuid();
 INSERT INTO public.game_rooms(id,host_id,guest_id,current_player_id,turn_deadline,round_no,host_rounds,guest_rounds,room_mode)
 VALUES(rid,h,g,h,clock_timestamp()+interval '10 seconds',2,1,1,'private');
 PERFORM public.register_sonharf_final_v1(rid);
 PERFORM set_config('test.user_id',g::text,true);
 PERFORM public.register_sonharf_final_v1(rid);
 UPDATE public.game_rooms SET round_no=3 WHERE id=rid RETURNING * INTO r;
 IF r.status<>'sudden_death' OR r.turn_deadline-r.final_v1_start_at<>interval '10 seconds'
    OR r.final_v1_start_at<clock_timestamp()+interval '9 seconds' THEN RAISE EXCEPTION 'shared window incorrect'; END IF;
 deadline:=r.turn_deadline;
 payload:=public.get_sonharf_final_v1(rid);
 IF payload->>'prompt' IS NOT NULL OR (payload->>'prep_ms')::bigint<=0 THEN RAISE EXCEPTION 'prompt leaked before start'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,'aaaa');
 IF payload->>'reason'<>'preparing' THEN RAISE EXCEPTION 'early word accepted'; END IF;
 r:=public.pause_private_room(rid);
 IF r.status<>'sudden_death' OR r.turn_deadline<>deadline THEN RAISE EXCEPTION 'pause changed shared deadline'; END IF;
 PERFORM set_config('test.user_id',o::text,true);
 BEGIN PERFORM public.get_sonharf_final_v1(rid); RAISE EXCEPTION 'outsider tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_participant' THEN RAISE; END IF; END;
 PERFORM set_config('test.user_id',h::text,true);
 PERFORM private.shift_test_final(rid,interval '-1 second',interval '9 seconds');
 payload:=public.get_sonharf_final_v1(rid);
 letter:=payload->>'prompt';
 IF char_length(letter)<>1 THEN RAISE EXCEPTION 'missing prompt'; END IF;
 hword:=letter||'eeee'; gword:=letter||'iiiii';
 INSERT INTO public.game_words VALUES(rid,letter||'aaa');
 BEGIN PERFORM public.submit_word_v3(rid,hword); RAISE EXCEPTION 'legacy submit tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'simultaneous_final_only' THEN RAISE; END IF; END;
 BEGIN PERFORM public.switch_turn_after_failure(rid,'invalid_word'); RAISE EXCEPTION 'legacy failure tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'simultaneous_final_only' THEN RAISE; END IF; END;
 BEGIN PERFORM private.claim_last_letter_fair_hint_v1(rid,0); RAISE EXCEPTION 'final hint tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'final_hints_disabled' THEN RAISE; END IF; END;
 payload:=public.submit_sonharf_final_v1(rid,letter||'aaa');
 IF payload->>'reason'<>'word_already_used' THEN RAISE EXCEPTION 'duplicate history word accepted'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,'zzzzz');
 IF payload->>'reason'<>'not_in_dictionary' THEN RAISE EXCEPTION 'invalid word accepted'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,hword);
 IF NOT (payload->>'accepted')::boolean OR payload->'room'->>'final_v1_host_word' IS NOT NULL THEN RAISE EXCEPTION 'host privacy/acceptance failed'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,gword);
 IF (payload->>'accepted')::boolean THEN RAISE EXCEPTION 'locked word replaceable'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,hword);
 IF NOT (payload->>'accepted')::boolean THEN RAISE EXCEPTION 'retry not idempotent'; END IF;
 PERFORM set_config('test.user_id',g::text,true);
 payload:=public.get_sonharf_final_v1(rid);
 IF payload->'room'->>'final_v1_host_word' IS NOT NULL THEN RAISE EXCEPTION 'opponent word leaked'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,gword);
 IF NOT (payload->>'accepted')::boolean OR payload->'room'->>'status'<>'sudden_death' THEN RAISE EXCEPTION 'second player cannot submit'; END IF;
 r:=public.claim_turn_timeout(rid);
 IF r.status<>'sudden_death' THEN RAISE EXCEPTION 'premature result'; END IF;
 PERFORM private.shift_test_final(rid,interval '-11 seconds',interval '-1 second');
 payload:=public.get_sonharf_final_v1(rid);
 IF payload->'room'->>'winner_id' IS DISTINCT FROM g::text OR payload->'room'->>'final_v1_host_word' IS DISTINCT FROM hword
 OR payload->'room'->>'final_v1_guest_word' IS DISTINCT FROM gword THEN RAISE EXCEPTION 'final reveal/winner incorrect'; END IF;
 r:=public.claim_turn_timeout(rid);
 IF r.test_finish_count<>1 OR r.guest_rounds<>2 OR (SELECT valid_words FROM public.profiles WHERE id=g)<>1 THEN RAISE EXCEPTION 'statistics not exactly once'; END IF;
 -- Tie is a draw, not a race; a late word cannot change the result.
 rid:=gen_random_uuid();
 INSERT INTO public.game_rooms(id,host_id,guest_id,current_player_id,round_no,host_rounds,guest_rounds,final_v1_host_ready,final_v1_guest_ready)
 VALUES(rid,h,g,h,2,1,1,true,true);
 UPDATE public.game_rooms SET round_no=3 WHERE id=rid;
 PERFORM private.shift_test_final(rid,interval '-1 second',interval '9 seconds');
 letter:=public.get_sonharf_final_v1(rid)->>'prompt';
 PERFORM public.submit_sonharf_final_v1(rid,letter||'eeee');
 PERFORM set_config('test.user_id',h::text,true);
 PERFORM public.submit_sonharf_final_v1(rid,letter||'eeee');
 PERFORM private.shift_test_final(rid,interval '-11 seconds',interval '-1 second');
 r:=public.forfeit_room(rid);
 IF r.status<>'finished' OR r.winner_id IS NOT NULL OR r.winner_is_bot OR r.host_rounds<>1 OR r.guest_rounds<>1 THEN RAISE EXCEPTION 'equal length must draw'; END IF;
 payload:=public.submit_sonharf_final_v1(rid,letter||'oooooo');
 IF (payload->>'accepted')::boolean THEN RAISE EXCEPTION 'late final word accepted'; END IF;
 -- AI commits a dictionary word before player entry, with no extension on resume.
 rid:=gen_random_uuid();
 INSERT INTO public.game_rooms(id,host_id,is_bot,current_player_id,round_no,host_rounds,guest_rounds,final_v1_host_ready)
 VALUES(rid,h,true,h,2,1,1,true);
 UPDATE public.game_rooms SET round_no=3 WHERE id=rid RETURNING * INTO r;
 deadline:=r.turn_deadline;
 IF (SELECT guest_word FROM private.sonharf_final_v1 WHERE room_id=rid) IS NULL OR r.final_v1_guest_word IS NOT NULL THEN RAISE EXCEPTION 'AI commitment missing or exposed'; END IF;
 PERFORM set_config('test.user_id',o::text,true);
 BEGIN PERFORM public.forfeit_room(rid); RAISE EXCEPTION 'outsider forfeited bot room';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_participant' THEN RAISE; END IF; END;
 PERFORM set_config('test.user_id',h::text,true);
 r:=public.resume_premier_bot_match_v1(rid);
 IF r.turn_deadline<>deadline THEN RAISE EXCEPTION 'AI resume extended deadline'; END IF;
 r:=public.bot_take_turn(rid);
 IF r.turn_deadline<>deadline THEN RAISE EXCEPTION 'AI legacy turn extended deadline'; END IF;
 PERFORM private.shift_test_final(rid,interval '-11 seconds',interval '-1 second');
 r:=public.heartbeat_room(rid);
 IF r.status<>'finished' OR NOT r.winner_is_bot OR r.winner_id IS NOT NULL OR r.final_v1_guest_word IS NULL THEN RAISE EXCEPTION 'AI final resolution failed'; END IF;
END $test$;
SELECT 'simultaneous final acceptance passed' AS result;
