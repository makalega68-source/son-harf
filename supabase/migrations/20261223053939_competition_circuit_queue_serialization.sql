create or replace function public.tahti_arena_open_v1(p_format text,p_language text default 'tr',p_public boolean default true,p_region integer default 4) returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();r tahti_competition.rooms; lang text:=case when p_language='en' then 'en' else 'tr' end;club uuid;
begin
 if u is null then raise exception 'unauthorized';end if;
 if p_format not in ('deathmatch','mind','castles','throne','clubs') or p_region not between 0 and 8 then raise exception 'circuit_bad_mode';end if;
 -- Serializes concurrent create/join requests for this player without touching classic queues.
 perform pg_advisory_xact_lock(hashtextextended('circuit:'||u::text,0));
 select r0.* into r from tahti_competition.rooms r0 join tahti_competition.players p on p.room_id=r0.id
  where p.user_id=u and r0.status in ('waiting','playing') and not p.withdrawn order by r0.created_at desc limit 1 for update of r0;
 if r.id is not null then
  perform tahti_competition.tick(r.id);
  if (select status from tahti_competition.rooms where id=r.id) in ('waiting','playing') then return tahti_competition.snapshot(r.id,u);end if;
 end if;
 if p_format='clubs' then
  select club_id into club from public.club_members where user_id=u limit 1;
  if club is null then raise exception 'circuit_club_required';end if;
 end if;
 if p_public then
  -- Keep the empty-queue decision and insert in one ordered transaction.
  perform pg_advisory_xact_lock(hashtextextended('circuit:queue:'||p_format||':'||lang,0));
  select q.* into r from tahti_competition.rooms q where q.public_queue and q.format=p_format and q.language=lang and q.status='waiting'
   and (p_format<>'clubs' or q.region=p_region)
   and q.created_at>clock_timestamp()-interval '15 minutes'
   and exists(select 1 from tahti_competition.players where room_id=q.id and side=0 and not withdrawn)
   and (p_format<>'clubs' or ((q.host_club=club and (select count(*) from tahti_competition.players where room_id=q.id and side=0)<5)
      or (q.guest_club=club and (select count(*) from tahti_competition.players where room_id=q.id and side=1)<5)
      or (q.host_club<>club and q.guest_club is null)))
   order by q.created_at for update skip locked limit 1;
 else r:=null;end if;
 if r.id is null then
  insert into tahti_competition.rooms(format,language,public_queue,host_id,host_club,region,host_name)
   values(p_format,lang,p_public,u,club,p_region,coalesce((select name from public.clubs where id=club),'')) returning * into r;
  insert into tahti_competition.players(room_id,user_id,side)values(r.id,u,0);
 else perform tahti_competition.join_room(r.id,u);end if;
 return tahti_competition.snapshot(r.id,u);
end $$;
