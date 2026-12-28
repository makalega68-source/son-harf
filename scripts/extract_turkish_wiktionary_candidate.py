"""Generate a candidate Turkish headword list from a pinned Wiktionary extract.

No production writes. Only explicitly Turkish lexical entries with at least one
independent sense pass. Definitions and inflected surface forms are not copied.
"""
import argparse
import collections
import hashlib
import json
import re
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
EN_SOURCE_URL = "https://kaikki.org/dictionary/raw-wiktextract-data.jsonl.gz"
EN_SOURCE_REVISION = "enwiktionary 2026-10-01; extraction 2026-10-30; wiktextract 19f9a30,6f96ddf"

# Independent smoke sample of basic and less common Turkish vocabulary; not copied from TDK.
REQUIRED = """ad ak al an ar as at av ay az bal bel ben bez bilge boya bıçak çam çay çiçek
çocuk çöl çöp dağ dal dar deniz dere dil diş dost duvar dünya ekmek elma ev fırın gece gül güz
harf ışık il iz kalem kapı kar karga kaşık kaya kelime kitap kök köprü kuş kış lale masa meşe
nehir okul orman ot sıfır sıra şarkı şeker şimşek taş tepe toprak tuz uçak umut üzüm
vakit yağmur yaz yıldız yol yurt yüz zeytin zihin""".split()

# Audit candidates that require human review: proper names and ordinary inflected
# forms. They are not automatically excluded when a genuine lexical homonym exists.
REVIEW_WORDS = set("""ankara istanbul izmir erzurum ahmet mehmet fatma mustafa zeynep
adana antalya eskişehir trabzon kayseri malatya sinop sakarya edirne diyarbakır
ali veli ayşe emine rabia tuğçe murat mehmetçik selçuk
evimde kalemlerimizden gideceğim yapıyordunuz geliyorum kitabımı şehirlerimiz masamızda
ağaçlardan bakıyorsunuz oynuyorsun koşuyordum yürüyorum yürüyorsunuz okuyacakmışım
okumuşsunuz yazmıştınız yazacaklarınız seviyorum seviyorsunuz almıştık çalışıyordum
gözlüklerimden arkadaşlarıyla defterinizde kitaplarımızı sınıflarımızda
bahçemizden okullarımızın sandalyeleriniz tarlalarınızda gönlünüzde
tbmm tdk trt""".split())

# Turkish Wiktionary also describes inflected forms in free-text glosses
# (e.g. "… sözcüğünün … tekil şahıs … çekimi") without machine-readable form_of.
# Require both a referring expression and an explicit grammatical-form ending,
# rather than excluding every definition containing "çekim".
FORM_GLOSS = re.compile(
    r"\b(?:sözcüğünün|kelimesinin|fiilinin|eyleminin|adının|isminin)\b.{0,220}"
    r"\b(?:çekimi|çekimlenmiş biçimi|çekimli biçimi|çekimlenmiş hali|çekimlenmiş hâli|"
    r"çoğulu|çoğul biçimi|çoğul hali|çoğul hâli)\s*[.!]?\s*$",
    re.IGNORECASE,
)

# Some proper names are mislabeled as nouns in the source. Filter explicit
# name glosses, not ordinary lower-case homonyms (e.g. veli, murat).
NAME_GLOSS = re.compile(
    r"^\s*(?:bir\s+)?(?:erkek|kadın|kız|kişi|şahıs)\s+(?:adı|ismi)\b",
    re.IGNORECASE,
)
PLACE_GLOSS = re.compile(
    r"\b(?:iline|ilçesine|beldesine)\s+bağlı\s+(?:bir\s+)?(?:köy|mahalle|belde)\b",
    re.IGNORECASE,
)

EN_NAME_GLOSS = re.compile(r"^\s*(?:a|an|the)?\s*(?:(?:male|female|unisex|masculine|feminine)\s+)?(?:given name|surname|family name|personal name)\b", re.IGNORECASE)
EN_PLACE_GLOSS = re.compile(r"^\s*(?:a|an|the)?\s*(?:village|town|city|district|province|municipality)\s+(?:in|of)\b", re.IGNORECASE)
EN_FORM_GLOSS = re.compile(
    r"^\s*(?:plural|singular|inflection|alternative form|alternative spelling|conjugation|"
    r"declension|misspelling|abbreviation|initialism)\s+of\b"
    r"|^\s*(?:first|second|third)[ -]person\s+(?:singular|plural)\b.{0,125}"
    r"\b(?:possessive|locative|genitive|dative|accusative|ablative|indicative|imperative|"
    r"subjunctive|tense|conjugation|participle|form)\b.{0,45}\bof\s+\S",
    re.IGNORECASE,
)

# The English entry's rare gemstone sense is not independently corroborated by
# the Turkish edition. Keep it out of the game review candidate until an
# editor verifies it; do not blacklist homonyms that have established senses.
EDITORIAL_HOLD = {"zeynep": "uncorroborated rare common-noun sense; common proper name"}

def is_proper_gloss(raw, gloss, edition="tr"):
    if edition == "en":
        return bool(EN_NAME_GLOSS.search(gloss)) or (raw[:1].isupper() and bool(EN_PLACE_GLOSS.search(gloss)))
    return bool(NAME_GLOSS.search(gloss)) or (raw[:1].isupper() and bool(PLACE_GLOSS.search(gloss)))

def is_form_gloss(gloss, edition="tr"):
    return bool((EN_FORM_GLOSS if edition == "en" else FORM_GLOSS).search(gloss.strip()))

