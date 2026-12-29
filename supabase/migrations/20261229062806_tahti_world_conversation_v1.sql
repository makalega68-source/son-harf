-- Separate public conversation. No room or club rows are copied.
create table private.tahti_world_messages (
 id uuid primary key default gen_random_uuid(),
 sender_id uuid not null references public.profiles(id) on delete cascade,
 request_id uuid not null,
 body text not null check (char_length(body) between 1 and 300),
 created_at timestamptz not null default clock_timestamp(),
 unique(sender_id,request_id)
);
alter table private.tahti_world_messages enable row level security;
revoke all on private.tahti_world_messages from public, anon, authenticated;
create index tahti_world_recent on private.tahti_world_messages(created_at desc,id desc);
create index tahti_world_sender on private.tahti_world_messages(sender_id,created_at desc);

create function private.tahti_world_actor() returns uuid language plpgsql stable security definer set search_path='' as $$
declare u uuid:=auth.uid();
begin
 if u is null or not exists(select 1 from auth.users a join public.profiles p on p.id=a.id
   where a.id=u and not coalesce(a.is_anonymous,false) and a.deleted_at is null
   and (a.banned_until is null or a.banned_until<=now()))
 then raise exception 'world_membership_required'; end if;
 if not public.sonharf_config_enabled('chat_enabled',true) then raise exception 'chat_disabled'; end if;
 return u;
end $$;
revoke all on function private.tahti_world_actor() from public,anon,authenticated;

create function public.tahti_world_feed_v1()
returns table(id uuid,sender_id uuid,display_name text,body text,created_at timestamptz)
language plpgsql stable security definer set search_path='' as $$
declare u uuid:=private.tahti_world_actor();
begin
 return query select m.id,m.sender_id,p.display_name::text,m.body,m.created_at
 from private.tahti_world_messages m join public.profiles p on p.id=m.sender_id
 where m.created_at>now()-interval '15 days'
 and not exists(select 1 from public.user_blocks b where
 (b.blocker_id=u and b.blocked_id=m.sender_id) or (b.blocker_id=m.sender_id and b.blocked_id=u))
 order by m.created_at desc,m.id desc limit 100;
end $$;
revoke all on function public.tahti_world_feed_v1() from public,anon,authenticated;
grant execute on function public.tahti_world_feed_v1() to authenticated;

create function public.tahti_world_send_v1(p_body text,p_request_id uuid)
returns uuid language plpgsql security definer set search_path='' as $$
declare u uuid:=private.tahti_world_actor(); msg text:=btrim(regexp_replace(p_body,'[[:space:]]+',' ','g'));
 prev private.tahti_world_messages%rowtype; sent uuid;
begin
 if p_request_id is null or msg is null or char_length(msg) not between 1 and 300
 or msg ~ '[[:cntrl:]]' or msg ~ U&'[\200B-\200F\202A-\202E\2060-\206F\FEFF]'
 then raise exception 'chat_invalid_text'; end if;
 perform pg_advisory_xact_lock(170892,hashtext(u::text));
 if exists(select 1 from public.profiles where id=u and chat_suspended_until>clock_timestamp())
 then raise exception 'chat_suspended'; end if;
 select * into prev from private.tahti_world_messages where sender_id=u and request_id=p_request_id;
 if found then
  if prev.body<>msg then raise exception 'chat_request_conflict'; end if;
  return prev.id;
 end if;
 if exists(select 1 from private.tahti_world_messages m where m.sender_id=u and m.created_at>clock_timestamp()-interval '30 seconds'
   having count(*)>=6 or max(m.created_at)>clock_timestamp()-interval '2 seconds' or bool_or(lower(m.body)=lower(msg)))
 then raise exception 'chat_rate_limited'; end if;
 insert into private.tahti_world_messages(sender_id,request_id,body) values(u,p_request_id,msg) returning id into sent;
 return sent;
end $$;
revoke all on function public.tahti_world_send_v1(text,uuid) from public,anon,authenticated;
grant execute on function public.tahti_world_send_v1(text,uuid) to authenticated;
select cron.schedule('tahti_world_retention_v1','17 * * * *',
  $job$delete from private.tahti_world_messages where created_at < now()-interval '15 days'$job$);
