"""Offline candidate bank for future isolated Supabase testing; does not call or modify a DB.

Do not deploy the candidates without rechecking the live canonical dictionary and cohort
contracts. The default report exposes counts and hashes, not future match plans or witnesses.
"""
from collections import Counter, defaultdict
from itertools import combinations
from pathlib import Path
import hashlib
import json
import statistics

ROOT = Path(__file__).resolve().parents[2]
RULES = {
    "tr": ("abcçdefgğhıijklmnoöprsştuüvyz", "aeıioöuü"),
    "en": ("abcdefghijklmnopqrstuvwxyz", "aeiou"),
}
BANK_SIZE = 256

def signature(word):
    return "".join(sorted(word))

def audit(language):
    alphabet, vowels = RULES[language]
    data = (ROOT / "app/src/main/assets/dictionary" / f"{language}.txt").read_bytes()
    corpus_hash = hashlib.sha256(data).hexdigest()
    words = {word for word in data.decode("utf-8").splitlines()
             if 3 <= len(word) <= 7 and set(word) <= set(alphabet)}
    indexed = defaultdict(list)
    for word in sorted(words):
        indexed[signature(word)].append(word)

    def options(rack):
        return {w for n in range(3, 8)
                for part in {"".join(piece) for piece in combinations(rack, n)}
                for w in indexed.get(part, ())}

    eligible = {}
    for rack in sorted(indexed):
        if len(rack) != 7 or not 2 <= sum(c in vowels for c in rack) <= 4:
            continue
        if len(set(rack)) < 5 or max(Counter(rack).values()) > 2:
            continue
        possible = options(rack)
        lengths = Counter(map(len, possible))
        # Every difficulty gets a verified 5-, 6- or 7-letter task. It also has
        # plenty of short and long alternatives (not merely two witness words).
        if (len(possible) >= 30 and lengths[3] + lengths[4] >= 10
                and sum(lengths[n] for n in (5, 6, 7)) >= 8
                and all(lengths[n] >= 1 for n in (3, 4, 5, 6, 7))):
            eligible[rack] = lengths

    order = sorted(eligible, key=lambda r: hashlib.sha256(
        f"kt77-candidate-v1|{language}|{corpus_hash}|{r}".encode()).digest())
    bank = order[:BANK_SIZE]
    assert len(bank) == BANK_SIZE and len(set(bank)) == BANK_SIZE
    oracle = [(word, Counter(word)) for word in words]
    for rack in bank:
        available = Counter(rack)
        possible = [word for word, counts in oracle if counts <= available]
        assert Counter(map(len, possible)) == eligible[rack]
        assert sum(eligible[rack].values()) >= 30
    totals = [sum(eligible[rack].values()) for rack in bank]
    return {
        "language": language, "dictionary_sha256": corpus_hash,
        "eligible_distinct_racks": len(eligible), "draft_bank_size": len(bank),
        "minimum_words": min(totals), "mean_words": round(statistics.mean(totals), 1),
        "maximum_words": max(totals), "duplicate_multisets": len(bank)-len(set(bank)),
        "all_lengths_3_to_7_available": True,
        "candidate_bank_sha256": hashlib.sha256("\n".join(bank).encode()).hexdigest(),
        "scope": "local bundled dictionary only; not deployed, not live server validation",
    }

if __name__ == "__main__":
    print(json.dumps([audit(language) for language in ("tr", "en")], ensure_ascii=False, indent=2))