def independent(entry, edition="tr"):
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
        glosses = [gloss for gloss in sense.get("glosses", []) if isinstance(gloss, str) and gloss.strip()]
        # Wiktextract may include multiple ancestor glosses. A form-defining
        # gloss in the same sense invalidates that sense, not other senses.
        if glosses and not any(is_form_gloss(gloss, edition) or is_proper_gloss(raw, gloss, edition) for gloss in glosses):
            if word in EDITORIAL_HOLD:
                return None, "editorial-hold"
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
    parser.add_argument("--edition", choices=("tr","en"), default="tr", help="Raw Wiktionary source edition")
    parser.add_argument("--baseline", type=Path, help="Existing game corpus; aggregate comparison only")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    counts = collections.Counter()
    origins = collections.defaultdict(set)
    verb_origins = collections.defaultdict(set)
    review_rows = collections.defaultdict(list)
    # The raw English edition is very large. Scan each compressed line first;
    # only potential Turkish lexical entries require JSON decoding.
    lang_marker = re.compile(rb'"lang_code"\s*:\s*"tr"')
    with gzip.open(args.source, "rb") as stream:
        for line in stream:
            if args.edition == "en" and not lang_marker.search(line):
                counts["language-prefilter"] += 1
                continue
            entry = json.loads(line)
            value, reason = independent(entry, args.edition)
            counts[reason] += 1
            if entry.get("lang_code") == "tr" and isinstance(entry.get("word"), str):
                check_word = canonical(entry["word"])
                if check_word in REVIEW_WORDS:
                    review_rows[check_word].append({"raw": entry["word"], "pos": entry.get("pos"),
                         "decision": reason, "entry_tags": entry.get("tags", []),
                         "sense_tags": [sense.get("tags", []) for sense in entry.get("senses", []) if isinstance(sense, dict)],
                         "glosses": [gloss[:240] for sense in entry.get("senses", []) if isinstance(sense, dict) for gloss in sense.get("glosses", []) if isinstance(gloss, str)][:4],
                         "source_page": "https://" + args.edition + ".wiktionary.org/wiki/" + quote(entry["word"], safe="")})
            if value is not None:
                word, raw = value
                origins[word].add(raw)
                if entry.get("pos") == "verb" and word.endswith(("mak","mek")):
                    verb_origins[word].add(raw)
    if not origins:
        raise ValueError("Source yielded no Turkish lexical entries")
    wiki_prefix = "https://" + args.edition + ".wiktionary.org/wiki/"
    candidate = args.output / "candidate.txt"
    candidate.write_text("".join(word + "\n" for word in sorted(origins)), encoding="utf-8")
    manifest = {"source_url": EN_SOURCE_URL if args.edition == "en" else SOURCE_URL, "source_revision": EN_SOURCE_REVISION if args.edition == "en" else SOURCE_REVISION,
                "license": "CC-BY-SA-4.0", "license_url": "https://creativecommons.org/licenses/by-sa/4.0/",
                "attribution": ("English" if args.edition == "en" else "Turkish") + " Wiktionary contributors, extracted by Wiktextract/Kaikki. Filtered, deduplicated and normalized; see page URLs in attribution.tsv.",
                "sha256": digest(candidate), "source_archive_sha256": digest(args.source)}
    (args.output / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    with (args.output / "attribution.tsv").open("w", encoding="utf-8") as out:
        for word in sorted(origins):
            for page in sorted(origins[word]):
                out.write(word + "\t" + wiki_prefix + quote(page, safe="") + "\n")
    with (args.output / "verb-lemmas.tsv").open("w", encoding="utf-8") as out:
        for word in sorted(verb_origins):
            for page in sorted(verb_origins[word]):
                out.write(word + "\t" + wiki_prefix + quote(page, safe="") + "\n")
    report = audit(candidate, manifest, REQUIRED)
    report["verb_lemma_count"] = len(verb_origins)
    report["candidate_length_distribution"] = dict(sorted(collections.Counter(map(len, origins)).items()))
    if args.baseline:
        previous = {word for raw in args.baseline.read_text(encoding="utf-8").splitlines()
                    if TURKISH.fullmatch(word := canonical(raw))}
        candidate_words = set(origins)
        report["baseline_comparison"] = {"previous": len(previous), "candidate": len(candidate_words),
             "shared": len(previous & candidate_words), "previous_only": len(previous - candidate_words),
             "candidate_only": len(candidate_words - previous),
             "previous_retained_percent": round(100 * len(previous & candidate_words) / max(1, len(previous)), 2),
             "previous_length_distribution": dict(sorted(collections.Counter(map(len, previous)).items()))}
    report.update({"rejection_counts": counts, "required_sample_size": len(REQUIRED),
                   "source_archive_sha256": manifest["source_archive_sha256"],
                   "proper_name_review": "POS, explicit proper-name gloss and location filters; manual review remains required",
                   "definition_and_inflection_review": "Not activated; independent sense headword filter only",
                   "manual_review_hits": sorted(REVIEW_WORDS & origins.keys()),
                   "review_sample_size": len(REVIEW_WORDS)})
    (args.output / "report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    (args.output / "lexical-review.json").write_text(json.dumps(review_rows, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False, indent=2))
    # Only print unresolved review hits, with their attributed source URLs.
    for word in report["manual_review_hits"]:
        print(json.dumps({"unresolved_review": word, "entries": review_rows[word][:3]}, ensure_ascii=False))

if __name__ == "__main__":
    main()
