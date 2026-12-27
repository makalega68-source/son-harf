"""Generate a candidate Turkish headword list from a pinned Wiktionary extract.

No production writes. Only explicitly Turkish lexical entries with at least one
independent sense pass. Definitions and inflected surface forms are not copied.
"""
import argparse
import collections
import hashlib
import json
import gzip
from pathlib import Path
from urllib.parse import quote

from audit_dictionary_candidate import audit, canonical, TURKISH

LEXICAL_POS = {"noun", "verb", "adj", "adv", "pron", "num", "conj", "prep", "postp", "intj", "det", "particle"}
EXCLUDED_TAGS = {"abbreviation", "initialism", "acronym", "proper-noun", "form-of",
                 "alt-of", "misspelling", "nonstandard", "obsolete", "archaic",
                 "romanization", "no-gloss", "letter"}
SOURCE_PAGE = "https://kaikki.org/trwiktionary/rawdata.html"
SOURCE_URL = "https://kaikki.org/trwiktionary/raw-wiktextract-data.jsonl.gz"
SOURCE_REVISION = "trwiktionary 2026-12-02; extraction 2026-12-19; wiktextract 859b685,76598f8"

# Independent smoke sample of basic and less common Turkish vocabulary; not copied from TDK.
REQUIRED = """ad ak al an ar as at av ay az bal bel ben bez bilge boya bıçak çam çay çiçek
çocuk çöl çöp dağ dal dar deniz dere dil diş dost duvar dünya ekmek elma ev fırın gece gül güz
harf ışık il iz kalem kapı kar karga kaşık kaya kelime kitap kök köprü kuş kış lale masa meşe
nehir okul orman ot sıfır sıra şarkı şeker şimşek taş tepe toprak tuz uçak umut üzüm
vakit yağmur yaz yıldız yol yurt yüz zeytin zihin""".split()

# Audit candidates that require human review: proper names and ordinary inflected
# forms. They are not automatically excluded when a genuine lexical homonym exists.
REVIEW_WORDS = set("ankara istanbul izmir erzurum ahmet mehmet fatma mustafa zeynep evimde kalemlerimizden gideceğim yapıyordunuz geliyorum kitabımı şehirlerimiz masamızda ağaçlardan bakıyorsunuz oynuyorsun koşuyordum".split())

def independent(entry):
    if entry.get("lang_code") != "tr":
        return None, "language"
    if entry.get("pos") not in LEXICAL_POS:
        return None, "pos"
    raw = entry.get("word", "")
    if not isinstance(raw, str):
        return None, "shape"
    word = canonical(raw)
    if not TURKISH.fullmatch(word):
        return None, "shape"
    if set(entry.get("tags", [])) & EXCLUDED_TAGS:
        return None, "tag"
    for sense in entry.get("senses", []):
        if not isinstance(sense, dict):
            continue
        if sense.get("form_of") or sense.get("alt_of") or set(sense.get("tags", [])) & EXCLUDED_TAGS:
            continue
        if any(isinstance(gloss, str) and gloss.strip() for gloss in sense.get("glosses", [])):
            return (word, raw), "accepted"
    return None, "no-independent-sense"

def digest(path):
    sha = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            sha.update(block)
    return sha.hexdigest()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    counts = collections.Counter()
    origins = collections.defaultdict(set)
    review_rows = collections.defaultdict(list)
    with gzip.open(args.source, "rt", encoding="utf-8") as stream:
        for line in stream:
            entry = json.loads(line)
            value, reason = independent(entry)
            counts[reason] += 1
            if entry.get("lang_code") == "tr" and isinstance(entry.get("word"), str):
                check_word = canonical(entry["word"])
                if check_word in REVIEW_WORDS:
                    review_rows[check_word].append({"raw": entry["word"], "pos": entry.get("pos"),
                         "decision": reason, "entry_tags": entry.get("tags", []),
                         "sense_tags": [sense.get("tags", []) for sense in entry.get("senses", []) if isinstance(sense, dict)],
                         "source_page": "https://tr.wiktionary.org/wiki/" + quote(entry["word"], safe="")})
            if value is not None:
                word, raw = value
                origins[word].add(raw)
    if not origins:
        raise ValueError("Source yielded no Turkish lexical entries")
    candidate = args.output / "candidate.txt"
    candidate.write_text("".join(word + "\n" for word in sorted(origins)), encoding="utf-8")
    manifest = {"source_url": SOURCE_URL, "source_revision": SOURCE_REVISION,
                "license": "CC-BY-SA-4.0", "license_url": "https://creativecommons.org/licenses/by-sa/4.0/",
                "attribution": "Turkish Wiktionary contributors, extracted by Wiktextract/Kaikki. Filtered, deduplicated and normalized; see page URLs in attribution.tsv.",
                "sha256": digest(candidate), "source_archive_sha256": digest(args.source)}
    (args.output / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    with (args.output / "attribution.tsv").open("w", encoding="utf-8") as out:
        for word in sorted(origins):
            for page in sorted(origins[word]):
                out.write(word + "\t" + "https://tr.wiktionary.org/wiki/" + quote(page, safe="") + "\n")
    report = audit(candidate, manifest, REQUIRED)
    report.update({"rejection_counts": counts, "required_sample_size": len(REQUIRED),
                   "source_archive_sha256": manifest["source_archive_sha256"],
                   "proper_name_review": "POS filter only, manual review remains required",
                   "definition_and_inflection_review": "Not activated; independent sense headword filter only",
                   "manual_review_hits": sorted(REVIEW_WORDS & origins.keys()),
                   "review_sample_size": len(REVIEW_WORDS)})
    (args.output / "report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    (args.output / "lexical-review.json").write_text(json.dumps(review_rows, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
