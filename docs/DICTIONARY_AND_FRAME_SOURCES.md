# Son Harf dictionary and purchased frame provenance

## Canonical dictionaries

Son Harf uses `public.dictionary_words` as the authoritative word corpus. Mobile clients fetch a language-specific, game-allowed snapshot through `get_dictionary_snapshot_v3`. The game snapshot accepts words between 2 and 15 characters so the local canonical cache covers the full 15×15 Word Siege board; longer source entries remain in the database for server-side modes and future game surfaces.

Client and server normalization both use Unicode NFC canonicalization plus language-aware case folding. A persisted mobile snapshot is an offline continuity cache only: when network access is available the app refreshes it from the authoritative backend so existing installations receive dictionary corrections and expansions.

### Turkish (`tr`)

Live source (verified in `public.dictionary_words`, 2026-10-04): `source_id = tdk-gts-autocomplete`, version "TDK GTS official 2026-09-16", the headword list of the Türk Dil Kurumu Güncel Türkçe Sözlük (`https://eski.sozluk.gov.tr/autocomplete.json`). 61,742 active rows; 60,643 of them are 2–15 letters and game-allowed, and the client snapshot must apply the length filter. Both v68 and v69 APKs bundle 61,742 lines in `assets/dictionary/tr.txt`, including 1,099 longer than 15 letters. The v69 raw file SHA-256 is `faae6d1f5ea56f51f28d8b88acb322eea83855b842402cda6f39132e1cb5b7af`. Counts alone do not prove identity with the live source or redistribution permission. 44 foreign entries that TDK lists without a Turkish spelling (e.g. `marketing`, `deadline`) are kept but not game-allowed. Proper nouns are not part of the headword list; a name that is also a meaningful TDK word (e.g. `deniz`, `çiçek`, `umut`) is valid as that word. Redistribution rights for the TDK list are not asserted by this repository. **Release gate:** do not distribute a new production APK with this corpus until permission or a legally cleared replacement has been verified. The existing live dictionary and player records are left unchanged while the candidate is reviewed.

### Independently sourced Turkish replacement review

`python scripts/audit_dictionary_candidate.py candidate.txt candidate-manifest.json --required reviewed-words.txt` audits a standalone word list without writing app assets or touching the live database. The manifest must include `source_url`, `source_revision`, `license`, `license_url`, `attribution`, and the raw UTF-8 file SHA-256 (`sha256`). This tool checks normalized spelling shape, duplicates, coverage of the independent must-accept sample and deterministic checksums. It **cannot** verify legal ownership, whether a candidate includes names or inappropriate forms, or whether the source grants every necessary right. It always reports activation as prohibited until independent review.

