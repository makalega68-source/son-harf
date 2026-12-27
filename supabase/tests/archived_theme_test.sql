begin;
insert into public.shop_items values
('theme_aurora','game_theme',false),('theme_neon','game_theme',false),
('theme_monster_blue','game_theme',false),('theme_midnight','game_theme',false),
('theme_black','game_theme',true),('keyboard_crystal','keyboard_theme',true),
('unsupported','game_theme',false),('wrong-kind','name_style',false);
insert into public.user_inventory
select '11111111-1111-1111-1111-111111111111',id from public.shop_items;
insert into public.user_equipped_cosmetics(user_id,game_theme_id,keyboard_theme_id,profile_frame_id)
values('11111111-1111-1111-1111-111111111111','theme_black','keyboard_crystal','kept-frame');
do $$
declare v_id text;
begin
  perform set_config('test.user_id','11111111-1111-1111-1111-111111111111',true);
  foreach v_id in array array['theme_aurora','theme_neon','theme_monster_blue','theme_midnight'] loop
    perform public.equip_shop_item(v_id);
    if not exists(select 1 from public.user_equipped_cosmetics
      where user_id=auth.uid() and game_theme_id=v_id and keyboard_theme_id='keyboard_crystal' and profile_frame_id='kept-frame')
      then raise exception 'archive_equip_failed: %',v_id; end if;
    if public.is_runtime_supported_shop_item_v1(v_id,'game_theme') then raise exception 'archive_sale_enabled'; end if;
  end loop;
  if (select count(*) from public.user_inventory)<>8 then raise exception 'inventory_changed'; end if;
  begin
    update public.shop_items set active=true where id='theme_neon';
    raise exception 'archive_sale_constraint_missing';
  exception when check_violation then null; end;
  begin
    perform public.equip_shop_item('unsupported');
    raise exception 'unsupported_accepted';
  exception when raise_exception then
    if sqlerrm<>'item_runtime_unavailable' then raise; end if;
  end;
  perform set_config('test.user_id','22222222-2222-2222-2222-222222222222',true);
  begin
    perform public.equip_shop_item('theme_neon');
    raise exception 'nonowner_accepted';
  exception when raise_exception then
    if sqlerrm<>'not_owned' then raise; end if;
  end;
  if exists(select 1 from public.user_equipped_cosmetics where user_id=auth.uid()) then raise exception 'nonowner_row_written'; end if;
  perform set_config('test.user_id','',true);
  begin
    perform public.equip_shop_item('theme_neon');
    raise exception 'anonymous_accepted';
  exception when raise_exception then
    if sqlerrm<>'unauthorized' then raise; end if;
  end;
  if has_function_privilege('anon','public.equip_shop_item(text)','EXECUTE') then raise exception 'anonymous_execute'; end if;
  if not has_function_privilege('authenticated','public.equip_shop_item(text)','EXECUTE') then raise exception 'owner_rpc_hidden'; end if;
end $$;
rollback;
