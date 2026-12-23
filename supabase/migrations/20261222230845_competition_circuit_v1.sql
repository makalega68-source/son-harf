-- Additive competitive circuit. Classic games, wallets, purchases and ratings are untouched.
-- All clocks, words, rosters and results are authoritative. No paid power modifiers exist.
create schema if not exists tahti_competition;
revoke all on schema tahti_competition from public, anon, authenticated;

create table tahti_competition.rooms (
 id uuid primary key default gen_random_uuid(),
 code text not null unique default upper(substr(replace(gen_random_uuid()::text,'-',''),1,8)),
 format text not null check(format in ('deathmatch','mind','castles','throne','clubs')),
 language text not null check(language in ('tr','en')),
 public_queue boolean not null default false,
 status text not null default 'waiting' check(status in ('waiting','playing','finished','cancelled')),
 phase text not null default 'deathmatch', round_no integer not null default 1, phase_no integer not null default 0, overtime integer not null default 0,
 host_id uuid references public.profiles(id) on delete set null,
 host_club uuid references public.clubs(id) on delete set null,
 guest_club uuid references public.clubs(id) on delete set null,
 region integer not null default 4 check(region between 0 and 8),
 host_name text not null default '', guest_name text not null default '',
 starts_at timestamptz, ends_at timestamptz, turn_deadline timestamptz,
 turn_user uuid references public.profiles(id) on delete set null,
 letters text not null default '', target text not null default 'a',
 wins0 integer not null default 0, wins1 integer not null default 0,
 score0 integer not null default 0, score1 integer not null default 0,
 flags0 integer not null default 0, flags1 integer not null default 0,
 winner integer check(winner in (-1,0,1)), last_word text not null default '',
 last_action text not null default '', event_seq bigint not null default 0,
 history jsonb not null default '[]', created_at timestamptz not null default now(),
 finished_at timestamptz, reward_reason text not null default '', rematch_id uuid references tahti_competition.rooms(id) on delete set null
);
create table tahti_competition.players (
 room_id uuid not null references tahti_competition.rooms(id) on delete cascade,
 user_id uuid not null references public.profiles(id) on delete cascade,
 side integer not null check(side in (0,1)), rematch boolean not null default false,
 withdrawn boolean not null default false, joined_at timestamptz not null default now(),
 primary key(room_id,user_id)
);
create table tahti_competition.moves (
 id bigint generated always as identity primary key,
 room_id uuid not null references tahti_competition.rooms(id) on delete cascade,
 user_id uuid not null references public.profiles(id) on delete cascade,
 round_no integer not null, phase_no integer not null, phase text not null, word text not null,
 points integer not null, request_id uuid not null, target integer, defense boolean not null default false,
 created_at timestamptz not null default clock_timestamp(),
 unique(room_id,user_id,request_id), unique(room_id,round_no,phase_no,user_id,word)
);
create table tahti_competition.castles (
 room_id uuid not null references tahti_competition.rooms(id) on delete cascade,
 slot integer not null check(slot between 0 and 2), owner integer not null check(owner in (-1,0,1)),
 health integer not null check(health between 0 and 100), captures integer not null default 0,
 primary key(room_id,slot)
);
create table tahti_competition.records (
 user_id uuid not null references public.profiles(id) on delete cascade,
 format text not null, wins integer not null default 0, losses integer not null default 0,
 streak integer not null default 0, best_streak integer not null default 0,
 primary key(user_id,format)
);
create table tahti_competition.war_results (
 room_id uuid primary key references tahti_competition.rooms(id) on delete cascade,
 week_start date not null, club0 uuid not null references public.clubs(id) on delete cascade,
 club1 uuid not null references public.clubs(id) on delete cascade,
 winner uuid references public.clubs(id) on delete set null,
 unique(week_start,club0,club1), check(club0<club1)
);
create table tahti_competition.war_map (
 week_start date not null, region integer not null check(region between 0 and 8),
 owner uuid references public.clubs(id) on delete set null,
 room_id uuid references tahti_competition.rooms(id) on delete set null,
 primary key(week_start,region)
);
create index circuit_players_user_idx on tahti_competition.players(user_id,joined_at desc);
create index circuit_queue_idx on tahti_competition.rooms(format,language,created_at) where status='waiting' and public_queue;
create index circuit_moves_round_idx on tahti_competition.moves(room_id,phase_no,word);
alter table tahti_competition.rooms enable row level security;
alter table tahti_competition.players enable row level security;
alter table tahti_competition.moves enable row level security;
alter table tahti_competition.castles enable row level security;
alter table tahti_competition.records enable row level security;
alter table tahti_competition.war_results enable row level security;
alter table tahti_competition.war_map enable row level security;
revoke all on all tables in schema tahti_competition from public, anon, authenticated;
revoke all on all sequences in schema tahti_competition from public, anon, authenticated;

