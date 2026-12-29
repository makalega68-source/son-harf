begin;
do $test$
begin
 if has_function_privilege('anon','public.tahti_club_keep_v1()','EXECUTE')
    or not has_function_privilege('authenticated','public.tahti_club_keep_v1()','EXECUTE')
 then raise exception 'invalid permissions'; end if;
 perform set_config('request.jwt.claim.sub',gen_random_uuid()::text,true);
 begin
   perform public.tahti_club_keep_v1();
   raise exception 'clubless read allowed';
 exception when others then if sqlerrm<>'club_membership_required' then raise; end if; end;
end $test$;
select 'ok' result;
rollback;
