"""Audit historical server rack banks against shipped dictionaries; read-only, no DB calls."""
from collections import Counter
from pathlib import Path
import json
import re

ROOT = Path(__file__).resolve().parents[1]
MIGRATIONS = ROOT / "supabase/migrations"


def audit(lang):
    source = (ROOT / f"app/src/main/assets/dictionary/{lang}.txt").read_text(encoding="utf-8")
    words = {x for x in source.splitlines() if 3 <= len(x) <= 7}
    index = [(w, Counter(w)) for w in words]
    arena = (MIGRATIONS / "20261223044921_competition_circuit_v1.sql").read_text(encoding="utf-8")
    ranked = (MIGRATIONS / "20261228018000_atelier_ranked_rack_proof_v1.sql").read_text(encoding="utf-8")
    pool_function = arena.split("create or replace function tahti_competition.letters")[1].split("create or replace function")[0]
    array = re.findall(r"array\[([^]]+)\]", pool_function)[0 if lang == "en" else 1]
    pools = re.findall(r"'([^']+)'", array)
    bank = re.findall(r"\('" + lang + r"','([^']+)','([^']+)','([^']+)','([^']+)'\)", ranked)

    def coverage(rack):
        letters = Counter(rack)
        return sum(counts <= letters for _, counts in index)

    return {
        "language": lang,
        "scope": "repository migrations and bundled words; not live Supabase state",
        "arena_distinct_racks": len({"".join(sorted(r)) for r in pools}),
        "arena_options": {r: coverage(r) for r in pools},
        "ranked_distinct_racks": len({"".join(sorted(r)) for r, *_ in bank}),
        "ranked_below_20": {r: n for r, *_ in bank if (n := coverage(r)) < 20},
        "ranked_missing_or_unbuildable_witnesses": [
            {"rack": r, "short": s, "long": l, "letter": c}
            for r, s, l, c in bank
            if s not in words or l not in words or not Counter(s) <= Counter(r)
            or not Counter(l) <= Counter(r) or c not in r
        ],
    }


if __name__ == "__main__":
    print(json.dumps([audit(lang) for lang in ("tr", "en")], ensure_ascii=False, indent=2))