create function tahti_competition.letters(p_language text) returns text
language sql volatile set search_path='' as $$
 select (case when p_language='en' then array['aelrnst','aeimnrs','aelnopt','aeirstw']
 else array['kalemir','sanatık','aeklmrs','aeiklnr','aeklmtü','aeilmrs'] end)[1+floor(random()*case when p_language='en' then 4 else 6 end)::int]
$$;

create function tahti_competition.start_round(p_id uuid,p_phase text) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; t timestamptz:=clock_timestamp()+interval '3 seconds';
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.format='clubs' and exists(select 1 from tahti_competition.players p where p.room_id=p_id and not exists(select 1 from public.club_members m where m.user_id=p.user_id and m.club_id=case p.side when 0 then r.host_club else r.guest_club end)) then raise exception 'circuit_wrong_club';end if;
 delete from tahti_competition.castles where room_id=p_id;
 insert into tahti_competition.castles values(p_id,0,0,80,0),(p_id,1,-1,60,0),(p_id,2,1,80,0);
 update tahti_competition.rooms set status='playing',phase=p_phase,phase_no=phase_no+1,overtime=case when p_phase='final' then overtime+1 else 0 end,
  starts_at=t,ends_at=t+make_interval(secs=>case p_phase when 'final' then 10 when 'mind' then 60 when 'castles' then case when r.format='clubs' then 120 else 90 end else 60 end),
  turn_deadline=t+interval '15 seconds',
  turn_user=(select user_id from tahti_competition.players where room_id=p_id and side=case when r.round_no%2=1 then 0 else 1 end order by joined_at limit 1),
  letters=tahti_competition.letters(r.language),
  target=(case when r.language='en' then array['a','s','t','m'] else array['a','k','s','m'] end)[1+floor(random()*4)::int],
  score0=0,score1=0,flags0=0,flags1=0,last_word='',last_action='round_start',event_seq=event_seq+1 where id=p_id;
end $$;

create function tahti_competition.finish(p_id uuid,p_winner integer) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; p record; won boolean; wk date; inserted integer;
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.status='finished' then return;end if;
 update tahti_competition.rooms set status='finished',winner=p_winner,finished_at=clock_timestamp(),last_action='finish',event_seq=event_seq+1 where id=p_id;
 for p in select * from tahti_competition.players where room_id=p_id loop
  won:=p.side=p_winner;
  insert into tahti_competition.records(user_id,format,wins,losses,streak,best_streak)
   values(p.user_id,r.format,case when won then 1 else 0 end,case when p_winner>=0 and not won then 1 else 0 end,case when won then 1 else 0 end,case when won then 1 else 0 end)
   on conflict(user_id,format) do update set
    wins=tahti_competition.records.wins+excluded.wins,
    losses=tahti_competition.records.losses+excluded.losses,
    streak=case when won then tahti_competition.records.streak+1 when p_winner=-1 then tahti_competition.records.streak else 0 end,
    best_streak=greatest(tahti_competition.records.best_streak,case when won then tahti_competition.records.streak+1 else 0 end);
 end loop;
 if r.format='clubs' and r.host_club is not null and r.guest_club is not null then
  if exists(select 1 from generate_series(0,1) teams(side) where (select count(*) from tahti_competition.moves m join tahti_competition.players mp on mp.user_id=m.user_id and mp.room_id=m.room_id where m.room_id=p_id and mp.side=teams.side)<5) then
   update tahti_competition.rooms set reward_reason='participation' where id=p_id;return;
  end if;
  wk:=date_trunc('week',clock_timestamp() at time zone 'Europe/Istanbul')::date;
  insert into tahti_competition.war_results(room_id,week_start,club0,club1,winner)
   values(p_id,wk,least(r.host_club,r.guest_club),greatest(r.host_club,r.guest_club),case p_winner when 0 then r.host_club when 1 then r.guest_club end)
   on conflict(week_start,club0,club1) do nothing;
  get diagnostics inserted=row_count;
  update tahti_competition.rooms set reward_reason=case when inserted>0 then 'awarded' else 'weekly_limit' end where id=p_id;
  if inserted>0 and p_winner>=0 then
   insert into tahti_competition.war_map values(wk,r.region,case p_winner when 0 then r.host_club else r.guest_club end,p_id)
    on conflict(week_start,region) do update set owner=excluded.owner,room_id=excluded.room_id;
  end if;
 end if;
