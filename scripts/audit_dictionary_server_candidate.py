"""Exercise the attributed dictionary candidate through actual SQL validators in disposable CI.

This generates SQL for an isolated PostgreSQL container only. The current production
source pin must reject the candidate. A second, explicitly test-only pin simulates
a future reviewed source cutover; no production file or database is written.
"""
import argparse
import re
from pathlib import Path

SOURCE_ID = "wiktionary-cc-by-sa-review-ci-only"
MIGRATIONS = Path("supabase/migrations")

def function(file, name):
    text = (MIGRATIONS / file).read_text(encoding="utf-8")
    match = re.search(r"create\s+or\s+replace\s+function\s+" + re.escape(name) +
                      r"\s*\([\s\S]*?\n\$\$;", text, re.IGNORECASE)
    if not match:
        raise ValueError("function not found: " + name)
    return match.group()

def make_sql(candidate):
    words = candidate.read_text(encoding="utf-8").splitlines()
    if len(words) < 50000 or len(words) != len(set(words)):
        raise ValueError("candidate size/duplicates")
    if not all(re.fullmatch(r"[abcçdefgğhıijklmnoöprsştuüvyz]{2,15}", w) for w in words):
        raise ValueError("noncanonical candidate shape")
    setup = """
BEGIN;
CREATE ROLE anon; CREATE ROLE authenticated; CREATE ROLE service_role;
CREATE SCHEMA auth; CREATE SCHEMA private;
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $$SELECT '00000000-0000-4000-8000-000000000001'::uuid$$;
CREATE TABLE public.dictionary_words (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, language text not null,
 normalized_word text not null, word text not null, source_id text not null,
 lexical_kind text not null default 'word', active boolean not null default true,
 game_allowed boolean not null default true, is_abbreviation boolean not null default false,
 is_proper_noun boolean not null default false, bot_eligible boolean not null default true,
 unique(language,normalized_word,source_id)
);
CREATE TEMP TABLE candidate(word text PRIMARY KEY);
COPY candidate(word) FROM STDIN;
"""
    setup += "\n".join(words) + "\n\\.\n"
    setup += f"""
INSERT INTO public.dictionary_words(language,normalized_word,word,source_id)
SELECT 'tr',word,word,'{SOURCE_ID}' FROM candidate;
-- Nonactive retired entry and independently licensed English fixture.
INSERT INTO public.dictionary_words(language,normalized_word,word,source_id,active)
VALUES('tr','qzzq','qzzq','retired-test-source',false),('en','ice','ice','scowl-esdb-en-us',true);
UPDATE public.dictionary_words SET bot_eligible=false WHERE language='tr' AND normalized_word='kalem';
ANALYZE public.dictionary_words;
"""
    normalize = (MIGRATIONS / "20261228182000_dictionary_nfc_parity_v1.sql").read_text(encoding="utf-8")
    fits = function("20260829_word_arena_v1.sql", "public.arena_word_fits_letters_v1")
    snapshot = function("20260908114500_dictionary_board_parity_and_default_theme.sql", "public.get_dictionary_snapshot_v3")
    validators = (MIGRATIONS / "20260913010300_enforce_master_dictionary_v5_validation.sql").read_text(encoding="utf-8")
    assert validators.count("'tdk-gts-autocomplete'") == 4
    probe = """
DO $test$
BEGIN
 IF coalesce((public.validate_game_word_v3('KALEM','tr')->>'valid')::boolean,false)
 OR coalesce((SELECT valid FROM private.validate_dictionary_word_v1('KALEM','tr')),false)
 THEN RAISE EXCEPTION 'existing production pin unexpectedly accepts candidate'; END IF;
 IF NOT (public.validate_game_word_v3('ICE','en')->>'valid')::boolean THEN
 RAISE EXCEPTION 'existing English source changed'; END IF;
END $test$;
"""
    adapted = validators.replace("'tdk-gts-autocomplete'", "'" + SOURCE_ID + "'")
    checks = r"""
DO $test$
DECLARE n bigint; found bigint; rack text;
BEGIN
 SELECT count(*) INTO n FROM candidate;
 SELECT count(*) INTO found FROM public.get_dictionary_snapshot_v3('tr') s CROSS JOIN LATERAL unnest(s.words) w;
 IF found<>n OR EXISTS(SELECT word FROM candidate EXCEPT SELECT unnest(words) FROM public.get_dictionary_snapshot_v3('tr'))
 THEN RAISE EXCEPTION 'candidate/snapshot mismatch %/%',found,n; END IF;
 IF EXISTS(SELECT 1 FROM candidate c WHERE c.word IS DISTINCT FROM public.normalize_game_word('tr',c.word))
 THEN RAISE EXCEPTION 'normalization would change candidate'; END IF;
 IF EXISTS(SELECT 1 FROM candidate c WHERE NOT (public.validate_game_word_v3(c.word,'tr')->>'valid')::boolean)
 THEN RAISE EXCEPTION 'public validator rejects candidate'; END IF;
 IF EXISTS(SELECT 1 FROM candidate c WHERE NOT coalesce((SELECT valid FROM private.validate_dictionary_word_v1(c.word,'tr')),false))
 THEN RAISE EXCEPTION 'private game validator rejects candidate'; END IF;
 IF NOT (public.validate_game_word_v3(U&'C\0327I\0307LEK','tr')->>'valid')::boolean
 OR (public.validate_game_word_v3('İCE','en')->>'valid')::boolean THEN RAISE EXCEPTION 'locale parity'; END IF;
 IF EXISTS(SELECT 1 FROM unnest(ARRAY['Ankara','İstanbul','qzzq','TBMM','evimde','KA LEM']) x
 WHERE (public.validate_game_word_v3(x,'tr')->>'valid')::boolean)
 THEN RAISE EXCEPTION 'name, abbreviation, inflection or invalid shape admitted'; END IF;
 FOR rack IN SELECT unnest(ARRAY['kalemir','sanatik','masakil','aeklmrs','aeklmtü']) LOOP
  SELECT count(*) INTO found FROM public.get_core_word_candidates_v1(rack,'tr',100);
  IF found<8 THEN RAISE EXCEPTION 'insufficient core candidates: % (%)',rack,found; END IF;
  IF EXISTS(SELECT 1 FROM public.get_core_word_candidates_v1(rack,'tr',100) x
   WHERE NOT public.arena_word_fits_letters_v1(x.normalized_word,rack)
   OR NOT EXISTS(SELECT 1 FROM candidate c WHERE c.word=x.normalized_word))
  THEN RAISE EXCEPTION 'core candidates/rack mismatch: %',rack; END IF;
  IF EXISTS(SELECT 1 FROM public.word_siege_bot_lexicon_v1(rack,'tr',900) w
   WHERE w='kalem' OR NOT EXISTS(SELECT 1 FROM candidate c WHERE c.word=w))
  THEN RAISE EXCEPTION 'bot eligibility or source mismatch: %',rack; END IF;
 END LOOP;
 IF NOT (public.validate_game_word_v3('ICE','en')->>'valid')::boolean THEN RAISE EXCEPTION 'English pin changed'; END IF;
 RAISE NOTICE 'Candidate/snapshot/public/private normalized parity: % words; rack and bot source checked; activation remains prohibited',n;
END $test$;
ROLLBACK;
"""
    return "\n".join((setup, normalize, fits, snapshot, validators, probe, adapted, checks))

if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("candidate", type=Path)
    p.add_argument("output", type=Path)
    args = p.parse_args()
    args.output.write_text(make_sql(args.candidate), encoding="utf-8")
