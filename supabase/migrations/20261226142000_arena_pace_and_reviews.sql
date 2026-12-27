-- Reveal the number of accepted moves in the current round only.
-- Hidden words, duplicates and provisional scores still use the original server rules.
CREATE OR REPLACE FUNCTION tahti_competition.snapshot(p_id uuid, p_user uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
declare r tahti_competition.rooms; s integer; hidden boolean; v jsonb;
begin
 select * into strict r from tahti_competition.rooms where id=p_id;
 select side into s from tahti_competition.players where room_id=p_id and user_id=p_user;
 if s is null then raise exception 'circuit_not_participant';end if;
 hidden:=r.status='playing' and r.phase in ('mind','final');
 v:=to_jsonb(r)-'public_queue';
 v:=v||jsonb_build_object('server_time',clock_timestamp(),'my_side',s,
  'rival_count',case when hidden then (select count(*) from tahti_competition.moves m
      join tahti_competition.players op on op.room_id=m.room_id and op.user_id=m.user_id
      where m.room_id=p_id and m.phase_no=r.phase_no and op.side<>s) else 0 end,
  'capacity',case when r.format='clubs' then 10 else 2 end,
  'score0',case when hidden and s<>0 then -1 else r.score0 end,
  'score1',case when hidden and s<>1 then -1 else r.score1 end,
  'players',(select coalesce(jsonb_agg(jsonb_build_object('id',p.user_id,'name',f.display_name,'side',p.side,'rematch',p.rematch,'withdrawn',p.withdrawn) order by p.side,p.joined_at),'[]') from tahti_competition.players p join public.profiles f on f.id=p.user_id where p.room_id=p_id),
  'castles',(select coalesce(jsonb_agg(to_jsonb(c)-'room_id' order by c.slot),'[]') from tahti_competition.castles c where room_id=p_id),
  'words',(select coalesce(jsonb_agg(jsonb_build_object('user_id',m.user_id,'word',m.word,'round',m.round_no,'phase_no',m.phase_no,'phase',m.phase,'points',m.points,'shared',not hidden and m.phase in ('mind','final') and exists(select 1 from tahti_competition.moves o join tahti_competition.players op on op.room_id=o.room_id and op.user_id=o.user_id join tahti_competition.players mp on mp.room_id=m.room_id and mp.user_id=m.user_id where o.room_id=m.room_id and o.phase_no=m.phase_no and o.word=m.word and op.side<>mp.side)) order by m.id desc),'[]') from (select * from tahti_competition.moves where room_id=p_id and (not hidden or user_id=p_user or phase_no<>r.phase_no) order by id desc limit 160)m),
  'streak',(select coalesce(max(streak),0) from tahti_competition.records where user_id=p_user and format=r.format));
 return v;
end $function$;

-- One public pool per format and language. If multiple candidates exist, prefer
-- similar ratings. After 45 seconds priority goes to the oldest waiting room.
CREATE OR REPLACE FUNCTION public.tahti_arena_open_v1(p_format text, p_language text DEFAULT 'tr'::text, p_public boolean DEFAULT true, p_region integer DEFAULT 4)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
   order by case when p_format='clubs' or q.created_at<=statement_timestamp()-interval '45 seconds' then -1
        else abs(coalesce((select rating from public.profiles where id=q.host_id),1000)::bigint
                 -coalesce((select rating from public.profiles where id=u),1000)::bigint) end,
        q.created_at,q.id for update of q skip locked limit 1;
 else r:=null;end if;
 if r.id is null then
  insert into tahti_competition.rooms(format,language,public_queue,host_id,host_club,region,host_name)
   values(p_format,lang,p_public,u,club,p_region,coalesce((select name from public.clubs where id=club),'')) returning * into r;
  insert into tahti_competition.players(room_id,user_id,side)values(r.id,u,0);
 else perform tahti_competition.join_room(r.id,u);end if;
 return tahti_competition.snapshot(r.id,u);
end $function$;

-- A review request never changes the dictionary or settles a match.
create table if not exists tahti_competition.word_reviews (
 user_id uuid not null references public.profiles(id) on delete cascade,
 language text not null check(language in ('tr','en')),
 word text not null check(char_length(word) between 2 and 30),
 created_at timestamptz not null default now(),
 primary key(user_id,language,word)
);
alter table tahti_competition.word_reviews enable row level security;
revoke all on tahti_competition.word_reviews from public,anon,authenticated;
create index if not exists review_by_date on tahti_competition.word_reviews(user_id,created_at);
create or replace function public.tahti_word_review_v1(p_language text,p_word text) returns text
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); w text;
begin
 if u is null then raise exception 'unauthorized'; end if;
 if p_language is null or p_language not in ('tr','en') or p_word is null or char_length(p_word)>30 then raise exception 'invalid_word'; end if;
 w:=public.normalize_game_word(p_language,trim(p_word));
 if w is null or length(w) not between 2 and 30 or
    (p_language='tr' and w !~ '^[abcçdefgğhıijklmnoöprsştuüvyz]+$') or
    (p_language='en' and w !~ '^[a-z]+$') then raise exception 'invalid_word'; end if;
 perform pg_advisory_xact_lock(hashtextextended('review:'||u::text,0));
 if exists(select 1 from tahti_competition.word_reviews where user_id=u and language=p_language and word=w) then return 'already_sent'; end if;
 if (select count(*) from tahti_competition.word_reviews where user_id=u and created_at>now()-interval '24 hours')>=10 then return 'limit'; end if;
 insert into tahti_competition.word_reviews(user_id,language,word) values(u,p_language,w);
 return 'sent';
end $$;
revoke all on function public.tahti_word_review_v1(text,text) from public,anon;
grant execute on function public.tahti_word_review_v1(text,text) to authenticated;