end $$;

create function tahti_competition.round_end(p_id uuid,p_winner integer) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; a integer; b integer; next_phase text;
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.status<>'playing' then return;end if;
 -- A tied throne stage is settled by equal ten-second overtime before advancing.
 if p_winner=-1 and r.format='throne' then
  if r.overtime>=3 then perform tahti_competition.finish(p_id,-1);return;end if;
  perform tahti_competition.start_round(p_id,'final');return;
 end if;
 a:=r.wins0+case when p_winner=0 then 1 else 0 end;
 b:=r.wins1+case when p_winner=1 then 1 else 0 end;
 update tahti_competition.rooms set wins0=a,wins1=b,
  history=history||jsonb_build_array(jsonb_build_object('round',round_no,'phase',phase,'winner',p_winner,'score0',score0,'score1',score1)) where id=p_id;
 if r.format not in ('deathmatch','throne') or a=2 or b=2 or (r.format='deathmatch' and r.round_no>=3) then
  perform tahti_competition.finish(p_id,p_winner);return;
 end if;
 update tahti_competition.rooms set round_no=round_no+1 where id=p_id;
 next_phase:=case when r.format='throne' then case r.round_no when 1 then 'castles' else 'mind' end
  when a=1 and b=1 then 'final' else 'deathmatch' end;
 perform tahti_competition.start_round(p_id,next_phase);
end $$;

create function tahti_competition.tick(p_id uuid) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; a integer; b integer; loser integer; t timestamptz:=clock_timestamp();
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 t:=clock_timestamp();
 if r.status='waiting' and t-r.created_at>interval '15 minutes' then
  update tahti_competition.rooms set status='cancelled' where id=p_id;return;
 end if;
 if r.status<>'playing' then return;end if;
 if r.phase='deathmatch' and t>=r.turn_deadline and r.turn_deadline<=r.ends_at then
  select side into loser from tahti_competition.players where room_id=p_id and user_id=r.turn_user;
  perform tahti_competition.round_end(p_id,1-loser);return;
 end if;
 if t<r.ends_at then return;end if;
 if r.phase in ('mind','final') then
  select coalesce(sum(case when p.side=0 then char_length(m.word)*10 else 0 end),0),
         coalesce(sum(case when p.side=1 then char_length(m.word)*10 else 0 end),0) into a,b
   from tahti_competition.moves m join tahti_competition.players p on p.room_id=m.room_id and p.user_id=m.user_id
   where m.room_id=p_id and m.phase_no=r.phase_no
    and not exists(select 1 from tahti_competition.moves o join tahti_competition.players op on op.room_id=o.room_id and op.user_id=o.user_id
       where o.room_id=m.room_id and o.phase_no=m.phase_no and o.word=m.word and op.side<>p.side);
  update tahti_competition.rooms set score0=a,score1=b where id=p_id;
 else
  a:=r.score0;b:=r.score1;
  if r.phase='castles' then
   a:=a+r.flags0*100+(select count(*)*200 from tahti_competition.castles where room_id=p_id and owner=0);
   b:=b+r.flags1*100+(select count(*)*200 from tahti_competition.castles where room_id=p_id and owner=1);
   update tahti_competition.rooms set score0=a,score1=b where id=p_id;
  end if;
 end if;
 perform tahti_competition.round_end(p_id,case when a>b then 0 when b>a then 1 else -1 end);
