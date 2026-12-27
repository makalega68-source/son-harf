do $test$
declare lang text; b text; i integer; expected text; actual text;
begin
 foreach lang in array array['tr','en'] loop
   select normalized into strict expected from original_bag where language=lang;
   for i in 1..1000 loop
     b:=private.word_siege_new_bag_v1(lang);
     select string_agg(ch,'' order by ch collate "C") into actual from regexp_split_to_table(b,'') ch;
     if actual is distinct from expected then raise exception 'bag multiset changed: %',lang;end if;
     if not private.word_siege_opening_rack_ok_v1(substr(b,1,7),lang)
       or not private.word_siege_opening_rack_ok_v1(substr(b,8,7),lang) then
       raise exception 'invalid opening racks: %',lang;end if;
   end loop;
 end loop;
 if has_function_privilege('anon','private.word_siege_opening_rack_ok_v1(text,text)','execute')
    or has_function_privilege('authenticated','private.word_siege_opening_rack_ok_v1(text,text)','execute') then
    raise exception 'private helper is exposed';end if;
 raise notice 'PASS: 2000 real opening deals preserve exact original letter multisets, both balanced playable racks and private permissions';
end $test$;
-- Force all 64 random trials to be unplayable to exercise the bounded fallback.
create or replace function private.word_siege_shuffle_text_v1(p_text text) returns text
language sql set search_path='' as $$ select p_text $$;
do $fallback$
declare lang text; b text; expected text; actual text;
begin
 foreach lang in array array['tr','en'] loop
   select normalized into strict expected from original_bag where language=lang;
   b:=private.word_siege_new_bag_v1(lang);
   select string_agg(ch,'' order by ch collate "C") into actual from regexp_split_to_table(b,'') ch;
   if actual is distinct from expected or not private.word_siege_opening_rack_ok_v1(substr(b,1,7),lang)
      or not private.word_siege_opening_rack_ok_v1(substr(b,8,7),lang) then raise exception 'fallback failed: %',lang;end if;
 end loop;
 raise notice 'PASS: bounded fallback preserves both opening racks and exact multiset';
end $fallback$;
rollback;
