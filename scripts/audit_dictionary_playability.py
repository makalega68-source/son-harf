"""Build a licensed *review* pack and audit actual word-game coverage. No activation."""
import argparse
import collections
import hashlib
import json
from pathlib import Path
from urllib.parse import urlsplit
from audit_dictionary_candidate import canonical, TURKISH
from audit_dictionary_union import read_source
from extract_turkish_wiktionary_candidate import REQUIRED, REVIEW_WORDS

# Original editorial smoke sample; not taken from the previous dictionary.
COMMON = set("""ağaç akşam ana araba arkadaş ayakkabı ayna ayran bahar bahçe balkon balık banka bayrak
bebek biber bilek bilgi bulut burun buz cam ceviz cümle çadır çanta çarşı çatal çatı çaydanlık
çerçeve çilek çorap çorba davul demir denge ders direk dondurma dosya dudak düğme düğün dürbün
efsane ekin eldiven emek erik etek fındık fil fincan fırça fırtına futbol gemi göz gözlük
gökyüzü gölge gömlek gönül güneş güvercin halı hastane havlu hediye heykel hikaye horoz ıspanak
ırmak iğne inci insan iskele istasyon işaret kabak kafe kağıt kahve kahvaltı kamera kanat kapak
kaplumbağa karınca kartal kase kavanoz kavun kayık keman kiraz kiremit kova kumaş kurbağa
kuru kuruş kürek kütüphane lahana limon lamba madalya makas mandal mangal martı mektup merdiven
meyve mıknatıs mühendis müzik nal nane nar nota ocak okyanus ordu ördek örnek örtü oyuncak
oyun pala palto pamuk pencere perde piyano portakal posta radyo raf renk resim robot
rüzgar sabun saat sakız salıncak sandalye saray sayfa sepet serçe sincap soba sofra
sokak sünger süt şapka şeftali şemsiye şişe tahta tavşan telefon televizyon tenis
terazi tereyağı tiyatro toka tomurcuk top tren turuncu uçurtma un vazo vergi vişne
yağ yangın yaprak yatak yelken yemek yengeç yenilik yorgan yoğurt yumurta zarf
zebra zil zımba zurna akıllı çalışkan dostluk güzellik iyilik kardeşlik kitaplık
mutluluk oyunculuk ressamlık sessizlik sıcaklık temizlik yaratıcılık özgürlük
anlamak anlatmak bakmak başlamak beklemek bilmek boyamak çalışmak çizmek düşünmek
gezmek görmek gülmek içmek inmek koşmak okumak oynamak öğrenmek sevmek sürmek
taşımak uçmak uyumak vermek yapmak yazmak yürümek""".split()) | set(REQUIRED)
# Proper-name-only examples; common lexical homonyms are deliberately not on this list.
NAME_ONLY = set("ankara istanbul izmir erzurum zeynep trabzon eskişehir diyarbakır ahmet mehmet fatma".split())
ALPHABET="abcçdefgğhıijklmnoöprsştuüvyz"
RACKS = [["kalemir","ela","kalem","k"],["kitapçı","kat","kitap","k"],["meraklı","kar","merak","m"],["denizci","din","deniz","d"],["çalışan","çan","çalışan","ç"],["bahçeli","bal","bahçe","b"],["portakl","kap","toprak","t"],["oyuncak","kan","oyuncak","o"],["şehirli","şer","şehir","ş"],["karınca","arı","karınca","k"],["yazılım","yaz","yazılım","y"],["çiçekli","çil","çiçek","ç"],["mektuba","tam","mabet","m"],["cesaret","ter","cesaret","c"],["krallık","kıl","krallık","k"],["maharet","mat","maharet","m"],["anlatım","alt","anlatım","a"],["tiyatro","toy","tiyatro","t"],["özgürce","göz","özgür","ö"],["işçilik","kil","işçilik","i"],["tarifli","fil","tarif","t"],["oynamak","yak","oynamak","o"],["bilmece","bel","bilmece","b"],["mekanik","kim","mekanik","m"],["papatya","yat","papatya","p"],["lavanta","nal","lavanta","l"],["patates","pas","patates","p"]]

