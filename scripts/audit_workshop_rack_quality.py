"""Independent bundled-dictionary coverage check for the local practice quality floor."""
from collections import Counter
from itertools import combinations
from pathlib import Path
from random import Random
import json

ROOT = Path(__file__).resolve().parents[1]
ALPHABETS = {"tr": ("abcçdefgğhıijklmnoöprsştuüvyz", "aeıioöuü"),
             "en": ("abcdefghijklmnopqrstuvwxyz", "aeiou")}


def audit(language, rounds=300):
    alphabet, vowels = ALPHABETS[language]
    raw = (ROOT / "app/src/main/assets/dictionary" / f"{language}.txt").read_text(encoding="utf-8")
    words = {w for w in raw.splitlines() if 3 <= len(w) <= 7 and set(w) <= set(alphabet)}
    index = Counter("".join(sorted(w)) for w in words)
    candidates = sorted(rack for rack in index if len(rack) == 7 and
                        2 <= sum(c in vowels for c in rack) <= 4 and
                        len(set(rack)) >= 5 and max(Counter(rack).values()) <= 2)

    def counts(rack):
        return {n: sum(index[s] for s in {"".join(t) for t in combinations(rack, n)})
                for n in range(3, 8)}

    eligible = {}
    all_totals = []
    for rack in candidates:
        by_length = counts(rack)
        total = sum(by_length.values())
        all_totals.append(total)
        if total >= 20 and by_length[3] + by_length[4] >= 8 and sum(by_length[n] for n in (5, 6, 7)) >= 5 and by_length[7]:
            eligible[rack] = by_length
    assert len(eligible) > 64, (language, len(eligible))
    history, totals = [], []
    rng = Random(9107)
    # Independently verify selected racks with a brute-force multiset oracle.
    cached_word_counts = [(w, Counter(w)) for w in words]
    for _ in range(rounds):
        rack = rng.choice([r for r in eligible if r not in history])
        available = Counter(rack)
        brute = Counter(len(w) for w, letters in cached_word_counts if letters <= available)
        assert all(brute[n] == eligible[rack][n] for n in range(3, 8))
        totals.append(sum(brute.values()))
        assert rack not in history
        history = (history + [rack])[-64:]
    return {"language": language, "canonical_shape_words": len(words), "balanced_seven_letter_candidates": len(candidates),
            "eligible_racks": len(eligible), "candidate_min": min(all_totals),
            "quality_floor": 20, "simulated_rounds": rounds, "selected_min": min(totals),
            "selected_max": max(totals), "selected_mean": round(sum(totals) / rounds, 1),
            "recent_multiset_repeats": 0, "scope": "bundled dictionary, initial racks, independent Python oracle"}


if __name__ == "__main__":
    print(json.dumps([audit(lang) for lang in ("tr", "en")], ensure_ascii=False, indent=2))
