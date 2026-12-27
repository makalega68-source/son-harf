"""Compare independent, attributed candidate datasets. Never updates production dictionary."""
import argparse
import hashlib
import json
from pathlib import Path
from audit_dictionary_candidate import audit, canonical, TURKISH
from extract_turkish_wiktionary_candidate import REQUIRED, REVIEW_WORDS

def read_source(folder):
    path=folder/"candidate.txt"
    manifest=json.loads((folder/"manifest.json").read_text(encoding="utf-8"))
    audit(path,manifest)
    words=set(path.read_text(encoding="utf-8").splitlines())
    if manifest["license"]!="CC-BY-SA-4.0" or not manifest.get("source_archive_sha256"):
        raise ValueError("Unverified or incompatible source")
    return words,manifest

def compare(tr,en,baseline):
    left,lmanifest=read_source(tr)
    right,rmanifest=read_source(en)
    if lmanifest["source_url"]==rmanifest["source_url"]:
        raise ValueError("Expected distinct source editions")
    combined=left|right
    previous={w for line in baseline.read_text(encoding="utf-8").splitlines() if TURKISH.fullmatch(w:=canonical(line))}
    normalized="".join(w+"\n" for w in sorted(combined)).encode("utf-8")
    return {"activation_permitted":False,"license":"CC-BY-SA-4.0",
            "candidate_count":len(combined),"tr_count":len(left),"en_count":len(right),
            "overlap":len(left&right),"additional_from_en":len(right-left),
            "baseline_count":len(previous),"baseline_retained":len(previous&combined),
            "baseline_retained_percent":round(100*len(previous&combined)/max(1,len(previous)),2),
            "missing_required":sorted(set(REQUIRED)-combined),
            "manual_review_hits":sorted(REVIEW_WORDS&combined),
            "candidate_sha256":hashlib.sha256(normalized).hexdigest(),
            "source_manifests":[lmanifest,rmanifest],
            "release_note":"Review source versions, proper names, inflections, loss of formerly valid words and attribution before any activation."}

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tr",type=Path);parser.add_argument("en",type=Path)
    parser.add_argument("baseline",type=Path);parser.add_argument("output",type=Path)
    args=parser.parse_args()
    report=compare(args.tr,args.en,args.baseline)
    args.output.write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(report,ensure_ascii=False,indent=2))
