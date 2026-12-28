"""Review independently generated Turkish potential forms, without activation.
The output is original rule-generated vocabulary from attributed Wiktionary
verb lemmas. The existing corpus is used ONLY for aggregate coverage metrics.
Grammatical plausibility does not imply official word-game eligibility.
"""
import argparse
import collections
import json
from pathlib import Path
from audit_dictionary_candidate import canonical,TURKISH
from audit_dictionary_union import read_source
from audit_dictionary_playability import read_attributions

VOWELS=set("aeıioöuü")
# The infinitive's -mak/-mek already determines the harmony class; do not
# infer it again from the last written vowel (some loan stems are exceptional).
EXCEPTIONS={"demek":"diyebil","yemek":"yiyebil","gitmek":"gidebil"}
SOFTEN_ET={"etmek","affetmek","hissetmek","reddetmek","zannetmek","kaybetmek","seyretmek","zikretmek","devretmek","sabretmek","emretmek","halletmek","mahvetmek","defetmek","menetmek","bahşetmek"}
SAFE_T={"iletmek","yönetmek","atmak","batmak","yatmak","satmak","katmak","tutmak","yutmak","artmak","örtmek","itmek","ötmek","bitmek"}

def potential_forms(lemma):
    lemma=canonical(lemma)
    if not TURKISH.fullmatch(lemma)or not lemma.endswith(("mak","mek")):return ()
    stem=lemma[:-3]
    if not stem or stem.endswith(("abil","ebil","yabil","yebil","ıver","iver","uver","üver")):return ()
    if lemma in EXCEPTIONS:
        potential=EXCEPTIONS[lemma]
    else:
        # A conservative exception for compound stems with the common
        # auxiliary -etmek. Other t-final roots need editorial review.
        if lemma in SOFTEN_ET:
            stem=stem[:-1]+"d"
        elif stem.endswith("t") and lemma not in SAFE_T:return ()
        suffix="abil" if lemma.endswith("mak")else "ebil"
        potential=stem+("y"if stem[-1] in VOWELS else "")+suffix
    return tuple(w for w in (potential+"mek",potential+"me")if TURKISH.fullmatch(w))

def review(tr,en,baseline,out):
    root_sources=collections.defaultdict(set)
    candidate=set()
    for folder,host in [(tr,"tr.wiktionary.org"),(en,"en.wiktionary.org")]:
        words,_=read_source(folder);candidate.update(words)
        allowed=read_attributions(folder,words,host)
        for line in (folder/"verb-lemmas.tsv").read_text(encoding="utf-8").splitlines():
            root,url=line.split("\t",1)
            if (root,url)not in allowed:raise ValueError("Unattributed verb lemma")
            root_sources[root].add(url)
    generated=collections.defaultdict(set)
    for root,urls in root_sources.items():
        for form in potential_forms(root):
            if form not in candidate:
                for url in urls:generated[form].add((root,url))
    out.mkdir(parents=True,exist_ok=True)
    # The attributable source is always a root; do not imply that Wiktionary
    # attests an independently generated potential surface form.
    (out/"generated-review.tsv").write_text("".join(
        f"{form}\t{root}\t{url}\tpotential-form-v1\n"
        for form,origins in sorted(generated.items()) for root,url in sorted(origins)),encoding="utf-8")
    previous={w for line in baseline.read_text(encoding="utf-8").splitlines()if TURKISH.fullmatch(w:=canonical(line))}
    new=set(generated)
    review={"activation_permitted":False,"review_only":True,
        "root_count":len(root_sources),"additional_rule_generated_candidates":len(new),
        "old_lexicon_retained":len(previous&candidate),"old_lexicon_retained_if_all_generated_approved":len(previous&(candidate|new)),
        "grammar_reference":"https://doi.org/10.1017/CBO9780511667077.030",
        "license":"CC-BY-SA-4.0 (Wiktionary root provenance; independently generated forms)",
        "note":"Generated without using the previous dictionary as an input to word generation. Individual review and a game-rule decision are required; never merge this pack automatically."}
    (out/"generated-report.json").write_text(json.dumps(review,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(review,ensure_ascii=False))
    return review

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for name in ("tr","en","baseline","out"):p.add_argument(name,type=Path)
    a=p.parse_args()
    review(a.tr,a.en,a.baseline,a.out)
