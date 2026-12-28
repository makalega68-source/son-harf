-- Test actual production normalizer; no dictionary data is changed.
DO $test$
DECLARE a record; actual text;
BEGIN
 FOR a IN SELECT * FROM (VALUES
  ('tr',U&'I\0307NC\0327E','inçe'),
  ('tr',U&'C\0327AG\0306RI','çağrı'),
  ('tr','IŞIK','ışık'),
  ('tr',U&'I\200B\0307S\0327IK','işık'),
  ('tr','KALEM','kalem'),
  ('tr',U&'\00A0KALEM\00A0','kalem'),
  ('tr',U&'\FEFFKA\200BLEM\200D','kalem'),
  ('tr',U&'KA\0009LEM','ka lem'),
  ('tr',U&'\2003KALEM\3000','kalem'),
  ('tr','KÂR','kar'),
  ('tr',U&'KA\0302R','kar'),
  ('en',U&'\00A0ICE\000A','ice'),
  ('en','İCE',U&'i\0307ce'),
  ('en','ICE','ice'),
  ('en','CA-FE','ca-fe'),
  ('tr','QWERTY','qwerty'),
  ('tr',NULL,NULL)
 ) AS x(lang,input,expected) LOOP
  actual:=public.normalize_game_word(a.lang,a.input);
  IF actual IS DISTINCT FROM a.expected THEN RAISE EXCEPTION 'normalization %, expected %, got %',a.input,a.expected,actual; END IF;
  IF public.normalize_game_word(a.lang,actual) IS DISTINCT FROM actual THEN RAISE EXCEPTION 'not idempotent: %',actual; END IF;
 END LOOP;
END $test$;
SELECT 'NFC, Turkish casing, invisible-format cleanup, whitespace, accents, invalid-shape preservation and idempotence accepted' AS result;
