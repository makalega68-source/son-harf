-- Disposable users and clubs for the isolated CI database only.
-- Pin the three app RPCs as deployed on 2026-12-26. The isolated schema below is
-- deliberately small and rolls back, including the two owners' initial test balances.
create schema if not exists private;
alter table public.clubs add column description text;
create table public.diamond_ledger(user_id uuid,delta integer,reason text,item_id text);

CREATE OR REPLACE FUNCTION private.create_club_v1(p_name text, p_tag text, p_description text DEFAULT ''::text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_uid uuid:=auth.uid();
  v_name text:=btrim(coalesce(p_name,''));
  v_tag text:=upper(btrim(coalesce(p_tag,'')));
  v_description text:=btrim(coalesce(p_description,''));
  v_club uuid;
  v_balance integer;
  v_cost constant integer:=1000;
begin
  if v_uid is null then
    raise exception 'unauthorized';
  end if;

  if char_length(v_name) not between 3 and 24 then
    raise exception 'invalid_club_name';
  end if;
  if char_length(v_tag) not between 2 and 6
     or v_tag !~ '^[A-Z0-9ÇĞİÖŞÜ]+$'
  then
    raise exception 'invalid_club_tag';
  end if;
  if char_length(v_description)>180 then
    raise exception 'description_too_long';
  end if;

  select p.diamonds
  into v_balance
  from public.profiles p
  where p.id=v_uid
  for update;

  if not found then
    raise exception 'profile_not_found';
  end if;

  if exists(
    select 1
    from public.club_members cm
    where cm.user_id=v_uid
  ) then
    raise exception 'already_in_club';
  end if;

  if coalesce(v_balance,0)<v_cost then
    raise exception 'insufficient_club_creation_balance';
  end if;

  insert into public.clubs(name,tag,description,owner_id)
  values(v_name,v_tag,v_description,v_uid)
  returning id into v_club;

  insert into public.club_members(club_id,user_id,role)
  values(v_club,v_uid,'owner');

  update public.profiles
  set diamonds=diamonds-v_cost
  where id=v_uid;

  insert into public.diamond_ledger(user_id,delta,reason,item_id)
  values(v_uid,-v_cost,'club_creation:'||v_club::text,null);

  return v_club;
exception
  when unique_violation then
    if exists(
      select 1
      from public.club_members cm
      where cm.user_id=v_uid
    ) then
      raise exception 'already_in_club';
    end if;
    raise exception 'club_name_or_tag_taken';
end
$function$;

CREATE OR REPLACE FUNCTION public.create_club_v1(p_name text, p_tag text, p_description text DEFAULT ''::text)
 RETURNS uuid
 LANGUAGE sql
 SET search_path TO ''
AS $function$
  select private.create_club_v1(p_name,p_tag,p_description);
$function$;

CREATE OR REPLACE FUNCTION public.join_club_v1(p_club_id uuid)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  v_uid uuid:=auth.uid();
  v_max int;
  v_count int;
begin
  if v_uid is null then raise exception 'unauthorized'; end if;
  if exists(select 1 from public.club_members where user_id=v_uid) then raise exception 'already_in_club'; end if;

  select max_members into v_max
  from public.clubs
  where id=p_club_id
  for update;

  if v_max is null then raise exception 'club_not_found'; end if;

  select count(*)::int into v_count from public.club_members where club_id=p_club_id;
  if v_count>=v_max then raise exception 'club_full'; end if;

  insert into public.club_members(club_id,user_id,role)
  values(p_club_id,v_uid,'member');

  return p_club_id;
end $function$;

do $clubs$
declare u uuid[];a uuid:=gen_random_uuid();b uuid:=gen_random_uuid();v jsonb;rid uuid;roomcode text;i integer;wk date;n integer;
begin
 select array_agg(gen_random_uuid())into u from generate_series(1,11);
 for i in 1..11 loop
  insert into auth.users(id,aud,role,email,raw_app_meta_data,raw_user_meta_data,created_at,updated_at)
   values(u[i],'authenticated','authenticated','arena-'||u[i]||'@example.invalid','{}','{}',now(),now());
  insert into public.profiles(id,display_name)values(u[i],'ArenaQA'||substr(replace(u[i]::text,'-',''),1,10))on conflict(id)do nothing;
 end loop;
 perform set_config('request.jwt.claim.sub',u[11]::text,true);
 begin
  perform public.create_club_v1('No balance','QA11','');
  raise exception 'free_club_created';
 exception when others then if sqlerrm<>'insufficient_club_creation_balance' then raise;end if;end;
 update public.profiles set diamonds=1000 where id in (u[1],u[6]);
 for i in 1..10 loop
  perform set_config('request.jwt.claim.sub',u[i]::text,true);
  if i=1 then a:=public.create_club_v1('Arena QA North','QA1','');
  elsif i=6 then b:=public.create_club_v1('Arena QA South','QA2','');
  elsif public.join_club_v1(case when i<=5 then a else b end) is distinct from
           (case when i<=5 then a else b end) then raise exception 'club_join_return';
  end if;
 end loop;
 begin
  perform public.join_club_v1(a);
  raise exception 'double_membership';
 exception when others then if sqlerrm<>'already_in_club' then raise;end if;end;
 if (select count(*) from public.diamond_ledger where user_id in (u[1],u[6]) and delta=-1000)<>2
 or exists(select from public.profiles where id in (u[1],u[6]) and diamonds<>0) then raise exception 'creation_charge'; end if;
 raise notice 'PASS: two club owners charged once, 8 joins, insufficient funds and duplicate membership';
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
 -- Pin the rack and advance only the clock. Route every move through the production RPC.
 update tahti_competition.rooms set starts_at=clock_timestamp()-interval '1 second',letters='kalemir' where id=rid;
 for i in 1..10 loop
  perform set_config('request.jwt.claim.sub',u[i]::text,true);
  v:=public.tahti_arena_submit_v1(rid,'KALEM',gen_random_uuid(),1,
      case when i=5 then 2 else 1 end, i in (3,4,10));
  if (v->>'accepted')::boolean is not true then raise exception 'failed_move_%',i;end if;
 end loop;
 if not exists(select from tahti_competition.castles where room_id=rid and slot=1 and owner=1 and health=85 and captures=2)
 then raise exception 'club_capture_or_defense';end if;
 raise notice 'PASS: all ten public move RPCs, recapture and defense';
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
 -- A single prolific player cannot satisfy the five-member participation requirement.
 for i in 1..10 loop perform set_config('request.jwt.claim.sub',u[i]::text,true);v:=public.tahti_arena_rematch_v1(rid);end loop;
 rid:=(v->>'id')::uuid;
 insert into tahti_competition.moves(room_id,user_id,round_no,phase_no,phase,word,points,request_id)
 select rid,u[1],1,1,'castles','test-a-'||g,30,gen_random_uuid()from generate_series(1,5)g
 union all
 select rid,u[6],1,1,'castles','test-b-'||g,30,gen_random_uuid()from generate_series(1,5)g;
 perform tahti_competition.finish(rid,1);v:=public.tahti_arena_state_v1(rid);
 if v->>'reward_reason'<>'participation' then raise exception 'club_single_player_farmed_participation';end if;
 if exists(select 1 from tahti_competition.war_results where room_id=rid)then raise exception 'invalid_club_war_awarded';end if;
 raise notice 'PASS: five moves by one member per side cannot qualify a club for territory or war rewards';
 perform set_config('request.jwt.claim.sub',u[11]::text,true);
 v:=public.tahti_arena_open_v1('mind','tr',false,4);rid:=(v->>'id')::uuid;roomcode:=v->>'code';
 perform set_config('request.jwt.claim.sub',u[10]::text,true);v:=public.tahti_arena_join_v1(roomcode);
 delete from auth.users where id=u[11];
 v:=public.tahti_arena_state_v1(rid);
 if v->>'status'<>'finished' or (v->>'winner')::int<>1 then raise exception 'deleted_player_leaves_hanging_match';end if;
 begin perform public.tahti_arena_rematch_v1(rid);raise exception 'incomplete_rematch';exception when others then if sqlerrm<>'circuit_rematch_unavailable'then raise;end if;end;
 raise notice 'PASS: 5v5 readiness, outsiders, departure, territory, trophies, replay, empty rewards and deletion';
end $clubs$;
