-- Disposable database only. Original proof/compatibility tests run before this file.
-- Verify witnesses and coverage using the canonical dictionary, not a stub returning true.
create index on qa_kt77_words(language,signature);
create or replace function private.word_siege_word_allowed_v1(text,text) returns boolean
language sql stable as $$select exists(select 1 from pg_temp.qa_kt77_words w where w.word=$1 and w.language=$2)$$;
create temporary table qa_kt77_ranked_coverage on commit drop as
with subsets as (
 select distinct b.lang,b.rack,s.signature from private.atelier_ranked_rich_bank_v2() b
 cross join generate_series(0,127) m(mask)
 cross join lateral (select string_agg(substr(b.rack,i,1),'' order by i) signature
  from generate_series(1,7) g(i) where (m.mask & (1 << (i-1)))<>0) s
 where bit_count(m.mask::bit(7))>=3
), word_groups as (
 select language,signature,length(word) n,count(*) words from qa_kt77_words group by 1,2,3
)
select s.lang,s.rack,sum(w.words) words,sum(w.words) filter(where w.n<=4) shorts,
 sum(w.words) filter(where w.n>=5) longs,count(distinct w.n) lengths
from subsets s left join word_groups w on w.language=s.lang and w.signature=s.signature group by s.lang,s.rack;

do $qa$
declare lang_name text; plan jsonb; old_plan jsonb; task jsonb; witness record; replay jsonb; cnt int; seed text; sign text;
 transcript text[]; expected int; proof_short text; proof_long text; last_plan jsonb; matched int;
 a uuid:='aaaaaaaa-0000-0000-0000-000000000091'; b uuid:='aaaaaaaa-0000-0000-0000-000000000092';
 c uuid:='aaaaaaaa-0000-0000-0000-000000000093'; e timestamptz:=private.atelier_event_start(now()); r jsonb;