Potential source: [Starlang Turkish WordNet-CPP](https://github.com/StarlangSoftware/TurkishWordNet-CPP/tree/aa2fdf65803fcf1eaf55a895f6e7d5108a20538a) declares CC BY-SA 4.0 for data, but its README also describes derivation from TDK. Do not assume the declaration clears underlying rights. A spellchecker corpus is likewise not automatically a game dictionary. Source provenance, permitted reuse, attribution, proper-name filtering, sample coverage, AI/client/server parity, staged migration and rollback must all be verified before activation. Neither the live list nor the bundled corpus is modified by the audit.

### Turkish Wiktionary candidate audit

An independent candidate is now prepared from [Turkish Wiktionary raw Wiktextract data](https://kaikki.org/trwiktionary/rawdata.html). Kaikki identifies the source as Wiktionary text under CC BY-SA/GFDL; the [Wikimedia reuse guidance](https://foundation.wikimedia.org/wiki/Legal:Wikimedia_Developer_App_Guidelines/en) requires attribution, clear indication of modifications and compatible redistribution. The staging workflow checks the published dump/extraction dates, computes the source SHA-256, filters explicit Turkish lexical entries with independent senses, rejects proper-name POS and abbreviation/form tags, and creates per-page attribution. It uploads only a coverage/provenance report; the candidate is not activated or published as a game asset. A verified licence/provenance review, proper-name/manual lexical quality checks, definitions and client/server/AI parity are still required. No claim is made that every entry is trustworthy merely because a source is openly licensed. Initial audit run 52114456155 found 118,546 normalized entries, with all 84 independently selected smoke words present. The exact archive digest was `853023b51d546005fa23ea2d09d28aa6eede4d6e6fca8452734a3ac546faa26f`; the next audit pins it and inspects names and common inflected forms. The report remains non-activating. Run 52124228725 added a targeted free-text grammatical-form filter; all 84 smoke entries remained and none of the 21 review examples remained accepted. The next audit compares only aggregate word retention and length distribution against the existing game corpus and expands the review sample. Reduced corpus size is not by itself evidence of improved quality; losses need careful review before activation.

### English (`en`)

Live source: `source_id = scowl-esdb-en-us`, version "SCOWL/ESDB 2026.02.25", the American English list of SCOWL (Spell Checker Oriented Word Lists) and the English Speller Database (`en-wl/wordlist-diff`, commit `71d7dd07676edb60ade43552e10b41314b7e9287`), under the SCOWL / ESDB source licences. 79,063 game-allowed rows, matching the bundled `en.txt`. English has no single official language academy comparable to TDK, so this open spelling standard is used.

The project does not claim that any finite corpus contains every word that can exist in Turkish or English. The production goal is a broad, licensed, normalized canonical corpus with deterministic validation, offline snapshot support and explicit provenance.

## Purchased 2D Avatar Frame package

Source archive supplied by the project owner: `2D Avatar Frame (1).zip`. The original archive is treated as the authoritative source for these app assets. Integration uses the original PNG payloads, not older damaged staging copies.

Integrated permanent variants:

- `frame_asset_red` / Red
- `frame_asset_green` / Green
- `frame_asset_mint` / Mint
- `frame_asset_purple` / Purple
- `frame_asset_gold` / Gold

Non-retail variants retained by stable ID:

- `frame_asset_gold_crown` / Gold Crown — progression/league reward
- `frame_asset_christmas` / Christmas — seasonal/event
- `frame_asset_halloween` / Halloween — seasonal/event

Gold Crown and seasonal variants are not automatically activated for normal shop sale. Existing ownership/equipped records are preserved. Asset integrity is enforced in CI with exact SHA-256 checks against the project owner's source archive.

No marketplace license terms are invented in this repository document. The project owner is responsible for retaining the original purchase/license record for due diligence and future transfer.

### Second independent Wiktionary edition review (2026-12-27)

The raw English Wiktionary extraction (not the post-processed dataset with merged external sources) was inspected using its Turkish language entries and independently filtered lexical senses. The dated source is the 2026-10-01 English dump, extracted 2026-10-30 (Wiktextract 19f9a30 / 6f96ddf), SHA-256 `5ff2c072f8099f2d2ce484bd6957bf179f046d2ad37bc36555edf8bb84cb5291`. Source: <https://kaikki.org/dictionary/rawdata.html>. Both Wiktionary candidate editions are attributed separately (CC BY-SA 4.0); the audit emits source manifests and review entries, not a production dictionary.

CI run 52131501497: 57,769 distinct candidate headwords across the two editions, 2,645 additional from English Wiktionary, 45,090 of the old 60,643 candidate-normalized entries retained (74.35%); all 84 independent basic smoke words present. This still leaves 15,553 old entries unmatched; some are legitimate Turkish words. Four name-like homonyms remain candidates for review; uppercase mislabeled name senses are excluded. The combined candidate is **not ready to activate** until source attribution, lexical coverage, and proper-name/inflection review are complete. No active player dictionary was changed.

Other advertised open lexical resources also need provenance review. In particular, the KeNet/BalkaNet literature describes dependence on TDK dictionary material: <https://link.springer.com/article/10.1007/s10579-022-09605-4>. A data-license label alone does not settle third-party source rights. Do not silently import or redistribute these datasets as a way to replace the old corpus.


### 28 December 2026 — source rights recheck

The Turkish Language Association's own [FAQ on its database](https://tdk.gov.tr/icerik/sikca-sorulan-sorular/turkce-sozlukun-veri-tabanini-talep-edildiginde-paylasiyor-musunuz-2/) states it does not share its online work databases for copyright reasons. Public autocomplete availability is **not evidence of redistribution permission**. Preserve historical records; do not assert clearance for an APK containing the original corpus. The [Zemberek NLP Apache license](https://github.com/ahmetaa/zemberek-nlp/blob/master/LICENSE) covers its distributed project, but individual lexicon provenance and game-specific headword filtering still need examination before adopting lexical data. Corpus-derived spelling lists may include names, conjugations, typographical errors and inappropriate entries; they are not automatically an appropriate official game lexicon. Continue with independently attributed Wiktionary candidates; do not replace the live dictionary until the parity/coverage gate is met.

### 28 Aralık — oyun kapsamı ve kontrollü sözlük incelemesi

[CI 52297920155](https://github.com/makalega68-source/son-harf/actions/runs/52297920155) geçti: 57.769 aday, 72.681 kaynak sayfası atıf kaydı, 326 özgün editör temel kelimesinin tamamı bulundu. Eski listenin 15.553 kelimesinin halen karşılığı yok. Atıf paketi inceleme içindir. İngilizce Wiktionary'de açıkça şahıs/iyelik/çekim tanımlayan iki örnek ve Türkçe edisyonda doğrulanmamış nadir bir özel ad eşseslisi tespit edildi. Sonraki filtre açık çekim glosslarını reddeder ve bu eşsesliyi bağımsız editör incelemesine kadar bekletir; yaygın gerçek eşsesliler (örn. veli ve murat) korunur.
[TDD Hunspell](https://github.com/tdd-ai/hunspell-tr) MPL-2.0 ilan etse de veri kaynağını metin derlemleri ve sözlükler olarak tarif ediyor; kaynağa ilişkin hak zinciri ve oyun kabul kuralları doğrulanmadan eklenmez. Canlı liste ve APK asseti değişmedi. Kullanım hakkı/lexical review ve client/server/AI parity kapıları hâlâ açık.

[CI 52299721257](https://github.com/makalega68-source/son-harf/actions/runs/52299721257) strict recheck: 57,180 reviewed candidate entries, all 326 independently selected common words present, zero known name-only hits; the four name-like forms have independent common-word senses and remain marked for editorial review. 45,089 of 60,643 prior entries retained, leaving 15,554 unrepresented. Sixteen seven-letter ranked witness sets remain eligible, above the eight required by stage 3. The old-word gap is concentrated in longer forms and includes valid derived vocabulary, not merely typos. A new isolated potential-verb review uses original, conservative -(y)Abil grammar generation from attributed verb lemmas, without feeding the old dictionary into word generation; the Cambridge University Press [grammar overview](https://doi.org/10.1017/CBO9780511667077.030) describes this productive suffix. The generated forms are separate, non-activating review candidates, not asserted to be independent dictionary headwords. No corpus is silently swapped.


[CI 52302130437](https://github.com/makalega68-source/son-harf/actions/runs/52302130437) conservative potential-verb audit: 6,765 source-attributed verb lemmas, 9,461 additional grammar-generated candidates, 47,727 prior entries would be retained if every generated form were approved (2,638 additional coverage). These are review-only. Separately, the Apache-2.0 [Google Research Turkish Morphology lexicon](https://github.com/google-research/turkish-morphology/tree/83d4b967dc09ff947d15a4b20a81dd328c2c4f81), described in [Ozturel, Kayadelen and Demirsahin 2019](https://aclanthology.org/W19-3110/), was examined via its manually annotated root tables. The preliminary shape/POS/infinitive filter produced 24,979 roots, of which 3,684 are outside the strict Wiktionary union; 852 additional legacy entries match. This is not a completed lexical/provenance review; do not activate or include this pack. None of these experiments authorizes redistribution of the prior TDK-derived asset.


### On-demand word learning definitions

The definition dialog keeps the independently authored offline learning notes, adds a bounded read-only Wiktionary lookup in both Turkish and English, and no longer requests the TDK JSON meaning endpoint. Only the selected word is sent to the public API when the user opens a definition; no account or match identifier is sent. Exact lowercase headword and requested-language lexical heading are required, and examples/quotations/opaque templates/other languages/proper-name headings are skipped. Up to six plain text senses are displayed with revision-level contributor/source links and the CC BY-SA 4.0 link. This is a conservative reader, not a full Wiktionary parser or a new word validity engine; when no usable simple definition is available the user can open the public source page. See <https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use> and <https://www.mediawiki.org/wiki/API:Parsing_wikitext>. No persistent third-party definition cache, no canonical corpus replacement, no ranking effect. Unit and Android/live API acceptance are separate gates.

### 28 Aralık — çalışma motorları ve sunucu geçiş hazırlığı

[CI 52352277326](https://github.com/makalega68-source/son-harf/actions/runs/52352277326) geçti: strict 57.180 kelimelik kaynaklı aday gerçek Kotlin Atölye AI motorunda 10 ayrı 7-harf seti/üç zorluk seviyesi ve gerçek Kuşatma antrenman hamleleriyle çalıştırıldı. Bu bir production cutover değildir. Canlı sözlük kaynak kimliği hâlâ TDK/SCOWL olarak sabitlenmiştir. `scripts/audit_dictionary_server_candidate.py` ayrı PostgreSQL CI içinde önce mevcut source pin'in Wiktionary adayını reddetmesini doğrular; yalnız o izole test içinde açıkça review-only source kimliğine dönüştürülen gerçek v5 SQL validator ve aday seçim fonksiyonlarıyla candidate/snapshot/word-validation ve harf/AI seçim eşitliğini test eder. Bu çalışma canlı source pin'i değiştirmez, yeni sözlük etkinleştirmez veya lisans onayı iddia etmez.

Unicode normalleştirme canlı parity düzeltmesi [52355447661](https://github.com/makalega68-source/son-harf/actions/runs/52355447661) ile ayrı olarak onaylandı. 61.742 Türkçe ve 79.063 İngilizce mevcut etkin oyun girdisinin normalleşmiş yazımı değişmedi. NFC, Türkçe büyük/küçük harf, görünmez UTF-8 biçim işaretleri ve boşluk davranışları Android ile hizalandı; sözlük kaynak/kelime seti aynen kaldı.

Yeni incelenen [Turkish NLP Suite morphology lexicon](https://github.com/turkish-nlp-suite/turkish-morph-lexicon/tree/680cbe5b56ba98c875408d8af4214c056b567297) MIT ilan ediyor ve POS listelerini ayırıyor, ancak README'nin kök verisi için ayrıntılı kaynak zinciri/satır kaynakları bulunmuyor. [TRmorph'un eski sürümü](https://coltekin.net/cagri/trmorph-old/index.php) açıkça Zemberek sözcük listesini temel alıyor. İkisi de bu nedenle kaynak zinciri doğrulanmadan üretim adayına eklenmedi.
