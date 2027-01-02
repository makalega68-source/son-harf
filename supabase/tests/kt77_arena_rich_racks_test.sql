-- Run only on the disposable CI database, within the baseline fixture transaction.
savepoint kt77_rich_racks_qa;

-- Independent SQL coverage: subset multisets from each rack, joined to the bundled
-- dictionary loaded by CI. The production bank itself contains no witness words.
create temporary table qa_rack_coverage on commit drop as
with bank as (
  select language,rack from unnest(array['tr','en']) x(language)
  cross join lateral unnest(tahti_competition.rich_rack_bank_v2(language)) y(rack)
), subset as (
  select distinct b.language,b.rack,s.signature
  from bank b cross join generate_series(0,127) m(mask)
  cross join lateral (
    select string_agg(substr(b.rack,i,1),'' order by i) as signature
    from generate_series(1,7) g(i) where (m.mask & (1 << (i-1)))<>0
  ) s where bit_count(m.mask::bit(7))>=3
), word_groups as (
  select language,signature,length(word) as size,count(*) as n
  from qa_kt77_words group by 1,2,3
)
select s.language,s.rack,coalesce(sum(w.n),0)::int as words,
 coalesce(sum(w.n) filter(where w.size<=4),0)::int as short_words,
 coalesce(sum(w.n) filter(where w.size>=5),0)::int as long_words,
 count(distinct w.size)::int as lengths
from subset s left join word_groups w on w.language=s.language and w.signature=s.signature
group by s.language,s.rack;

do $qa$
declare lang text; bank text[]; candidate text; previous text; sig text;
 a uuid; b uuid; rid uuid; old_id uuid; early_racks text[]; live_rack text;
 state_a jsonb; state_b jsonb; response jsonb; accepted_word text; old_snapshot jsonb;
begin
 foreach lang in array array['tr','en'] loop
  bank:=tahti_competition.rich_rack_bank_v2(lang);
  if cardinality(bank)<>256 or (select count(distinct r) from unnest(bank) x(r))<>256 then
   raise exception 'bank size/uniqueness failed: %',lang;
  end if;
  if exists(select 1 from qa_rack_coverage where language=lang and
       (words<30 or short_words<10 or long_words<8 or lengths<>5)) then
   raise exception 'canonical coverage failed: %',lang;
  end if;
  if exists(select 1 from unnest(bank) y(r) where char_length(r)<>7
       or r<>tahti_competition.rack_signature_v2(r)
       or r !~ case when lang='tr' then '^[a-zçğıöşü]+$' else '^[a-z]+$' end) then
   raise exception 'bank shape failed: %',lang;
  end if;
  -- Every transition uses a new multiset, even if the last rack's order differs.
  previous:=bank[1];
  for i in 1..128 loop
   candidate:=tahti_competition.rich_letters_v2(lang,null,previous);
   sig:=tahti_competition.rack_signature_v2(candidate);
   if sig=tahti_competition.rack_signature_v2(previous) or not sig=any(bank) then
    raise exception 'repeat or out-of-bank: %',lang;
   end if;
   previous:=candidate;
  end loop;
 end loop;
 if has_schema_privilege('authenticated','tahti_competition','usage')
 or has_function_privilege('authenticated','tahti_competition.rich_rack_bank_v2(text)','execute')
 or has_function_privilege('anon','tahti_competition.rich_letters_v2(text,uuid,text)','execute')
 or has_function_privilege('authenticated','tahti_competition.start_round(uuid,text)','execute') then
  raise exception 'private rack functions exposed';
 end if;

 select id into a from public.profiles order by id limit 1;
 select id into b from public.profiles where id<>a order by id limit 1;
 bank:=tahti_competition.rich_rack_bank_v2('tr');
 early_racks:=bank[1:8];
 -- Eight recent completed rooms for the same players, without using real user data.
 for i in 1..8 loop
  insert into tahti_competition.rooms(format,language,status,letters,finished_at)
   values('mind','tr','finished',early_racks[i],now()-make_interval(mins=>i)) returning id into old_id;
  insert into tahti_competition.players(room_id,user_id,side,joined_at)
   values(old_id,a,0,now()-make_interval(mins=>i)),(old_id,b,1,now()-make_interval(mins=>i));
 end loop;
 select jsonb_agg(to_jsonb(r) order by r.id) into old_snapshot
 from tahti_competition.rooms r where r.status='finished' and r.letters=any(early_racks);

 perform set_config('request.jwt.claim.sub',a::text,true);
 state_a:=public.tahti_arena_open_v1('mind','tr',false,4);
 rid:=(state_a->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);
 state_b:=public.tahti_arena_join_v1(state_a->>'code');
 live_rack:=state_b->>'letters';
 sig:=tahti_competition.rack_signature_v2(live_rack);
 if sig=any(early_racks) or not sig=any(bank) then raise exception 'recent player racks not excluded';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 state_a:=public.tahti_arena_state_v1(rid);
 if state_a->>'letters' is distinct from live_rack then raise exception 'shared rack mismatch';end if;
 -- Test a real valid word selected from the dictionary and submitted through public API.
 select w.word into accepted_word from qa_kt77_words w
 where w.language='tr' and length(w.word)=5 and public.arena_word_fits_letters_v1(w.word,live_rack)
 order by w.word limit 1;
 if accepted_word is null then raise exception 'no playable word';end if;
 insert into public.dictionary_words(language,normalized_word)
 select 'tr',accepted_word where not exists(select 1 from public.dictionary_words where language='tr' and normalized_word=accepted_word);
 update tahti_competition.rooms set starts_at=clock_timestamp()-interval '1 second' where id=rid;
 response:=public.tahti_arena_submit_v1(rid,accepted_word,gen_random_uuid(),(state_a->>'phase_no')::int);
 if not coalesce((response->>'accepted')::boolean,false) or (response->>'score0')::int<>50 then raise exception 'valid live rack move failed: %',response;end if;
 -- Non-rack phases keep the last actual rack; a following rack phase must change it.
 perform tahti_competition.start_round(rid,'final');
 if (select letters from tahti_competition.rooms where id=rid)<>live_rack then raise exception 'non-rack phase lost latest rack';end if;
 perform tahti_competition.start_round(rid,'castles');
 candidate:=(select letters from tahti_competition.rooms where id=rid);
 if tahti_competition.rack_signature_v2(candidate)=sig or tahti_competition.rack_signature_v2(candidate)=any(early_racks) then raise exception 'round changed to recent rack';end if;
 if old_snapshot is distinct from (select jsonb_agg(to_jsonb(r) order by r.id) from tahti_competition.rooms r where r.status='finished' and r.letters=any(early_racks)) then raise exception 'old rooms modified';end if;
 raise notice 'PASS: 512 canonical rich racks, 256 bounded random draws, recent 8 rooms, shared real RPC rack, legal move, next phase, historic room preservation, private ACL';
end $qa$;

select language,count(*) racks,min(words) min_words,round(avg(words),1) mean_words,max(words) max_words
from qa_rack_coverage group by language order by language;
rollback to savepoint kt77_rich_racks_qa;
release savepoint kt77_rich_racks_qa;
