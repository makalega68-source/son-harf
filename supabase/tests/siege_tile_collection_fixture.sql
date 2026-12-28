-- Isolated shop schema, matching fields used by the production functions. No real users or credentials.
create role anon; create role authenticated; create role service_role;
create schema auth;
create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('test.user_id',true),'')::uuid$$;
create table public.shop_items(id text primary key,kind text not null,active boolean not null default true,name_tr text,name_en text,description_tr text,description_en text,diamond_price int not null default 0,vip_only boolean default false,sort_order int,rarity text,metadata jsonb,available_from timestamptz default now(),available_until timestamptz);
create table public.user_inventory(user_id uuid,item_id text references public.shop_items,primary key(user_id,item_id));
create table public.user_equipped_cosmetics(user_id uuid primary key,game_theme_id text,name_style_id text,keyboard_theme_id text,victory_effect_id text,emoji_pack_id text,mascot_hat_id text,profile_frame_id text,updated_at timestamptz);
create table public.profiles(id uuid primary key,diamonds integer,is_vip boolean,updated_at timestamptz);
create table public.admin_users(user_id uuid,free_test_purchases boolean);
create table public.owner_game_accounts(user_id uuid,active boolean,unlimited_diamonds boolean);
create table public.diamond_ledger(user_id uuid,delta int,reason text,item_id text);
create table public.admin_audit_log(admin_id uuid,action text,target_type text,target_id text,after_data jsonb);
create function public.is_admin() returns boolean language sql as $$select false$$;
create function public.shop_item_requirement_gap_v1(uuid,jsonb) returns text language sql as $$select null::text$$;
CREATE OR REPLACE FUNCTION public.is_runtime_supported_shop_item_v1(p_item_id text, p_kind text)
 RETURNS boolean
 LANGUAGE sql
 IMMUTABLE
 SET search_path TO ''
AS $function$
  select case p_kind
    when 'game_theme' then p_item_id in ('theme_black','theme_dark_arena','theme_walnut_ivory')
    when 'profile_frame' then p_item_id in (
      'frame_round_starter_blue','frame_round_starter_neutral','frame_round_pearl','frame_round_ocean',
      'frame_round_rose','frame_round_lilac','frame_round_botanic','frame_round_golden_avatar',
      'profile_frame_gold_crest','profile_frame_emerald','profile_frame_amethyst',
      'profile_frame_pink_blossom','profile_frame_blue_royal'
    )
    when 'name_style' then p_item_id in ('name_cyan','name_sapphire','name_amethyst','name_aurelia','name_emerald','name_ruby','name_sunset')
    when 'keyboard_theme' then p_item_id in (
      'keyboard_crystal','keyboard_obsidian','keyboard_midnight','keyboard_black_gold',
      'keyboard_premium_white','keyboard_sakura','keyboard_ocean','keyboard_forest','keyboard_royal_purple'
    )
    when 'victory_effect' then p_item_id = 'victory_crown'
    when 'emoji_pack' then p_item_id = 'emoji_vip'
    when 'mascot_hat' then p_item_id in ('hat_wizard','hat_beret','hat_flower','hat_top')
    when 'board_skin' then p_item_id in ('board_river_valley','board_frost_citadel','board_obsidian')
    else false
  end
