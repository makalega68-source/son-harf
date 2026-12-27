-- Isolated CI database only. Never apply this fixture to a hosted project.
begin;
create role anon;
create role authenticated;
create schema auth;
create table auth.users(id uuid primary key,aud text,role text,email text,raw_app_meta_data jsonb,raw_user_meta_data jsonb,created_at timestamptz,updated_at timestamptz);
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
create table public.profiles(id uuid primary key references auth.users(id) on delete cascade,display_name text not null,diamonds integer not null default 0,rating integer not null default 1000,wins integer not null default 0,losses integer not null default 0);
create table public.clubs(id uuid primary key default gen_random_uuid(),name text not null,tag text not null,owner_id uuid references public.profiles(id) on delete cascade,max_members integer not null default 30,updated_at timestamptz not null default now());
create table public.club_members(club_id uuid references public.clubs(id) on delete cascade,user_id uuid unique references public.profiles(id) on delete cascade,role text,primary key(club_id,user_id));
create table public.dictionary_words(language text,normalized_word text,active boolean default true,game_allowed boolean default true,is_abbreviation boolean default false,is_proper_noun boolean default false);
insert into public.dictionary_words(language,normalized_word)values('tr','kalem'),('tr','elma'),('tr','kalemlik'),('tr','merak'),('tr','kira'),('tr','masal');
create function public.normalize_game_word(p_language text,p_word text) returns text language sql immutable as $$
select case when p_language='tr' then lower(translate(trim(p_word),'Iİ','ıi'))else lower(trim(p_word))end
$$;
create function public.arena_word_fits_letters_v1(p_word text,p_letters text)returns boolean language sql immutable as $$
with wc as(select ch,count(*)n from regexp_split_to_table(p_word,'')ch group by ch),
lc as(select ch,count(*)n from regexp_split_to_table(p_letters,'')ch group by ch)
select coalesce(bool_and(wc.n<=coalesce(lc.n,0)),true)from wc left join lc using(ch)
$$;
do $fixture$ declare u uuid;begin
for i in 1..3 loop
u:=gen_random_uuid();insert into auth.users(id)values(u);
insert into public.profiles(id,display_name)values(u,'Fixture'||i);
end loop;end $fixture$;
