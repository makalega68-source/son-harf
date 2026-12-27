begin;
create schema private;
create role anon;
create role authenticated;
create or replace function private.word_siege_shuffle_text_v1(p_text text) returns text
language sql set search_path='' as $$
 select coalesce(string_agg(ch,'' order by random()),'')
 from regexp_split_to_table(coalesce(p_text,''),'') ch where ch<>''
$$;
CREATE OR REPLACE FUNCTION private.word_siege_new_bag_v1(p_language text)
 RETURNS text
 LANGUAGE plpgsql
 SET search_path TO 'pg_catalog', 'public', 'private', 'pg_temp'
AS $function$
declare
  v_letters text;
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
  return private.word_siege_shuffle_text_v1(v_letters);
end
$function$;

create temp table original_bag(language text primary key, normalized text);
insert into original_bag select language,
 (select string_agg(ch,'' order by ch collate "C") from regexp_split_to_table(private.word_siege_new_bag_v1(language),'') ch)
 from (values('tr'),('en')) languages(language);
