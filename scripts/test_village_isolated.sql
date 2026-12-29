create role anon;
create role authenticated;
create schema auth;
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('test.player',true),'')::uuid$$;
create schema tahti_competition;
create table public.profiles (id uuid primary key,wins int);
create table public.club_members(user_id uuid);
insert into public.profiles values ('10000000-0000-0000-0000-000000000001',10),('10000000-0000-0000-0000-000000000002',0);
insert into public.club_members select id from public.profiles;
\i supabase/migrations/20261229145140_tahti_village_v1.sql
set role authenticated;
do $$
declare a uuid:='10000000-0000-0000-0000-000000000001'; b uuid:='10000000-0000-0000-0000-000000000002'; r jsonb;
begin
 perform set_config('test.player',a::text,true);
 assert (public.tahti_village_v1(a)->>'seals')::int=10;
 r:=public.tahti_village_v1(a,0,2,1,true,1);
 assert (r->>'seals')::int=9 and (r->>'roof')::int=2;
 begin perform public.tahti_village_v1(a,0,0);raise exception 'stale request accepted';
 exception when others then if sqlerrm<>'village_changed' then raise; end if;end;
 perform public.tahti_village_v1(a,1,null,null,null,2);
 r:=public.tahti_village_v1(a,2,null,null,null,3);
 assert (r->>'seals')::int=0 and (r->>'night')::boolean;
 perform set_config('test.player',b::text,true);
 begin perform public.tahti_village_v1(a);raise exception 'foreign access';
 exception when others then if sqlerrm<>'unauthorized' then raise;end if;end;
 begin perform public.tahti_village_v1(b,0,1,1,false,1);raise exception 'free upgrade';
 exception when others then if sqlerrm<>'insufficient_seals' then raise;end if;end;
 assert (public.tahti_village_v1(b)->>'revision')::int=0;
 assert not has_function_privilege('anon','public.tahti_village_v1(uuid,bigint,integer,integer,boolean,integer)','EXECUTE');
end $$;