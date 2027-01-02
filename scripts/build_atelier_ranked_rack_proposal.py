"""Build the isolated Ranked Atelier rack proposal; never touches a live database.

Each rack has >=30 canonical options and one independent, unique witness word
for each of 3/4, 5, 6 and 7-letter tasks. No witness is returned to clients.
"""
from collections import Counter, defaultdict
from itertools import combinations
from pathlib import Path
from build_arena_rack_proposal import RULES, ROOT
import hashlib
import json

OUT = ROOT / 'supabase/proposals/kt77_atelier_ranked_rack_v2.sql'
REPORT = ROOT / 'supabase/reports/kt77_ranked_rack_audit.json'

def ranked_bank(lang):
    alphabet, vowels = RULES[lang]
    words = {w for w in (ROOT/f'app/src/main/assets/dictionary/{lang}.txt').read_text().splitlines()
             if 3 <= len(w) <= 7 and set(w) <= set(alphabet)}
    by_sig = defaultdict(list)
    for word in sorted(words):
        by_sig[''.join(sorted(word))].append(word)
    candidates = [r for r in by_sig if len(r)==7 and len(set(r))>=5
                  and max(Counter(r).values())<=2 and 2<=sum(c in vowels for c in r)<=4]
    candidates.sort(key=lambda r:hashlib.sha256(f'kt77-ranked-v2|{lang}|{r}'.encode()).digest())
    options = {}; rows=[]; used=[set() for _ in range(4)]
    for rack in candidates:
        possible = {word for n in range(3,8)
                    for part in {''.join(c) for c in combinations(rack,n)}
                    for word in by_sig.get(part,())}
        counts=Counter(map(len,possible))
        if len(possible)<30 or counts[3]+counts[4]<10 or sum(counts[n] for n in (5,6,7))<8 or any(counts[n]<1 for n in range(3,8)):
            continue
        pools=[{w for w in possible if len(w) in (3,4) and counts[len(w)]>=4},
               *[{w for w in possible if len(w)==n} for n in (5,6,7)]]
        picks=[]
        for index, pool in enumerate(pools):
            available=pool-used[index]
            if not available: break
            # Prefer easy 3-letter tasks; the later long objectives are exactly 5, 6, 7.
            picks.append(min(available,key=lambda w:(len(w),hashlib.sha256(f'{lang}|{rack}|{w}'.encode()).digest())))
        if len(picks)!=4: continue
        for index,word in enumerate(picks): used[index].add(word)
        options[rack]=possible
        rows.append((lang,rack,*picks))
        if len(rows)==256: break
    assert len(rows)==256 and len(options)==256 and all(len(u)==256 for u in used)
    racks=list(options)
    assert all(all(w in options[rack] for w in row[2:]) for row in rows for rack in [row[1]])
    audit = {'language':lang,'racks':len(racks),'minimum_options':min(map(len,options.values())),
             'unique_witness_counts':[len(u) for u in used],
             'short_3':sum(len(row[2])==3 for row in rows),
             'short_4':sum(len(row[2])==4 for row in rows),
             'rows_sha256':hashlib.sha256('\n'.join('|'.join(r) for r in rows).encode()).hexdigest()}
    return rows,audit

def main():
    rows=[]; report=[]
    for lang in ('tr','en'):
        r,a=ranked_bank(lang); rows.extend(r); report.append(a)
    values=',\n'.join('    ('+','.join("'"+s+"'" for s in row)+')' for row in rows)
    sql=f"""-- PROPOSAL: private proof plan only; no table changes, no public RPC or replay changes.
-- Existing cohort snapshots and started runs are immutable. New cohorts use this bank.
-- The hidden fixed witnesses are independently assigned so the no-repeat replay rule
-- cannot make a plan impossible merely because different racks share the same answer.
create or replace function private.atelier_ranked_rich_bank_v2()
returns table(lang text,rack text,shortword text,long5 text,long6 text,long7 text)
language sql immutable set search_path='' as $bank$
 values
{values}
$bank$;
revoke all on function private.atelier_ranked_rich_bank_v2() from public,anon,authenticated;

create or replace function private.atelier_ranked_rack_plan_v1(p_language text,p_seed text,p_count integer)
returns jsonb language plpgsql stable security definer set search_path='' as $function$
declare plan jsonb:='[]'::jsonb; candidate record; required_long int; mixed text; task_letter text;
begin
 if p_language is null or p_language not in ('tr','en') or p_seed is null or char_length(p_seed) not between 1 and 100
 or p_count is null or p_count not between 1 and 12 then raise exception 'invalid_ranked_plan_request'; end if;
 required_long:=case when p_count>=8 then 7 when p_count>=5 then 6 else 5 end;
 for candidate in
  select b.rack,b.shortword,case required_long when 5 then b.long5 when 6 then b.long6 else b.long7 end as longword
  from private.atelier_ranked_rich_bank_v2() b where b.lang=p_language
  order by md5(p_language||'|'||p_seed||'|'||b.rack),b.rack collate "C"
 loop
  -- Skip a witness pair if the server dictionary has changed since this bank was generated.
  if private.word_siege_word_allowed_v1(candidate.shortword,p_language) is not true or
     private.word_siege_word_allowed_v1(candidate.longword,p_language) is not true then continue; end if;
  select string_agg(substr(candidate.rack,i,1),'' order by md5(p_seed||'|'||candidate.rack||'|'||i),i)
   into mixed from generate_series(1,7) g(i);
  if mixed=candidate.rack then mixed:=substr(mixed,2)||substr(mixed,1,1); end if;
  -- Required letter is guaranteed to be in the long witness. Where both witnesses
  -- share a letter, use it: two different words suffice to complete all three tasks.
  select substr(candidate.longword,i,1) into task_letter from generate_series(1,required_long) g(i)
   order by (strpos(candidate.shortword,substr(candidate.longword,i,1))>0) desc,
    md5(p_seed||'|letter|'||candidate.rack||'|'||i), i limit 1;
  plan:=plan||jsonb_build_array(jsonb_build_object('rack',mixed,'short',char_length(candidate.shortword),
       'long',required_long,'letter',task_letter));
  exit when jsonb_array_length(plan)=p_count;
 end loop;
 if jsonb_array_length(plan)<>p_count then raise exception 'ranked_plan_unavailable'; end if;
 return plan;
end $function$;
revoke all on function private.atelier_ranked_rack_plan_v1(text,text,integer) from public,anon,authenticated;
"""
    OUT.write_text(sql); REPORT.write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
    print(json.dumps(report,ensure_ascii=False))

if __name__=='__main__': main()