def signature(word): return "".join(sorted(word))

def rack_count(words, rack):
    signatures = {signature("".join(rack[i] for i in range(7) if mask & (1<<i))) for mask in range(1,128) if mask.bit_count() >= 3}
    return sum(len(word) <= 7 and len(word)>=3 and signature(word) in signatures for word in words)

def distribution(words):
    return {"length":dict(sorted(collections.Counter(map(len,words)).items())),
            "initial":{c:sum(w.startswith(c) for w in words) for c in ALPHABET},
            "terminal":{c:sum(w.endswith(c) for w in words) for c in ALPHABET}}

def read_attributions(folder, words, expected_host):
    rows=set()
    for line in (folder/"attribution.tsv").read_text(encoding="utf-8").splitlines():
        word,url=line.split("\t",1)
        parsed=urlsplit(url)
        if word not in words or parsed.scheme!="https" or parsed.netloc!=expected_host or not parsed.path.startswith("/wiki/"):
            raise ValueError("Malformed or unrelated source attribution")
        rows.add((word,url))
    if {w for w,_ in rows}!=words:
        raise ValueError("Attribution missing for candidate words")
    return rows

def build(tr,en,baseline,out):
    left,lm=read_source(tr);right,rm=read_source(en)
    words=left|right
    origins=read_attributions(tr,left,"tr.wiktionary.org") | read_attributions(en,right,"en.wiktionary.org")
    prev={w for line in baseline.read_text(encoding="utf-8").splitlines() if TURKISH.fullmatch(w:=canonical(line))}
    out.mkdir(parents=True,exist_ok=True)
    content="".join(w+"\n" for w in sorted(words)).encode()
    (out/"tr-candidate.txt").write_bytes(content)
    (out/"attribution.tsv").write_text("".join(w+"\t"+u+"\n" for w,u in sorted(origins)),encoding="utf-8")
    (out/"LICENSE-NOTICE.txt").write_text(
        "Turkish Wiktionary and English Wiktionary contributors; raw extraction by Wiktextract/Kaikki.\n"
        "Adaptation: normalized spellings, lexical/shape filtering, deduplication, merged editions.\n"
        "Licensed CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/\n"
        "See attribution.tsv for source page of each resulting record and manifest.json for exact dump digests.\n"
        "REVIEW ONLY: not the active Kelime Tahti game dictionary.\n",encoding="utf-8")
    common={canonical(w) for w in COMMON}
    ranks=[{"rack":r,"previous_options":rack_count(prev,r),"candidate_options":rack_count(words,r),
            "short_witness_present":s in words,"long_witness_present":l in words,"long_length":len(l)} for r,s,l,c in RACKS]
    report={"activation_permitted":False,"license":"CC-BY-SA-4.0",
        "sha256":hashlib.sha256(content).hexdigest(),"attribution_records":len(origins),
        "candidate_count":len(words),"sources":[lm,rm],
        "ordinary_word_sample_count":len(common),"ordinary_word_sample_missing":sorted(common-words),
        "known_name_only_hits":sorted(words&NAME_ONLY),"manual_review_hits":sorted(words&REVIEW_WORDS),
        "old_word_retention_by_length":{str(n):{"old":sum(len(w)==n for w in prev),"retained":sum(len(w)==n for w in words&prev)}
                                        for n in range(2,16)},
        "candidate_distribution":distribution(words),"previous_distribution":distribution(prev),
        "ranked_rack_review":ranks,
        "ranked_bank_long_seven_eligible":sum(x["short_witness_present"] and x["long_witness_present"] and x["long_length"]==7 for x in ranks),
        "release_gate":"Editorial review, name/inflection review, complete source permission, and client/server/AI parity before any activation."}
    (out/"manifest.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps({k:report[k] for k in ("candidate_count","ordinary_word_sample_count","ordinary_word_sample_missing","known_name_only_hits","manual_review_hits","ranked_bank_long_seven_eligible")},ensure_ascii=False))
    return report

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for name in ("tr","en","baseline","out"):p.add_argument(name,type=Path)
    a=p.parse_args()
    build(a.tr,a.en,a.baseline,a.out)