end $$;

create function tahti_competition.snapshot(p_id uuid,p_user uuid) returns jsonb
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; s integer; hidden boolean; v jsonb;
begin
 select * into strict r from tahti_competition.rooms where id=p_id;
 select side into s from tahti_competition.players where room_id=p_id and user_id=p_user;
 if s is null then raise exception 'circuit_not_participant';end if;
 hidden:=r.status='playing' and r.phase in ('mind','final');
 v:=to_jsonb(r)-'public_queue';
 v:=v||jsonb_build_object('server_time',clock_timestamp(),'my_side',s,
  'capacity',case when r.format='clubs' then 10 else 2 end,
  'score0',case when hidden and s<>0 then -1 else r.score0 end,
  'score1',case when hidden and s<>1 then -1 else r.score1 end,
  'players',(select coalesce(jsonb_agg(jsonb_build_object('id',p.user_id,'name',f.display_name,'side',p.side,'rematch',p.rematch,'withdrawn',p.withdrawn) order by p.side,p.joined_at),'[]') from tahti_competition.players p join public.profiles f on f.id=p.user_id where p.room_id=p_id),
  'castles',(select coalesce(jsonb_agg(to_jsonb(c)-'room_id' order by c.slot),'[]') from tahti_competition.castles c where room_id=p_id),
  'words',(select coalesce(jsonb_agg(jsonb_build_object('user_id',m.user_id,'word',m.word,'round',m.round_no,'phase_no',m.phase_no,'phase',m.phase,'points',m.points,'shared',m.phase in ('mind','final') and exists(select 1 from tahti_competition.moves o join tahti_competition.players op on op.room_id=o.room_id and op.user_id=o.user_id join tahti_competition.players mp on mp.room_id=m.room_id and mp.user_id=m.user_id where o.room_id=m.room_id and o.phase_no=m.phase_no and o.word=m.word and op.side<>mp.side)) order by m.id desc),'[]') from (select * from tahti_competition.moves where room_id=p_id and (not hidden or user_id=p_user or phase_no<>r.phase_no) order by id desc limit 160)m),
  'streak',(select coalesce(max(streak),0) from tahti_competition.records where user_id=p_user and format=r.format));
 return v;
end $$;

create function tahti_competition.join_room(p_id uuid,p_user uuid) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; club uuid; team integer; cap integer;
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if exists(select 1 from tahti_competition.players where room_id=p_id and user_id=p_user) then return;end if;
 if r.status<>'waiting' then raise exception 'circuit_room_closed';end if;
 cap:=case when r.format='clubs' then 5 else 1 end;
 if r.format='clubs' then
  select club_id into club from public.club_members where user_id=p_user limit 1;
  if club is null then raise exception 'circuit_club_required';end if;
  if club=r.host_club then team:=0;
  elsif r.guest_club is null then
   team:=1;update tahti_competition.rooms set guest_club=club,guest_name=(select name from public.clubs where id=club) where id=p_id;
  elsif club=r.guest_club then team:=1;
  else raise exception 'circuit_wrong_club';end if;
 else team:=1;end if;
 if (select count(*) from tahti_competition.players where room_id=p_id and side=team)>=cap then raise exception 'circuit_team_full';end if;
 insert into tahti_competition.players(room_id,user_id,side)values(p_id,p_user,team);
 if (select count(*) from tahti_competition.players where room_id=p_id)=cap*2 then
  perform tahti_competition.start_round(p_id,case r.format when 'throne' then 'deathmatch' when 'clubs' then 'castles' else r.format end);
 end if;
end $$;

create function public.tahti_arena_open_v1(p_format text,p_language text default 'tr',p_public boolean default true,p_region integer default 4) returns jsonb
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
  select q.* into r from tahti_competition.rooms q where q.public_queue and q.format=p_format and q.language=lang and q.status='waiting'
   and q.created_at>clock_timestamp()-interval '15 minutes'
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

