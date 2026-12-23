-- Disposable users and clubs for the isolated CI database only.
do $clubs$
declare u uuid[];a uuid:=gen_random_uuid();b uuid:=gen_random_uuid();v jsonb;rid uuid;roomcode text;i integer;wk date;n integer;
begin
 select array_agg(gen_random_uuid())into u from generate_series(1,11);
 for i in 1..11 loop
  insert into auth.users(id,aud,role,email,raw_app_meta_data,raw_user_meta_data,created_at,updated_at)
   values(u[i],'authenticated','authenticated','arena-'||u[i]||'@example.invalid','{}','{}',now(),now());
  insert into public.profiles(id,display_name)values(u[i],'ArenaQA'||substr(replace(u[i]::text,'-',''),1,10))on conflict(id)do nothing;
 end loop;
 insert into public.clubs(id,name,tag,owner_id)values(a,'ArenaQA'||substr(a::text,1,8),'Q'||upper(substr(a::text,1,5)),u[1]),(b,'ArenaQA'||substr(b::text,1,8),'Q'||upper(substr(b::text,1,5)),u[6]);
 for i in 1..10 loop
  insert into public.club_members(club_id,user_id,role)values(case when i<=5 then a else b end,u[i],case when i in(1,6)then 'owner'else 'member'end)on conflict(user_id)do nothing;
 end loop;
 perform set_config('request.jwt.claim.sub',u[1]::text,true);
 v:=public.tahti_arena_open_v1('clubs','tr',false,2);rid:=(v->>'id')::uuid;roomcode:=v->>'code';
 for i in 2..9 loop
  perform set_config('request.jwt.claim.sub',u[i]::text,true);v:=public.tahti_arena_join_v1(roomcode);
  if v->>'status'<>'waiting' then raise exception 'club_started_without_ten_players';end if;
 end loop;
 perform set_config('request.jwt.claim.sub',u[11]::text,true);
 begin perform public.tahti_arena_join_v1(roomcode);raise exception 'clubless_joined';exception when others then if sqlerrm<>'circuit_club_required'then raise;end if;end;
 perform set_config('request.jwt.claim.sub',u[10]::text,true);v:=public.tahti_arena_join_v1(roomcode);
 if v->>'status'<>'playing' or jsonb_array_length(v->'players')<>10 then raise exception 'club_roster';end if;
 insert into tahti_competition.moves(room_id,user_id,round_no,phase_no,phase,word,points,request_id)
 select rid,u[g],1,1,'castles','kalem',50,gen_random_uuid()from generate_series(1,10)g;
 perform set_config('request.jwt.claim.sub',u[1]::text,true);perform public.tahti_arena_leave_v1(rid);
 v:=public.tahti_arena_state_v1(rid);
 if v->>'status'<>'playing' then raise exception 'single_departure_forfeits_team';end if;
 begin perform public.tahti_arena_submit_v1(rid,'ELMA',gen_random_uuid(),1);raise exception 'withdrawn_submitted';exception when others then if sqlerrm<>'circuit_not_participant'then raise;end if;end;
 for i in 2..5 loop perform set_config('request.jwt.claim.sub',u[i]::text,true);perform public.tahti_arena_leave_v1(rid);end loop;
 perform set_config('request.jwt.claim.sub',u[6]::text,true);v:=public.tahti_arena_state_v1(rid);
 if v->>'status'<>'finished' or (v->>'winner')::int<>1 or v->>'reward_reason'<>'awarded' then raise exception 'club_war_result';end if;
 wk:=date_trunc('week',now()at time zone'Europe/Istanbul')::date;
 if not exists(select 1 from tahti_competition.war_map where week_start=wk and region=2 and owner=b)then raise exception 'club_map_capture';end if;
 v:=public.tahti_club_war_map_v1();if jsonb_array_length(v->'regions')<>9 then raise exception 'weekly_nine_regions';end if;
 for i in 1..10 loop perform set_config('request.jwt.claim.sub',u[i]::text,true);v:=public.tahti_arena_rematch_v1(rid);end loop;
 rid:=(v->>'id')::uuid;
 insert into tahti_competition.moves(room_id,user_id,round_no,phase_no,phase,word,points,request_id)
 select rid,u[g],1,1,'castles','elma',40,gen_random_uuid()from generate_series(1,10)g;
 perform tahti_competition.finish(rid,1);v:=public.tahti_arena_state_v1(rid);
 select count(*)into n from tahti_competition.war_results where week_start=wk and club0=least(a,b)and club1=greatest(a,b);
 if n<>1 or v->>'reward_reason'<>'weekly_limit' then raise exception 'club_weekly_reward_replay';end if;
 for i in 1..10 loop perform set_config('request.jwt.claim.sub',u[i]::text,true);v:=public.tahti_arena_rematch_v1(rid);end loop;
 rid:=(v->>'id')::uuid;perform tahti_competition.finish(rid,0);v:=public.tahti_arena_state_v1(rid);
 if v->>'reward_reason'<>'participation' then raise exception 'empty_forfeit_reward';end if;
 perform set_config('request.jwt.claim.sub',u[11]::text,true);
 v:=public.tahti_arena_open_v1('mind','tr',false,4);rid:=(v->>'id')::uuid;roomcode:=v->>'code';
 perform set_config('request.jwt.claim.sub',u[10]::text,true);v:=public.tahti_arena_join_v1(roomcode);
 delete from auth.users where id=u[11];
 v:=public.tahti_arena_state_v1(rid);
 if v->>'status'<>'finished' or (v->>'winner')::int<>1 then raise exception 'deleted_player_leaves_hanging_match';end if;
 begin perform public.tahti_arena_rematch_v1(rid);raise exception 'incomplete_rematch';exception when others then if sqlerrm<>'circuit_rematch_unavailable'then raise;end if;end;
 raise notice 'PASS: 5v5 readiness, outsiders, departure, territory, trophies, replay, empty rewards and deletion';
end $clubs$;
