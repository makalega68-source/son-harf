"""Render the isolated Arena rack proposal from the shipped canonical TR/EN corpora.

No live database access or writes. Candidate selection matches the independent audit
and proves every included multiset against the bundled canonical dictionary.
"""
from collections import Counter, defaultdict
from itertools import combinations
from pathlib import Path
import hashlib
import json

ROOT = Path(__file__).resolve().parents[1]
REPORT = ROOT / "supabase/reports/kt77_candidate_rack_bank_audit.json"
OUT = ROOT / "supabase/proposals/kt77_arena_rich_racks_v2.sql"
RULES = {"tr": ("abcçdefgğhıijklmnoöprsştuüvyz", "aeıioöuü"),
         "en": ("abcdefghijklmnopqrstuvwxyz", "aeiou")}

def bank(lang):
    alphabet,vowels=RULES[lang]
    raw=(ROOT/f"app/src/main/assets/dictionary/{lang}.txt").read_bytes()
    digest=hashlib.sha256(raw).hexdigest()
    words={w for w in raw.decode().splitlines() if 3<=len(w)<=7 and set(w)<=set(alphabet)}
    signatures=defaultdict(list)
    for word in sorted(words):
        signatures["".join(sorted(word))].append(word)
    eligible=[]
    for rack in sorted(signatures):
        if len(rack)!=7 or len(set(rack))<5 or max(Counter(rack).values())>2 or not 2<=sum(c in vowels for c in rack)<=4:
            continue
        possible={word for n in range(3,8)
                  for part in {"".join(piece) for piece in combinations(rack,n)}
                  for word in signatures.get(part,())}
        lengths=Counter(map(len,possible))
        if len(possible)>=30 and lengths[3]+lengths[4]>=10 and sum(lengths[n] for n in (5,6,7))>=8 and all(lengths[n]>=1 for n in range(3,8)):
            eligible.append(rack)
    result=sorted(eligible,key=lambda r:hashlib.sha256(f"kt77-candidate-v1|{lang}|{digest}|{r}".encode()).digest())[:256]
    expected=next(r for r in json.loads(REPORT.read_text()) if r["language"]==lang)
    assert len(result)==len(set(result))==256
    assert hashlib.sha256("\n".join(result).encode()).hexdigest()==expected["candidate_bank_sha256"]
    return result

def array(items):
    return "array[\n      "+",\n      ".join(",".join("'"+w+"'" for w in items[i:i+8]) for i in range(0,len(items),8))+"\n    ]::text[]"

def render():
    tr,en=(array(bank(lang)) for lang in ('tr','en'))
    legacy=(ROOT/"supabase/migrations/20261223044921_competition_circuit_v1.sql").read_text()
    start="create or replace function tahti_competition.start_round("+legacy.split("create or replace function tahti_competition.start_round(",1)[1].split("end $$;",1)[0]+"end $$;"
    original="letters=tahti_competition.letters(r.language),"
    assert start.count(original)==1
    start=start.replace(original, """letters=case when p_phase in ('mind','castles') or char_length(r.letters)<>7
    then tahti_competition.rich_letters_v2(r.language,r.id,r.letters) else r.letters end,""")
    return f"""-- PROPOSAL: apply to an isolated PostgreSQL service first. No user/table writes.
-- The source bank has 256 unique canonical multisets per language, all >=30 options.
-- Existing room values, clocks, scoring, public RPCs, wallets and stored matches are unchanged.
-- Non-rack phases preserve the last rack so the most recent played rack survives the final.
create or replace function tahti_competition.rack_signature_v2(p_letters text) returns text
language sql immutable set search_path='' as $$
 select coalesce(string_agg(substr(p_letters,i,1),'' order by substr(p_letters,i,1) collate "C"),'')
 from generate_series(1,char_length(coalesce(p_letters,''))) g(i)
$$;

create or replace function tahti_competition.rich_rack_bank_v2(p_language text) returns text[]
language sql immutable set search_path='' as $$
 select case p_language when 'tr' then {tr}
 when 'en' then {en}
 else array[]::text[] end
$$;

create or replace function tahti_competition.rich_letters_v2(p_language text,p_room_id uuid,p_previous text) returns text
language plpgsql volatile set search_path='' as $$
declare excluded text[]; picked text; mixed text;
begin
 if p_language is null or p_language not in ('tr','en') then raise exception 'circuit_invalid_language';end if;
 -- At most 8 previous rooms for each active roster member, plus the current rack.
 -- The existing (user_id, joined_at DESC) index bounds each participant's lookup.
 select coalesce(array_agg(distinct tahti_competition.rack_signature_v2(recent.letters)),array[]::text[])
 into excluded from (
    select coalesce(p_previous,'') as letters
    union all
    select previous.letters
    from tahti_competition.players cp
    cross join lateral (
        select past.letters
        from tahti_competition.players old
        join tahti_competition.rooms past on past.id=old.room_id
        where old.user_id=cp.user_id and old.room_id<>p_room_id
          and past.language=p_language and char_length(past.letters)=7
          and past.status in ('playing','finished','cancelled')
        order by old.joined_at desc,old.room_id
        limit 8
    ) previous
    where cp.room_id=p_room_id and not cp.withdrawn
 ) recent;
 select candidate.rack into picked
 from unnest(tahti_competition.rich_rack_bank_v2(p_language)) candidate(rack)
 where not candidate.rack=any(excluded)
 order by random() limit 1;
 -- 256 racks and a legitimate roster of at most 10 means >=175 remain.
 if picked is null then raise exception 'circuit_rack_unavailable';end if;
 select string_agg(substr(picked,i,1),'' order by random()) into mixed from generate_series(1,7) g(i);
 return mixed;
end $$;

revoke all on function tahti_competition.rack_signature_v2(text),
 tahti_competition.rich_rack_bank_v2(text),tahti_competition.rich_letters_v2(text,uuid,text) from public,anon,authenticated;

{start}

revoke all on function tahti_competition.start_round(uuid,text) from public,anon,authenticated;
"""

if __name__=="__main__":
    import sys
    content=render()
    if "--check" in sys.argv:
        assert OUT.read_text()==content, "proposal doesn't match deterministic source"
        print("PASS deterministic Arena rack proposal and both audit hashes")
    else:
        OUT.write_text(content)
        print(OUT)
