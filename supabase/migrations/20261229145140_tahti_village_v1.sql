create table tahti_competition.village_style_v1 (
  player uuid primary key references public.profiles(id) on delete cascade,
  roof integer not null default 0 check (roof between 0 and 2),
  banner integer not null default 0 check (banner between 0 and 2),
  night boolean not null default false,
  house integer not null default 0 check (house between 0 and 3),
  revision bigint not null default 0,
  updated_at timestamptz not null default now()
);
alter table tahti_competition.village_style_v1 enable row level security;
revoke all on tahti_competition.village_style_v1 from public, anon, authenticated;

-- Only the authenticated player's own village. No coins, purchases or match stats are modified.
create function public.tahti_village_v1(p_actor uuid, p_revision bigint default null,
  p_roof integer default null, p_banner integer default null, p_night boolean default null,
  p_house integer default null) returns jsonb language plpgsql security definer set search_path='' as $$
declare
  u uuid:=auth.uid(); earned bigint; spent bigint; v tahti_competition.village_style_v1%rowtype;
begin
  if u is null or p_actor is distinct from u then raise exception 'unauthorized'; end if;
  select greatest(coalesce(wins,0),0) into earned from public.profiles where id=u;
  if not found then raise exception 'profile_required'; end if;
  if p_revision is not null then
    if not exists(select 1 from public.club_members where user_id=u) then raise exception 'membership_required'; end if;
    insert into tahti_competition.village_style_v1(player) values(u) on conflict do nothing;
    select * into strict v from tahti_competition.village_style_v1 where player=u for update;
    if p_revision<>v.revision then raise exception 'village_changed'; end if;
    if p_house is not null then
      if p_house<>v.house+1 or p_house>3 then raise exception 'invalid_upgrade'; end if;
      if earned < (array[1,4,10])[p_house] then raise exception 'insufficient_seals'; end if;
    end if;
    update tahti_competition.village_style_v1 set roof=coalesce(p_roof,roof),
        banner=coalesce(p_banner,banner), night=coalesce(p_night,night),
        house=coalesce(p_house,house), revision=revision+1, updated_at=now()
        where player=u returning * into v;
  else
    select * into v from tahti_competition.village_style_v1 where player=u;
  end if;
  spent:=(array[0,1,4,10])[coalesce(v.house,0)+1];
  return jsonb_build_object('revision',coalesce(v.revision,0),'roof',coalesce(v.roof,0),
    'banner',coalesce(v.banner,0),'night',coalesce(v.night,false),'house',coalesce(v.house,0),
    'seals',greatest(0,earned-spent));
end $$;
revoke all on function public.tahti_village_v1(uuid,bigint,integer,integer,boolean,integer) from public,anon,authenticated;
grant execute on function public.tahti_village_v1(uuid,bigint,integer,integer,boolean,integer) to authenticated;