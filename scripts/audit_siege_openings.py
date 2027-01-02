"""Independent finite-bag opening audit. Does not run Android or inspect live server matches."""
from collections import Counter
from itertools import combinations
from pathlib import Path
from random import Random
import json
import re
import statistics

ROOT = Path(__file__).resolve().parents[1]

def bag_from_source(language):
    text = (ROOT / "app/src/main/java/com/sonharf/game/WordSiegeBoardSpec.kt").read_text()
    blocks = text[text.index("fun canonicalBag"):text.index("fun shuffledBag")].split("} else {")
    block = blocks[0 if language == "en" else 1]
    pattern = r"append\('([^']+)'.toString\(\).repeat\((\d+)\)\)|append\(\"([^\"]+)\"\)|append\('([^']+)'\)"
    bag = "".join(c * int(n) if c else literal or single for c, n, literal, single in re.findall(pattern, block))
    assert len(bag) == 98
    return bag

def upper(word, language):
    return (word.translate(str.maketrans({"i": "İ", "ı": "I"})) if language == "tr" else word).upper()

def audit(language, rounds=1000):
    bag = bag_from_source(language)
    vowels = "AEIOU" if language == "en" else "AEIİOÖUÜ"
    raw = (ROOT / "app/src/main/assets/dictionary" / f"{language}.txt").read_text().splitlines()
    lowercase_bag = bag.translate(str.maketrans({"I": "ı", "İ": "i"})).lower() if language == "tr" else bag.lower()
    words = {upper(word, language) for word in raw if 2 <= len(word) <= 7 and set(word) <= set(lowercase_bag)}
    index = Counter("".join(sorted(word)) for word in words)
    def coverage(rack):
        counts = {n: sum(index[key] for key in {"".join(t) for t in combinations(sorted(rack), n)})
                  for n in range(2, 8)}
        return sum(counts.values()), sum(counts[n] for n in range(3, 8)), sum(counts[n] for n in range(4, 8))
    def balanced(rack):
        return 2 <= sum(c in vowels for c in rack) <= 4 and len(set(rack)) >= 5 and max(Counter(rack).values()) <= 2
    def playable(counts):
        return counts[0] >= 12 and counts[1] >= 4 and counts[2] >= 1
    rng, history, totals, attempts = Random(53295), [], [], []
    oracle = [(word, Counter(word)) for word in words]
    for i in range(rounds):
        for a in range(1, 129):
            deal = "".join(rng.sample(bag, len(bag)))
            player, rival = deal[:7], deal[7:14]
            keys = ["".join(sorted(r)) for r in (player, rival)]
            if keys[0] == keys[1] or any(k in history for k in keys) or not all(map(balanced, (player, rival))):
                continue
            counts = [coverage(rack) for rack in (player, rival)]
            if not all(map(playable, counts)) or max(c[0] for c in counts) > 3 * min(c[0] for c in counts):
                continue
            assert Counter(deal) == Counter(bag)
            if i % 20 == 0:
                for rack, expected in zip((player, rival), counts):
                    available = Counter(rack)
                    possible = [word for word, wc in oracle if wc <= available]
                    assert expected == (len(possible), sum(len(w) >= 3 for w in possible), sum(len(w) >= 4 for w in possible))
            totals.extend(c[0] for c in counts)
            history = (history + [keys[0]])[-64:]
            attempts.append(a)
            break
        else:
            raise AssertionError(f"{language}: no rich opening in 128 attempts")
    return {"language": language, "simulated_deals": rounds, "racks": len(totals), "min_words": min(totals),
            "mean_words": round(statistics.mean(totals), 1), "max_words": max(totals),
            "recent_opening_repeats": 0, "bag_mismatches": 0, "max_attempts": max(attempts),
            "mean_attempts": round(statistics.mean(attempts), 2),
            "scope": "bundled dictionary, independent Python simulation, local practice only"}

if __name__ == "__main__":
    print(json.dumps([audit(language) for language in ("tr", "en")], ensure_ascii=False, indent=2))