$function$
;
alter table public.shop_items add constraint shop_items_active_runtime_supported_v1 check(not active or public.is_runtime_supported_shop_item_v1(id,kind));
CREATE OR REPLACE FUNCTION public.purchase_shop_item(p_item_id text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  v_uid uuid := auth.uid(); v_item public.shop_items%rowtype; v_balance integer; v_vip boolean;
  v_admin_free boolean := false; v_owner_unlimited boolean := false; v_gap text;
begin
  if v_uid is null then raise exception 'unauthorized'; end if;
  select * into v_item from public.shop_items where id=p_item_id and active=true and available_from<=now() and (available_until is null or available_until>now());
  if not found then raise exception 'item_not_found'; end if;
  if not public.is_runtime_supported_shop_item_v1(v_item.id,v_item.kind) then raise exception 'item_runtime_unavailable'; end if;
  if exists(select 1 from public.user_inventory where user_id=v_uid and item_id=p_item_id) then raise exception 'already_owned'; end if;
  select diamonds,is_vip into v_balance,v_vip from public.profiles where id=v_uid for update;
  select coalesce(a.free_test_purchases,false) into v_admin_free from public.admin_users a where a.user_id=v_uid;
  v_admin_free := coalesce(v_admin_free,false) and public.is_admin();
  select exists(select 1 from public.owner_game_accounts o where o.user_id=v_uid and o.active and o.unlimited_diamonds) into v_owner_unlimited;
  if coalesce(v_item.metadata->>'play_product_id','')<>'' and not v_admin_free and not v_owner_unlimited then raise exception 'play_only'; end if;
  if v_item.vip_only and not coalesce(v_vip,false) then raise exception 'vip_required'; end if;
  if not v_admin_free and not v_owner_unlimited then
    v_gap := public.shop_item_requirement_gap_v1(v_uid, v_item.metadata->'requirements');
    if v_gap is not null then raise exception 'requirement_not_met:%', v_gap; end if;
  end if;
  if not v_admin_free and not v_owner_unlimited then
    if coalesce(v_balance,0) < v_item.diamond_price then raise exception 'insufficient_diamonds'; end if;
    update public.profiles set diamonds=diamonds-v_item.diamond_price,updated_at=now() where id=v_uid;
    insert into public.diamond_ledger(user_id,delta,reason,item_id) values(v_uid,-v_item.diamond_price,'shop_purchase',p_item_id);
  end if;
  insert into public.user_inventory(user_id,item_id) values(v_uid,p_item_id);
  if v_admin_free then
    insert into public.admin_audit_log(admin_id,action,target_type,target_id,after_data) values(v_uid,'test_free_purchase','shop_item',p_item_id,jsonb_build_object('normal_diamond_price',v_item.diamond_price));
  elsif v_owner_unlimited then
    insert into public.admin_audit_log(admin_id,action,target_type,target_id,after_data) values(v_uid,'owner_unlimited_purchase','shop_item',p_item_id,jsonb_build_object('normal_diamond_price',v_item.diamond_price));
  end if;
  return jsonb_build_object('success',true,'item_id',p_item_id,
    'diamonds',case when v_admin_free or v_owner_unlimited then v_balance else v_balance-v_item.diamond_price end,
    'admin_test_free',v_admin_free,'owner_unlimited',v_owner_unlimited);
end $function$
;
revoke all on function public.purchase_shop_item(text) from public,anon;
grant execute on function public.purchase_shop_item(text) to authenticated;
CREATE OR REPLACE FUNCTION public.equip_shop_item(p_item_id text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_uid uuid := auth.uid();
  v_item public.shop_items%rowtype;
  v_owned boolean := false;
begin
  if v_uid is null then raise exception 'unauthorized'; end if;

  select * into v_item from public.shop_items where id=p_item_id;
  if not found then raise exception 'item_not_found'; end if;

  if not public.is_runtime_supported_shop_item_v1(v_item.id,v_item.kind) then
    raise exception 'item_runtime_unavailable';
  end if;

  select exists(
    select 1 from public.user_inventory where user_id=v_uid and item_id=p_item_id
  ) into v_owned;
  if not v_owned then raise exception 'not_owned'; end if;

  insert into public.user_equipped_cosmetics(user_id) values(v_uid) on conflict(user_id) do nothing;
  update public.user_equipped_cosmetics
  set name_style_id=case when v_item.kind='name_style' then p_item_id else name_style_id end,
      game_theme_id=case when v_item.kind='game_theme' then p_item_id else game_theme_id end,
      keyboard_theme_id=case when v_item.kind='keyboard_theme' then p_item_id else keyboard_theme_id end,
      victory_effect_id=case when v_item.kind='victory_effect' then p_item_id else victory_effect_id end,
      emoji_pack_id=case when v_item.kind='emoji_pack' then p_item_id else emoji_pack_id end,
      mascot_hat_id=case when v_item.kind='mascot_hat' then p_item_id else mascot_hat_id end,
      profile_frame_id=case when v_item.kind='profile_frame' then p_item_id else profile_frame_id end,
      updated_at=now()
  where user_id=v_uid;

  return jsonb_build_object('success',true,'item_id',p_item_id,'kind',v_item.kind);
end
$function$
;
CREATE OR REPLACE FUNCTION public.equip_default_cosmetic(p_kind text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_uid uuid := auth.uid();
begin
  if v_uid is null then
    raise exception 'unauthorized';
  end if;
  if p_kind not in ('game_theme','keyboard_theme','name_style','victory_effect','emoji_pack','mascot_hat','profile_frame') then
    raise exception 'unsupported cosmetic kind: %', p_kind;
  end if;

  insert into public.user_equipped_cosmetics(user_id)
  values (v_uid)
  on conflict (user_id) do nothing;

  update public.user_equipped_cosmetics
  set game_theme_id     = case when p_kind = 'game_theme'     then null else game_theme_id end,
      keyboard_theme_id = case when p_kind = 'keyboard_theme' then null else keyboard_theme_id end,
      name_style_id     = case when p_kind = 'name_style'     then null else name_style_id end,
      victory_effect_id = case when p_kind = 'victory_effect' then null else victory_effect_id end,
      emoji_pack_id     = case when p_kind = 'emoji_pack'     then null else emoji_pack_id end,
      mascot_hat_id     = case when p_kind = 'mascot_hat'     then null else mascot_hat_id end,
      profile_frame_id  = case when p_kind = 'profile_frame'  then null else profile_frame_id end,
      updated_at = now()
  where user_id = v_uid;

  return jsonb_build_object('success', true, 'kind', p_kind);
end;
$function$
;
insert into shop_items(id,kind,active) values ('theme_black','game_theme',true),('theme_aurora','game_theme',false),('board_frost_citadel','board_skin',true);
insert into profiles(id,diamonds,is_vip) values ('aaaaaaaa-0000-0000-0000-000000000001',5000,false),('aaaaaaaa-0000-0000-0000-000000000002',500,false);
insert into user_inventory values ('aaaaaaaa-0000-0000-0000-000000000001','theme_aurora'),('aaaaaaaa-0000-0000-0000-000000000001','board_frost_citadel');
insert into user_equipped_cosmetics(user_id,game_theme_id) values ('aaaaaaaa-0000-0000-0000-000000000001','theme_aurora');
