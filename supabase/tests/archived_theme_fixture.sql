-- Local disposable database; no production credentials or records.
create role anon;
create role authenticated;
create role service_role;
create schema auth;
create function auth.uid() returns uuid language sql stable as
$$ select nullif(current_setting('test.user_id', true), '')::uuid $$;
create table public.shop_items(id text primary key, kind text not null, active boolean not null);
create table public.user_inventory(user_id uuid, item_id text, primary key(user_id,item_id));
create table public.user_equipped_cosmetics(
  user_id uuid primary key, game_theme_id text, name_style_id text, keyboard_theme_id text,
  victory_effect_id text, emoji_pack_id text, mascot_hat_id text, profile_frame_id text, updated_at timestamptz
);
create function public.is_runtime_supported_shop_item_v1(id text, kind text) returns boolean
language sql immutable as $$ select (kind='game_theme' and id in ('theme_black','theme_dark_arena','theme_walnut_ivory'))
or (kind='keyboard_theme' and id='keyboard_crystal') $$;
alter table public.shop_items add constraint active_runtime check(not active or public.is_runtime_supported_shop_item_v1(id,kind));
