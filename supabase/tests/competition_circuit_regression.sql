-- Run after the migration in one transaction. Every fixture and result is rolled back.
do $test$
declare
 users uuid[]; a uuid; b uuid; outsider uuid; v jsonb; r uuid; req uuid:=gen_random_uuid();
 before_wallet jsonb; after_wallet jsonb; phase integer; n integer;
begin
 select array_agg(id) into users from(select id from public.profiles order by id limit 12)s;
 if cardinality(users)<3 then raise exception 'Need three profiles for rollback-only tests';end if;
 a:=users[1];b:=users[2];outsider:=users[3];
 select jsonb_agg(jsonb_build_array(id,diamonds,rating,wins,losses)) into before_wallet from public.profiles where id=any(users);
 perform set_config('request.jwt.claim.sub',a::text,true);
 v:=public.tahti_arena_open_v1('mind','tr',false,4);r:=(v->>'id')::uuid;
 if v->>'status'<>'waiting' or jsonb_array_length(v->'players')<>1 then raise exception 'waiting_without_fake_opponent';end if;
 perform set_config('request.jwt.claim.sub',b::text,true);
 v:=public.tahti_arena_join_v1(v->>'code');
 if v->>'status'<>'playing' or length(v->>'letters')<>7 then raise exception 'same_seven_letters';end if;
 update tahti_competition.rooms set letters='kalemir',starts_at=clock_timestamp()-interval '1 second',ends_at=clock_timestamp()+interval '60 seconds' where id=r;
 phase:=(v->>'phase_no')::integer;
 perform set_config('request.jwt.claim.sub',a::text,true);
 v:=public.tahti_arena_submit_v1(r,'KALEM',req,phase);
 if not(v->>'accepted')::boolean or (v->>'score0')::integer<>50 or (v->>'score1')::integer<>-1 then raise exception 'own_provisional_opponent_hidden';end if;
 v:=public.tahti_arena_submit_v1(r,'KALEM',req,phase);
 if (select count(*) from tahti_competition.moves where room_id=r)<>1 then raise exception 'retry_idempotency';end if;
 perform set_config('request.jwt.claim.sub',b::text,true);
 v:=public.tahti_arena_state_v1(r);
 if (v->>'rival_count')::int is distinct from 1 or v->>'score0'<>'-1' then raise exception 'rival_word_count_only';end if;
 if jsonb_array_length(v->'words')<>0 or v->>'last_word'<>'' then raise exception 'opponent_words_secret';end if;
 v:=public.tahti_arena_submit_v1(r,'KALEM',gen_random_uuid(),phase);
 update tahti_competition.moves set created_at=clock_timestamp()-interval '1 second' where room_id=r;
 v:=public.tahti_arena_submit_v1(r,'ELMA',gen_random_uuid(),phase);
 update tahti_competition.rooms set ends_at=clock_timestamp()-interval '1 second' where id=r;
 v:=public.tahti_arena_state_v1(r);
 if v->>'status'<>'finished' or (v->>'score0')::integer<>0 or (v->>'score1')::integer<>40 or (v->>'winner')::integer<>1 then raise exception 'shared_zero_unique_ten';end if;
 v:=public.tahti_arena_state_v1(r);
 if (select wins from tahti_competition.records where user_id=b and format='mind')<>1 then raise exception 'finish_once';end if;
 perform set_config('request.jwt.claim.sub',outsider::text,true);
 begin perform public.tahti_arena_state_v1(r);raise exception 'leaked_room';exception when others then if sqlerrm<>'circuit_not_participant' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',a::text,true);
 v:=public.tahti_arena_open_v1('deathmatch','tr',false,4);
 r:=(v->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);
 v:=public.tahti_arena_join_v1(v->>'code');
 -- Opposite winners in the first two rounds must enter the same ten-second final.
 perform tahti_competition.round_end(r,0);perform tahti_competition.round_end(r,1);
 v:=public.tahti_arena_state_v1(r);
 if v->>'phase'<>'final' or extract(epoch from (v->>'ends_at')::timestamptz-(v->>'starts_at')::timestamptz)<>10 then raise exception 'ten_second_simultaneous_final';end if;
 update tahti_competition.rooms set starts_at=clock_timestamp()-interval '1 second',target='k' where id=r;
 v:=public.tahti_arena_submit_v1(r,'KALEM',gen_random_uuid(),(v->>'phase_no')::int-1);
 if(v->>'accepted')::boolean then raise exception 'late_word_applied_to_next_phase';end if;
 perform public.tahti_arena_leave_v1(r);
 -- Three-castle attack, ownership, defense and capture counters.
 perform set_config('request.jwt.claim.sub',a::text,true);
 v:=public.tahti_arena_open_v1('castles','tr',false,4);r:=(v->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);v:=public.tahti_arena_join_v1(v->>'code');
 update tahti_competition.rooms set letters='kalemir',starts_at=clock_timestamp()-interval '1 second' where id=r;
 update tahti_competition.castles set health=20 where room_id=r and slot=1;
 perform set_config('request.jwt.claim.sub',a::text,true);
 v:=public.tahti_arena_submit_v1(r,'KALEM',gen_random_uuid(),(v->>'phase_no')::int,1,false);
 if (select owner from tahti_competition.castles where room_id=r and slot=1)<>0 or (v->>'flags0')::int<>1 then raise exception 'capture_and_flag';end if;
 update tahti_competition.moves set created_at=clock_timestamp()-interval '1 second' where room_id=r;
 v:=public.tahti_arena_submit_v1(r,'ELMA',gen_random_uuid(),(v->>'phase_no')::int,1,true);
 if (select health from tahti_competition.castles where room_id=r and slot=1)<>81 then raise exception 'defense_repair';end if;
 perform public.tahti_arena_leave_v1(r);
 -- Throne keeps the same roster and moves to the next game, ending early at 2-0.
 v:=public.tahti_arena_open_v1('throne','tr',false,4);r:=(v->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);v:=public.tahti_arena_join_v1(v->>'code');
 perform tahti_competition.round_end(r,0);v:=public.tahti_arena_state_v1(r);
 if v->>'phase'<>'castles' or jsonb_array_length(v->'players')<>2 then raise exception 'throne_same_opponent';end if;
 perform tahti_competition.round_end(r,0);v:=public.tahti_arena_state_v1(r);
 if v->>'status'<>'finished' or (v->>'wins0')::int<>2 then raise exception 'throne_best_of_three';end if;
 -- Both parties must consent; starting sides swap and previous results remain immutable.
 v:=public.tahti_arena_rematch_v1(r);
 if v->>'status'<>'finished' then raise exception 'unilateral_rematch';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);v:=public.tahti_arena_rematch_v1(r);
 if v->>'status'<>'playing' or (v->>'my_side')::int<>1 or (v->>'id')::uuid=r then raise exception 'mutual_rematch';end if;
 perform public.tahti_arena_leave_v1((v->>'id')::uuid);
 select jsonb_agg(jsonb_build_array(id,diamonds,rating,wins,losses)) into after_wallet from public.profiles where id=any(users);
 if before_wallet is distinct from after_wallet then raise exception 'classic_wallet_or_rating_changed';end if;
 if has_function_privilege('anon','public.tahti_arena_state_v1(uuid)','execute') or has_schema_privilege('authenticated','tahti_competition','usage') then raise exception 'private_schema_exposed';end if;
 select count(*) into n from pg_class c join pg_namespace ns on ns.oid=c.relnamespace where ns.nspname='tahti_competition' and c.relkind='r' and not c.relrowsecurity;
 if n<>0 then raise exception 'missing_rls';end if;
 if public.tahti_word_review_v1('tr','KİLİM')<>'sent' then raise exception 'review_creation';end if;
 if public.tahti_word_review_v1('tr','kilim')<>'already_sent' then raise exception 'review_repeat';end if;
 if has_function_privilege('anon','public.tahti_word_review_v1(text,text)','execute') or
    has_table_privilege('authenticated','tahti_competition.word_reviews','select') then raise exception 'exposed_review';end if;
 raise notice 'PASS: hidden words, 7 tiles, zero/10 scoring, replay, outsiders, final, stale phases, capture, defense, same rival, best-of-three, rematch, balances, RLS';
end $test$;