begin
 if (select count(*) from qa_kt77_words where qa_kt77_words.language='tr')<>22215 or
    (select count(*) from qa_kt77_words where qa_kt77_words.language='en')<>28637 then raise exception 'invalid canonical fixture'; end if;
 if (select count(*) from qa_kt77_ranked_coverage)<>512 or exists(select 1 from qa_kt77_ranked_coverage where words<30 or shorts<10 or longs<8 or lengths<>5) then raise exception 'bank coverage'; end if;
 if exists(select 1 from private.atelier_ranked_rich_bank_v2() x cross join lateral unnest(array[x.shortword,x.long5,x.long6,x.long7]) w(word)
  where not private.word_siege_word_allowed_v1(w.word,x.lang)
  or exists(select 1 from (select substr(w.word,i,1) ch,count(*) n from generate_series(1,length(w.word)) g(i) group by 1) counts
             where counts.n>length(x.rack)-length(replace(x.rack,counts.ch,'')))) then raise exception 'invalid witness'; end if;
 if exists(select 1 from private.atelier_ranked_rich_bank_v2() group by lang having count(*)<>256 or count(distinct rack)<>256 or
      count(distinct shortword)<>256 or count(distinct long5)<>256 or count(distinct long6)<>256 or count(distinct long7)<>256) then raise exception 'witness uniqueness failed'; end if;
 if exists(select 1 from private.atelier_ranked_rich_bank_v2() where length(shortword) not in (3,4) or length(long5)<>5 or length(long6)<>6 or length(long7)<>7) then raise exception 'length difficulty'; end if;
 foreach lang_name in array array['tr','en'] loop
  foreach cnt in array array[2,5,8,12] loop
   last_plan:=null;
   for j in 1..64 loop
    seed:='ranked-test:'||j||':'||cnt;
    plan:=private.atelier_ranked_rack_plan_v1(lang_name,seed,cnt);
    if jsonb_array_length(plan)<>cnt or plan<>private.atelier_ranked_rack_plan_v1(lang_name,seed,cnt) or plan=last_plan then raise exception 'determinism/variation'; end if;
    if exists(select 1 from jsonb_array_elements(plan) x where (select count(*) from jsonb_object_keys(x))<>4 or not (x ?& array['rack','short','long','letter']) or length(x->>'rack')<>7) then raise exception 'client payload leak/shape'; end if;
    transcript:=array[]::text[]; expected:=0;
    for task in select value from jsonb_array_elements(plan) loop
     select string_agg(substr(task->>'rack',i,1),'' order by substr(task->>'rack',i,1) collate "C") into sign from generate_series(1,7) g(i);
     select * into strict witness from private.atelier_ranked_rich_bank_v2() where lang=lang_name and rack=sign;
     proof_short:=witness.shortword; proof_long:=case when cnt>=8 then witness.long7 when cnt>=5 then witness.long6 else witness.long5 end;
     if (task->>'short')::int<>length(proof_short) or (task->>'long')::int<>length(proof_long) or strpos(proof_long,task->>'letter')=0 then raise exception 'task witness mismatch'; end if;
     expected:=expected+(length(proof_short)+length(proof_long))*10+150;
     transcript:=transcript||array[proof_short,proof_long];
    end loop;
    if (select count(distinct word) from unnest(transcript) x(word))<>cnt*2 then raise exception 'duplicate words across racks'; end if;
    replay:=private.atelier_ranked_replay_v1(lang_name,plan,transcript);
    if replay<>jsonb_build_object('score',expected,'words',cnt*2,'tasks',cnt*3,'stage',cnt-1,'mask',7) then raise exception 'actual replay mismatch %',replay; end if;
    last_plan:=plan;
   end loop;
  end loop;
 end loop;
 -- Legacy cohorts must still be issued byte-for-byte, not silently regenerated.
 select p.plan into strict old_plan from pg_temp.qa_ranked_old_cohorts p where p.event_start=e and p.stage=1 and p.language='tr';
 if exists(select 1 from pg_temp.qa_ranked_old_cohorts old left join private.atelier_ranked_event_plans new using(event_start,stage,language) where new.plan is distinct from old.plan) then raise exception 'existing cohort changed'; end if;
 if exists(select 1 from pg_temp.qa_ranked_old_runs old left join public.atelier_tournament_runs new using(user_id,event_start,stage) where to_jsonb(new) is distinct from to_jsonb(old)) then raise exception 'existing run changed'; end if;
 insert into public.profiles values(a,'QA'),(b,'QA'),(c,'QA');
 perform set_config('test.stage','1',true); perform set_config('test.user',a::text,true);
 r:=public.start_atelier_tournament_v2('tr'); if r->'ranked_plan'<>old_plan then raise exception 'existing cohort regenerated'; end if;
 -- A new stage-two EN cohort: both users receive the exact same snapshot via actual RPC.
 insert into public.atelier_tournament_runs(user_id,event_start,stage,language,finished_at,ranked_plan)
 values(b,e,1,'en',now(),'[]'),(c,e,1,'en',now(),'[]');
 perform set_config('test.stage','2',true); perform set_config('test.user',b::text,true);
 r:=public.start_atelier_tournament_v2('en'); plan:=r->'ranked_plan';
 if plan<>private.atelier_ranked_rack_plan_v1('en',to_char(e at time zone 'UTC','YYYYMMDDHH24MISS')||':2:en',5) then raise exception 'new cohort mismatch'; end if;
 perform set_config('test.user',c::text,true); r:=public.start_atelier_tournament_v2('en'); if r->'ranked_plan'<>plan then raise exception 'new cohort divergence'; end if;
 if has_function_privilege('anon','private.atelier_ranked_rich_bank_v2()','execute') or has_function_privilege('authenticated','private.atelier_ranked_rich_bank_v2()','execute') or has_function_privilege('authenticated','private.atelier_ranked_rack_plan_v1(text,text,integer)','execute') then raise exception 'private witness leak'; end if;
 raise notice 'PASS: 512 canonical rich racks, 512 complete multi-stage replay plans, unique witnesses, 2/5/8/12 stages, deterministic and independent seeds, immutable old cohorts/runs, new shared RPC cohort, hidden answers';
end $qa$;
