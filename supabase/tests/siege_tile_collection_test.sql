-- Test purchase, ownership, reset, retired cosmetics and price, isolated transaction.
do $$
declare a uuid := 'aaaaaaaa-0000-0000-0000-000000000001'; b uuid := 'aaaaaaaa-0000-0000-0000-000000000002';
begin
  perform set_config('test.user_id',a::text,true);
  if (select count(*) from shop_items where kind='tile_skin' and active)!=3 then raise exception 'catalog missing'; end if;
  begin perform equip_shop_item('tile_walnut'); raise exception 'unexpected success'; exception when others then if sqlerrm!='not_owned' then raise; end if; end;
  perform purchase_shop_item('tile_walnut');
  if (select diamonds from profiles where id=a)!=3600 then raise exception 'wrong price'; end if;
  begin perform purchase_shop_item('tile_walnut'); raise exception 'unexpected duplicate success'; exception when others then if sqlerrm!='already_owned' then raise; end if; end;
  if (select count(*) from diamond_ledger where user_id=a)!=1 then raise exception 'duplicate charge'; end if;
  perform equip_shop_item('tile_walnut');
  if not exists(select 1 from user_equipped_cosmetics where user_id=a and game_theme_id='theme_aurora' and tile_skin_id='tile_walnut') then raise exception 'slot collision'; end if;
  perform equip_default_cosmetic('tile_skin');
  if not exists(select 1 from user_equipped_cosmetics where user_id=a and game_theme_id='theme_aurora' and tile_skin_id is null) then raise exception 'reset changed theme'; end if;
  if (select count(*) from user_inventory where user_id=a)!=3 then raise exception 'ownership lost'; end if;
  perform equip_shop_item('theme_aurora');
  perform set_config('test.user_id',b::text,true);
  begin perform equip_shop_item('tile_walnut'); raise exception 'unexpected success'; exception when others then if sqlerrm!='not_owned' then raise; end if; end;
  begin perform purchase_shop_item('tile_lapis'); raise exception 'unexpected success'; exception when others then if sqlerrm!='insufficient_diamonds' then raise; end if; end;
  if (select diamonds from profiles where id=b)!=500 then raise exception 'wrong balance'; end if;
  if public.is_runtime_supported_shop_item_v1('tile_fake','tile_skin') then raise exception 'fake accepted'; end if;
  if has_function_privilege('anon','public.equip_shop_item(text)','execute') then raise exception 'anon equip allowed'; end if;
  raise notice 'PASS: 3 tile skins, exact debit, ownership checks, independent reset, prior ownership and theme, insufficient funds, no anonymous equip';
end $$;
