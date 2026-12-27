DO $test$
DECLARE h uuid:='00000000-0000-0000-0000-000000000001'; g uuid:='00000000-0000-0000-0000-000000000002';
 outsider uuid:='00000000-0000-0000-0000-000000000003'; rid uuid:=gen_random_uuid(); r public.game_rooms;
 deadline timestamptz:=clock_timestamp()-interval '1 second';
BEGIN
 INSERT INTO public.game_rooms(id,host_id,guest_id,current_player_id,turn_deadline,host_score,host_round_score)
 VALUES(rid,h,g,h,deadline,10,9);
 PERFORM set_config('test.user_id',outsider::text,true);
 BEGIN
  PERFORM public.claim_turn_timeout_v2(rid,h,deadline);
  RAISE EXCEPTION 'outsider tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_participant' THEN RAISE; END IF; END;
 PERFORM set_config('test.user_id',g::text,true);
 r:=public.claim_turn_timeout_v2(rid,g,deadline);
 IF r.host_score<>10 THEN RAISE EXCEPTION 'stale player altered score'; END IF;
 r:=public.claim_turn_timeout_v2(rid,h,deadline-interval '1 second');
 IF r.host_score<>10 THEN RAISE EXCEPTION 'stale deadline altered score'; END IF;
 r:=public.claim_turn_timeout_v2(rid,h,deadline);
 IF r.host_score<>9 OR r.host_round_score<>8 OR r.host_round_words<>1 OR r.current_player_id<>g THEN
  RAISE EXCEPTION 'legacy expiry bypassed canonical slot'; END IF;
 r:=public.claim_turn_timeout_v2(rid,h,deadline);
 IF r.host_score<>9 OR r.host_round_words<>1 THEN RAISE EXCEPTION 'duplicate claim'; END IF;
 UPDATE public.game_rooms SET disconnected_player_id=g,reconnect_deadline=clock_timestamp()+interval '60 seconds',turn_deadline=deadline WHERE id=rid;
 r:=public.claim_turn_timeout_v2(rid,g,deadline);
 IF r.status<>'playing' OR r.guest_round_words<>0 THEN RAISE EXCEPTION 'reconnect grace bypassed'; END IF;
 UPDATE public.game_rooms SET disconnected_player_id=null,reconnect_deadline=null,status='sudden_death',current_player_id=h,turn_deadline=deadline WHERE id=rid;
 r:=public.claim_turn_timeout_v2(rid,h,deadline);
 IF r.status<>'finished' OR r.winner_id IS DISTINCT FROM g OR NOT r.stats_applied OR r.test_finish_count<>1 THEN
  RAISE EXCEPTION 'sudden death not finalized'; END IF;
 r:=public.claim_turn_timeout(rid);
 IF r.test_finish_count<>1 THEN RAISE EXCEPTION 'finish repeated'; END IF;
 UPDATE public.game_rooms SET guest_id=null,is_bot=true,status='sudden_death',current_player_id=h,
 turn_deadline=deadline,stats_applied=false,test_finish_count=0 WHERE id=rid;
 PERFORM set_config('test.user_id',outsider::text,true);
 BEGIN
  PERFORM public.claim_turn_timeout_v2(rid,h,deadline);
  RAISE EXCEPTION 'bot room outsider tolerated';
 EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'not_participant' THEN RAISE; END IF; END;
 PERFORM set_config('test.user_id',h::text,true);
 r:=public.claim_turn_timeout_v2(rid,h,deadline);
 IF r.status<>'finished' OR NOT r.winner_is_bot OR r.winner_id IS NOT NULL OR NOT r.stats_applied THEN
   RAISE EXCEPTION 'bot expiry result incorrect'; END IF;
END $test$;
SELECT 'timeout compatibility acceptance passed' AS result;