create function public.tahti_arena_join_v1(p_code text) returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();rid uuid;active_id uuid;
begin
 if u is null then raise exception 'unauthorized';end if;
 perform pg_advisory_xact_lock(hashtextextended('circuit:'||u::text,0));
 select id into rid from tahti_competition.rooms where code=upper(trim(p_code));
 if rid is null then raise exception 'circuit_room_missing';end if;
 select r.id into active_id from tahti_competition.rooms r join tahti_competition.players p on p.room_id=r.id
  where p.user_id=u and r.status in ('waiting','playing') and not p.withdrawn and r.id<>rid order by r.created_at desc limit 1;
 if active_id is not null then
  perform tahti_competition.tick(active_id);
  if (select status from tahti_competition.rooms where id=active_id) in ('waiting','playing') then raise exception 'circuit_already_playing';end if;
 end if;
 perform tahti_competition.tick(rid);
 perform tahti_competition.join_room(rid,u);
 return tahti_competition.snapshot(rid,u);
end $$;

create function public.tahti_arena_state_v1(p_room_id uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();
begin
 if u is null then raise exception 'unauthorized';end if;
 if not exists(select 1 from tahti_competition.players where room_id=p_room_id and user_id=u) then raise exception 'circuit_not_participant';end if;
 perform tahti_competition.tick(p_room_id);
 return tahti_competition.snapshot(p_room_id,u);
end $$;

create function public.tahti_arena_submit_v1(p_room_id uuid,p_word text,p_request_id uuid,p_phase_no integer,p_target integer default 1,p_defense boolean default false) returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();r tahti_competition.rooms;s integer;w text;n integer;t timestamptz:=clock_timestamp();c tahti_competition.castles;d integer;captured boolean:=false;
begin
 if u is null then raise exception 'unauthorized';end if;
 select side into s from tahti_competition.players where room_id=p_room_id and user_id=u and not withdrawn;
 if s is null then raise exception 'circuit_not_participant';end if;
 select * into strict r from tahti_competition.rooms where id=p_room_id for update;
 t:=clock_timestamp();
 if exists(select 1 from tahti_competition.moves where room_id=p_room_id and user_id=u and request_id=p_request_id) then
  return tahti_competition.snapshot(p_room_id,u)||jsonb_build_object('accepted',true);end if;
 perform tahti_competition.tick(p_room_id);
 select * into strict r from tahti_competition.rooms where id=p_room_id;
 -- Tick may have advanced a round. Never apply a late request to its successor.
 if r.status<>'playing' or t<r.starts_at or p_phase_no is distinct from r.phase_no then return tahti_competition.snapshot(p_room_id,u)||jsonb_build_object('accepted',false);end if;
 if p_word is null or length(p_word)>40 or p_request_id is null then raise exception 'circuit_word_length';end if;
 w:=public.normalize_game_word(r.language,trim(p_word));n:=char_length(w);
 if n<3 or n>24 then raise exception 'circuit_word_length';end if;
 if not exists(select 1 from public.dictionary_words where language=r.language and normalized_word=w and active and game_allowed and not is_abbreviation and not is_proper_noun) then raise exception 'circuit_invalid_word';end if;
 if r.phase in ('mind','castles') and not public.arena_word_fits_letters_v1(w,r.letters) then raise exception 'circuit_letters_mismatch';end if;
 if r.phase in ('deathmatch','final') and left(w,char_length(r.target))<>r.target then raise exception 'circuit_target_mismatch';end if;
 if r.phase='deathmatch' and r.turn_user<>u then raise exception 'circuit_not_your_turn';end if;
 if exists(select 1 from tahti_competition.moves where room_id=p_room_id and phase_no=r.phase_no and word=w and (r.phase='deathmatch' or user_id=u)) then raise exception 'circuit_duplicate_word';end if;
 if exists(select 1 from tahti_competition.moves where room_id=p_room_id and user_id=u and created_at>t-interval '400 milliseconds') then raise exception 'circuit_too_fast';end if;
 if r.phase='castles' then
  if p_target not between 0 and 2 then raise exception 'circuit_bad_target';end if;
  select * into strict c from tahti_competition.castles where room_id=p_room_id and slot=p_target for update;
  if p_defense then
   if c.owner<>s then raise exception 'circuit_defend_own_castle';end if;
   if c.health=100 then raise exception 'circuit_castle_full';end if;
   update tahti_competition.castles set health=least(100,health+n*4)where room_id=p_room_id and slot=p_target;
  else
   if c.owner=s then raise exception 'circuit_attack_enemy_castle';end if;
   d:=n*6;captured:=c.health<=d;
   update tahti_competition.castles set health=case when captured then 65 else health-d end,owner=case when captured then s else owner end,captures=captures+case when captured then 1 else 0 end where room_id=p_room_id and slot=p_target;
  end if;
 end if;
 insert into tahti_competition.moves(room_id,user_id,round_no,phase_no,phase,word,points,request_id,target,defense)values(p_room_id,u,r.round_no,r.phase_no,r.phase,w,n*10,p_request_id,p_target,p_defense);
 update tahti_competition.rooms set score0=score0+case when s=0 then n*10 else 0 end,score1=score1+case when s=1 then n*10 else 0 end,
  flags0=flags0+case when captured and s=0 then 1 else 0 end,flags1=flags1+case when captured and s=1 then 1 else 0 end,
  last_word=case when r.phase in ('mind','final') then '' else w end,
  last_action=case when captured then 'capture' when p_defense and r.phase='castles' then 'defense' when n>=8 and r.phase='deathmatch' then 'critical' else 'word' end,
  event_seq=event_seq+1,
  target=case when r.phase='deathmatch' then right(w,1) else target end,
  turn_user=case when r.phase='deathmatch' then (select user_id from tahti_competition.players where room_id=p_room_id and side<>s limit 1) else turn_user end,
  turn_deadline=case when r.phase='deathmatch' then t+make_interval(secs=>case when n>=8 then 12 else 15 end) else turn_deadline end
 where id=p_room_id;
 return tahti_competition.snapshot(p_room_id,u)||jsonb_build_object('accepted',true);
end $$;

create function public.tahti_arena_leave_v1(p_room_id uuid) returns void
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();r tahti_competition.rooms;s integer;
begin
 if u is null then raise exception 'unauthorized';end if;
 select side into s from tahti_competition.players where room_id=p_room_id and user_id=u;
 if s is null then raise exception 'circuit_not_participant';end if;
 select * into strict r from tahti_competition.rooms where id=p_room_id for update;
 if r.status='waiting' then update tahti_competition.rooms set status='cancelled' where id=p_room_id;
 elsif r.status='playing' then
  update tahti_competition.players set withdrawn=true where room_id=p_room_id and user_id=u;
  if r.format<>'clubs' or not exists(select 1 from tahti_competition.players where room_id=p_room_id and side=s and not withdrawn) then
   perform tahti_competition.finish(p_room_id,1-s);
  end if;
 end if;
end $$;

create function public.tahti_arena_rematch_v1(p_room_id uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();r tahti_competition.rooms;rid uuid;
begin
 if u is null then raise exception 'unauthorized';end if;
 if not exists(select 1 from tahti_competition.players where room_id=p_room_id and user_id=u) then raise exception 'circuit_not_participant';end if;
 select * into strict r from tahti_competition.rooms where id=p_room_id for update;
 if r.status<>'finished' then raise exception 'circuit_not_finished';end if;
 if (select count(*) from tahti_competition.players where room_id=p_room_id)<>(case when r.format='clubs' then 10 else 2 end) then raise exception 'circuit_rematch_unavailable';end if;
 if r.rematch_id is not null then return tahti_competition.snapshot(r.rematch_id,u);end if;
 update tahti_competition.players set rematch=true where room_id=p_room_id and user_id=u;
 if exists(select 1 from tahti_competition.players where room_id=p_room_id and not rematch) then return tahti_competition.snapshot(p_room_id,u);end if;
 if exists(select 1 from tahti_competition.players p join tahti_competition.rooms ar on ar.id=p.room_id where p.user_id in(select user_id from tahti_competition.players where room_id=p_room_id) and ar.id<>p_room_id and ar.status in ('waiting','playing') and not p.withdrawn) then raise exception 'circuit_already_playing';end if;
 if r.format='clubs' and exists(select 1 from tahti_competition.players p where p.room_id=p_room_id and not exists(select 1 from public.club_members m where m.user_id=p.user_id and m.club_id=case p.side when 0 then r.host_club else r.guest_club end)) then raise exception 'circuit_wrong_club';end if;
 insert into tahti_competition.rooms(format,language,host_id,host_club,guest_club,host_name,guest_name,region)
  values(r.format,r.language,(select user_id from tahti_competition.players where room_id=p_room_id and side=1 limit 1),r.guest_club,r.host_club,r.guest_name,r.host_name,r.region) returning id into rid;
 insert into tahti_competition.players(room_id,user_id,side)select rid,user_id,1-side from tahti_competition.players where room_id=p_room_id;
 update tahti_competition.rooms set rematch_id=rid where id=p_room_id;
 perform tahti_competition.start_round(rid,case r.format when 'throne' then 'deathmatch' when 'clubs' then 'castles' else r.format end);
 return tahti_competition.snapshot(rid,u);
end $$;

create function public.tahti_club_war_map_v1() returns jsonb
language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();wk date:=date_trunc('week',clock_timestamp() at time zone 'Europe/Istanbul')::date;
begin
 if u is null then raise exception 'unauthorized';end if;
 return jsonb_build_object('week',wk,'resets_at',(wk+7)::timestamp at time zone 'Europe/Istanbul',
  'regions',(select coalesce(jsonb_agg(jsonb_build_object('region',g,'owner',m.owner,'name',coalesce(c.name,'')) order by g),'[]') from generate_series(0,8)g left join tahti_competition.war_map m on m.week_start=wk and m.region=g left join public.clubs c on c.id=m.owner),
  'standings',(select coalesce(jsonb_agg(to_jsonb(v)),'[]') from (select c.id,c.name,sum(case when c.id=w.winner then 3 else 1 end)::integer trophies from tahti_competition.war_results w join public.clubs c on c.id in(w.club0,w.club1) where w.week_start=wk group by c.id,c.name order by trophies desc,c.name limit 20)v));
end $$;


create function tahti_competition.profile_deleted() returns trigger
language plpgsql security definer set search_path='' as $$
declare r record;
begin
 for r in select p.room_id,p.side,q.status,q.format from tahti_competition.players p
  join tahti_competition.rooms q on q.id=p.room_id where p.user_id=old.id and q.status in ('waiting','playing')
  order by p.room_id for update of q
 loop
  if r.status='waiting' then update tahti_competition.rooms set status='cancelled' where id=r.room_id;
  else
   update tahti_competition.players set withdrawn=true where room_id=r.room_id and user_id=old.id;
   if r.format<>'clubs' or not exists(select 1 from tahti_competition.players where room_id=r.room_id and side=r.side and not withdrawn) then
    perform tahti_competition.finish(r.room_id,1-r.side);
   end if;
  end if;
 end loop;
 return old;
end $$;
create trigger circuit_profile_delete before delete on public.profiles
 for each row execute function tahti_competition.profile_deleted();
revoke all on all functions in schema tahti_competition from public,anon,authenticated;
revoke all on function public.tahti_arena_open_v1(text,text,boolean,integer),public.tahti_arena_join_v1(text),public.tahti_arena_state_v1(uuid),public.tahti_arena_submit_v1(uuid,text,uuid,integer,integer,boolean),public.tahti_arena_leave_v1(uuid),public.tahti_arena_rematch_v1(uuid),public.tahti_club_war_map_v1() from public,anon;
grant execute on function public.tahti_arena_open_v1(text,text,boolean,integer),public.tahti_arena_join_v1(text),public.tahti_arena_state_v1(uuid),public.tahti_arena_submit_v1(uuid,text,uuid,integer,integer,boolean),public.tahti_arena_leave_v1(uuid),public.tahti_arena_rematch_v1(uuid),public.tahti_club_war_map_v1() to authenticated;
