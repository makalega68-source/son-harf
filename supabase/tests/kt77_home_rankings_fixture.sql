-- Disposable PostgreSQL only; minimal schema required by the actual V77 RPC migrations.
BEGIN;
CREATE ROLE anon NOLOGIN;
CREATE ROLE authenticated NOLOGIN;
CREATE ROLE service_role NOLOGIN;
CREATE SCHEMA auth;
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $$
 SELECT nullif(current_setting('request.jwt.claim.sub',true),'')::uuid
$$;
CREATE TABLE public.profiles (
 id uuid PRIMARY KEY, display_name text, avatar_url text, avatar_path text, avatar_visibility text
);
CREATE TABLE public.game_rooms (
 id uuid PRIMARY KEY, host_id uuid, guest_id uuid, winner_id uuid, status text,
 host_rounds int, guest_rounds int, created_at timestamptz, finished_at timestamptz
);
CREATE TABLE public.game_words (room_id uuid, player_id uuid);
CREATE TABLE public.clubs (id uuid PRIMARY KEY, name text, tag text, description text, owner_id uuid, max_members int);
CREATE TABLE public.club_members (club_id uuid, user_id uuid);
CREATE TABLE public.club_point_events (club_id uuid, points int, created_at timestamptz);
INSERT INTO public.profiles
 SELECT ('00000000-0000-0000-0000-'||lpad(i::text,12,'0'))::uuid,
 'Player '||i,'legacy/'||i,case when i=3 then null else 'photo/'||i end,
 case when i=2 then 'hidden' else 'public' end
 FROM generate_series(1,6) i;
INSERT INTO public.clubs
 SELECT ('10000000-0000-0000-0000-'||lpad(i::text,12,'0'))::uuid,
 'Club '||i,'C'||i,'',('00000000-0000-0000-0000-'||lpad(i::text,12,'0'))::uuid,30
 FROM generate_series(1,5) i;
INSERT INTO public.club_members SELECT id,owner_id FROM public.clubs;
INSERT INTO public.club_members VALUES ('10000000-0000-0000-0000-000000000002','00000000-0000-0000-0000-000000000006');
INSERT INTO public.club_point_events VALUES
 ('10000000-0000-0000-0000-000000000001',50,now()),
 ('10000000-0000-0000-0000-000000000001',30,now()),
 ('10000000-0000-0000-0000-000000000002',50,now()),
 ('10000000-0000-0000-0000-000000000003',50,now()),
 ('10000000-0000-0000-0000-000000000004',50,now()-interval '8 days'),
 ('10000000-0000-0000-0000-000000000004',50,now()-interval '8 days');
INSERT INTO public.game_rooms
 SELECT ('20000000-0000-0000-0000-'||lpad(r.id::text,12,'0'))::uuid,
 ('00000000-0000-0000-0000-'||lpad(r.host::text,12,'0'))::uuid,
 ('00000000-0000-0000-0000-'||lpad(r.guest::text,12,'0'))::uuid,
 ('00000000-0000-0000-0000-'||lpad(r.winner::text,12,'0'))::uuid,
 r.status,r.hr,r.gr,now()-make_interval(days=>r.days),now()-make_interval(days=>r.days)
 FROM (VALUES
 (1,1,2,1,'finished',2,1,0),
 (2,1,3,1,'finished',3,0,0),
 (3,2,4,2,'finished',2,1,0),
 (4,3,4,3,'finished',2,0,0),
 (5,4,5,4,'finished',99,0,8),
 (6,4,5,4,'active',99,0,0)
 ) r(id,host,guest,winner,status,hr,gr,days);
INSERT INTO public.game_words
 SELECT ('20000000-0000-0000-0000-'||lpad(r.room::text,12,'0'))::uuid,
 ('00000000-0000-0000-0000-'||lpad(r.player::text,12,'0'))::uuid
 FROM (VALUES (1,1),(1,1),(1,2),(2,1),(2,3),(3,2)) r(room,player);
