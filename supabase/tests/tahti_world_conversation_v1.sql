begin;
do $test$
declare a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); req uuid:=gen_random_uuid(); m uuid;
begin
 if has_table_privilege('authenticated','private.tahti_world_messages','SELECT') or
 has_function_privilege('anon','public.tahti_world_feed_v1()','execute') then raise exception 'unexpected public access'; end if;
 insert into auth.users(id,raw_user_meta_data,is_anonymous) values(a,'{}',false),(b,'{}',false);
 perform set_config('request.jwt.claim.sub',a::text,true);
 m:=public.tahti_world_send_v1('  Merhaba   dünya ',req);
 if public.tahti_world_send_v1('Merhaba dünya',req)<>m then raise exception 'replay'; end if;
 begin
  perform public.tahti_world_send_v1('spam',gen_random_uuid());
  raise exception 'cooldown broken';
 exception when others then if sqlerrm<>'chat_rate_limited' then raise; end if; end;
 perform set_config('request.jwt.claim.sub',b::text,true);
 if not exists(select 1 from public.tahti_world_feed_v1() where id=m and sender_id=a and body='Merhaba dünya') then raise exception 'missing'; end if;
 insert into public.user_blocks(blocker_id,blocked_id) values(a,b);
 if exists(select 1 from public.tahti_world_feed_v1() where id=m) then raise exception 'blocked'; end if;
 update public.profiles set chat_suspended_until=now()+interval '1 minute' where id=b;
 begin
  perform public.tahti_world_send_v1('blocked',gen_random_uuid());
  raise exception 'suspension broken';
 exception when others then if sqlerrm<>'chat_suspended' then raise; end if; end;
 update auth.users set is_anonymous=true where id=b;
 begin
  perform public.tahti_world_feed_v1();
  raise exception 'anon broken';
 exception when others then if sqlerrm<>'world_membership_required' then raise; end if; end;
end $test$;
select 'world_chat_pass' result;
rollback;
