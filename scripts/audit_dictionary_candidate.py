"""Review an independently sourced candidate without modifying game assets or Supabase."""
import argparse
import hashlib
import json
import re
import unicodedata
from pathlib import Path

TURKISH = re.compile(r"[abcçdefgğhıijklmnoöprsştuüvyz]{2,15}\Z")
TRANSLATE = str.maketrans({"I": "ı", "İ": "i", "â": "a", "î": "i", "û": "u"})
ALLOWED_LICENSES = {"CC-BY-4.0", "CC-BY-SA-4.0", "MPL-2.0", "CC0-1.0", "MIT"}

def canonical(raw):
    return unicodedata.normalize("NFC", raw.strip()).translate(TRANSLATE).lower().translate(TRANSLATE)

def audit(candidate, manifest, required=()):
    raw = candidate.read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    for field in ("source_url", "source_revision", "license", "license_url", "attribution", "sha256"):
        if not isinstance(manifest.get(field), str) or not manifest[field].strip():
            raise ValueError(f"Missing provenance: {field}")
    if manifest["license"] not in ALLOWED_LICENSES:
        raise ValueError("Unreviewed license identifier")
    if digest != manifest["sha256"]:
        raise ValueError("Candidate digest mismatch")
    if not manifest["source_url"].startswith("https://") or not manifest["license_url"].startswith("https://"):
        raise ValueError("Source and license URLs must be HTTPS")
    accepted = set()
    duplicates = invalid = 0
    for line in raw.decode("utf-8").splitlines():
        word = canonical(line)
        if not TURKISH.fullmatch(word):
            invalid += 1
            continue
        if word in accepted:
            duplicates += 1
        accepted.add(word)
    missing = sorted({canonical(word) for word in required} - accepted)
    normalized = "".join(word + "\n" for word in sorted(accepted)).encode("utf-8")
    return {"source": manifest["source_url"], "source_revision": manifest["source_revision"],
            "license": manifest["license"], "source_sha256": digest,
            "normalized_sha256": hashlib.sha256(normalized).hexdigest(),
            "accepted": len(accepted), "duplicates": duplicates, "invalid": invalid,
            "missing_required": missing,
            "needs_manual_license_and_lexical_review": True,
            "activation_permitted": False}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--required", type=Path, help="Independently curated must-accept list")
    args = parser.parse_args()
    required = args.required.read_text(encoding="utf-8").splitlines() if args.required else []
    print(json.dumps(audit(args.candidate, json.loads(args.manifest.read_text(encoding="utf-8")), required),
                     ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
