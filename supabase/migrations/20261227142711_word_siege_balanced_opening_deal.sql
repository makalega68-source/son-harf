-- Verified in isolated PostgreSQL run 52122494725. Existing games keep their stored bags and racks.
create or replace function private.word_siege_opening_rack_ok_v1(p_rack text,p_language text)
returns boolean language sql immutable set search_path='' as $fn$
  select char_length(p_rack)=7 and char_length(p_rack)-char_length(translate(p_rack,
      case when lower(coalesce(p_language,'tr'))='en' then 'AEIOU' else 'AEIİOÖUÜ' end,'')) between 2 and 5
  and exists(select 1 from unnest(case when lower(coalesce(p_language,'tr'))='en' then
    array['AN','AT','IN','ON','TO','IS','IT','AS','BE','BY','DO','GO','HE','IF','ME','MY','NO','OF','OR','SO','UP','US','WE']
    else array['AD','AK','AL','AN','AR','AS','AT','AV','AY','AZ','EL','EV','İL','İP','İŞ','İZ','OK','OT','SU','UN','ÜN'] end) as words(word)
    where strpos(p_rack,substr(word,1,1))>0 and strpos(p_rack,substr(word,2,1))>0);
$fn$;
revoke all on function private.word_siege_opening_rack_ok_v1(text,text) from public,anon,authenticated;
CREATE OR REPLACE FUNCTION private.word_siege_new_bag_v1(p_language text)
 RETURNS text
 LANGUAGE plpgsql
 SET search_path TO 'pg_catalog', 'public', 'private', 'pg_temp'
AS $function$
declare
  v_letters text;
  v_pool text; v_rack text; v_first text; v_second text; v_seed text; v_ch text;
  v_vowels text:=case when lower(coalesce(p_language,'tr'))='en' then 'AEIOU' else 'AEIİOÖUÜ' end;
  i integer;
begin
  if lower(coalesce(p_language, 'tr')) = 'en' then
    v_letters := repeat('E', 12) || repeat('A', 9) || repeat('I', 9) || repeat('O', 8) ||
      repeat('N', 6) || repeat('R', 6) || repeat('T', 6) || repeat('L', 4) || repeat('S', 4) ||
      repeat('U', 4) || repeat('D', 4) || repeat('G', 3) || repeat('B', 2) || repeat('C', 2) ||
      repeat('M', 2) || repeat('P', 2) || repeat('F', 2) || repeat('H', 2) || repeat('V', 2) ||
      repeat('W', 2) || repeat('Y', 2) || 'KJXQZ';
  else
    v_letters := repeat('A', 12) || repeat('B', 2) || repeat('C', 2) || repeat('Ç', 2) ||
      repeat('D', 2) || repeat('E', 8) || 'F' || 'G' || 'Ğ' || 'H' || repeat('I', 4) ||
      repeat('İ', 7) || 'J' || repeat('K', 7) || repeat('L', 7) || repeat('M', 4) ||
      repeat('N', 5) || repeat('O', 3) || 'Ö' || 'P' || repeat('R', 6) || repeat('S', 3) ||
      repeat('Ş', 2) || repeat('T', 5) || repeat('U', 3) || repeat('Ü', 2) || 'V' ||
      repeat('Y', 2) || repeat('Z', 2);
  end if;
  -- Equal opening constraints for both players, without changing the canonical multiset.
  for i in 1..64 loop
    v_pool:=private.word_siege_shuffle_text_v1(v_letters);
    if private.word_siege_opening_rack_ok_v1(substr(v_pool,1,7),p_language)
      and private.word_siege_opening_rack_ok_v1(substr(v_pool,8,7),p_language) then
      return v_pool;
    end if;
  end loop;
  -- Bounded safety fallback; only reached after exceptionally unlucky shuffles.
  v_pool:=private.word_siege_shuffle_text_v1(v_letters);
  for i in 1..2 loop
    v_seed:=case when lower(coalesce(p_language,'tr'))='en' then
      case i when 1 then 'AN' else 'AT' end else case i when 1 then 'AL' else 'EL' end end;
    v_rack:=v_seed;
    foreach v_ch in array regexp_split_to_array(v_seed,'') loop
      v_pool:=overlay(v_pool placing '' from strpos(v_pool,v_ch) for 1);
    end loop;
    while char_length(v_rack)-char_length(translate(v_rack,v_vowels,''))<2 loop
      v_ch:=substring(v_pool from '['||v_vowels||']');
      v_rack:=v_rack||v_ch; v_pool:=overlay(v_pool placing '' from strpos(v_pool,v_ch) for 1);
    end loop;
    while char_length(translate(v_rack,v_vowels,''))<2 loop
      v_ch:=substring(v_pool from '[^'||v_vowels||']');
      v_rack:=v_rack||v_ch; v_pool:=overlay(v_pool placing '' from strpos(v_pool,v_ch) for 1);
    end loop;
    while char_length(v_rack)<7 loop
      v_rack:=v_rack||substr(v_pool,1,1); v_pool:=substr(v_pool,2);
    end loop;
    if i=1 then v_first:=private.word_siege_shuffle_text_v1(v_rack);
    else v_second:=private.word_siege_shuffle_text_v1(v_rack);end if;
  end loop;
  if random()<0.5 then return v_first||v_second||v_pool; end if;
  return v_second||v_first||v_pool;
end
$function$;
