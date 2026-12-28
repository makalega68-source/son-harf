-- Independent cosmetic-only collection. The existing board, theme, account balance and inventory remain untouched.
begin;
alter table public.user_equipped_cosmetics add column if not exists tile_skin_id text references public.shop_items(id) on delete restrict;
alter table public.shop_items drop constraint if exists shop_items_kind_check;
alter table public.shop_items add constraint shop_items_kind_check check (kind = any (array[
  'profile_frame','name_style','game_theme','keyboard_theme','victory_effect','emoji_pack','mascot',
  'avatar_background','nameplate','badge','title','vs_intro','word_effect','emote','mascot_hat','board_skin','tile_skin'
]));

create or replace function public.is_runtime_supported_shop_item_v1(p_item_id text, p_kind text)
returns boolean language sql immutable set search_path to '' as $$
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
    when 'tile_skin' then p_item_id in ('tile_walnut','tile_porcelain','tile_lapis')
    else false
  end
$$;

alter table public.shop_items drop constraint if exists shop_items_runtime_sale_guard_v4;
alter table public.shop_items drop constraint if exists shop_items_runtime_sale_guard_v5;
alter table public.shop_items add constraint shop_items_runtime_sale_guard_v5 check (
  (active = false)
  or ((kind = 'game_theme') and (id = any (array['theme_black','theme_walnut_ivory'])))
  or ((kind = 'keyboard_theme') and (id = any (array['keyboard_crystal','keyboard_obsidian','keyboard_midnight','keyboard_black_gold','keyboard_premium_white','keyboard_sakura','keyboard_ocean','keyboard_forest','keyboard_royal_purple'])))
  or ((kind = 'name_style') and (id = any (array['name_cyan','name_sapphire','name_amethyst','name_aurelia','name_emerald','name_ruby','name_sunset'])))
  or ((kind = 'victory_effect') and (id = 'victory_crown'))
  or ((kind = 'mascot_hat') and (id = any (array['hat_wizard','hat_beret','hat_flower','hat_top'])))
  or ((kind = 'profile_frame') and (diamond_price > 0) and (id = any (array['frame_round_starter_blue','frame_round_starter_neutral','frame_round_pearl','frame_round_ocean','frame_round_rose','frame_round_lilac','frame_round_botanic'])))
  or ((kind = 'board_skin') and (id = any (array['board_river_valley','board_frost_citadel','board_obsidian'])))
  or ((kind = 'tile_skin') and diamond_price > 0 and (id = any (array['tile_walnut','tile_porcelain','tile_lapis'])))
);


create or replace function public.equip_shop_item(p_item_id text)
returns jsonb
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_uid uuid := auth.uid();
  v_item public.shop_items%rowtype;
  v_owned boolean := false;
begin
  if v_uid is null then raise exception 'unauthorized'; end if;

  select * into v_item from public.shop_items where id=p_item_id;
  if not found then raise exception 'item_not_found'; end if;

  if not public.is_runtime_supported_shop_item_v1(v_item.id,v_item.kind)
     and not (v_item.kind='game_theme' and not v_item.active and v_item.id in
        ('theme_aurora','theme_neon','theme_monster_blue','theme_midnight')) then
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
      tile_skin_id=case when v_item.kind='tile_skin' then p_item_id else tile_skin_id end,
      updated_at=now()
  where user_id=v_uid;

  return jsonb_build_object('success',true,'item_id',p_item_id,'kind',v_item.kind);
end
$function$;

revoke all on function public.equip_shop_item(text) from public,anon;
grant execute on function public.equip_shop_item(text) to authenticated,service_role;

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
  if p_kind not in ('game_theme','keyboard_theme','name_style','victory_effect','emoji_pack','mascot_hat','profile_frame','tile_skin') then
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
      tile_skin_id      = case when p_kind = 'tile_skin'      then null else tile_skin_id end,
      updated_at = now()
  where user_id = v_uid;

  return jsonb_build_object('success', true, 'kind', p_kind);
end;
$function$
;
revoke all on function public.equip_default_cosmetic(text) from public,anon;
grant execute on function public.equip_default_cosmetic(text) to authenticated,service_role;
insert into public.shop_items(id,kind,name_tr,name_en,description_tr,description_en,diamond_price,vip_only,active,sort_order,rarity,metadata) values
('tile_walnut','tile_skin','Usta Ceviz','Crafted Walnut','Derin ahşap damarları ve yumuşak cila.','Deep wood grain and soft polish.',1400,false,true,430,'RARE','{"economy_tier":"rare"}'::jsonb),
('tile_porcelain','tile_skin','Saray Porseleni','Palace Porcelain','Işığı yansıtan zarif seramik sır.','Elegant reflective ceramic glaze.',1600,false,true,440,'RARE','{"economy_tier":"rare"}'::jsonb),
('tile_lapis','tile_skin','Lacivert Mücevher','Lapis Jewel','İnce altın damarlar ve yontulmuş yüzey.','Fine gold veins and a sculpted finish.',1800,false,true,450,'EPIC','{"economy_tier":"epic"}'::jsonb)
on conflict (id) do nothing;
commit;
