-- Keep the canonical corpus, scores and historical rows unchanged.
-- Match the Android SharedDictionaryService.normalize input cleanup for Turkish/English.
CREATE OR REPLACE FUNCTION public.normalize_game_word(p_language text,p_word text)
RETURNS text LANGUAGE plpgsql IMMUTABLE SET search_path TO 'pg_catalog','public','extensions' AS $$
DECLARE w text;
BEGIN
 w:=normalize(p_word,NFC);
 w:=translate(w,U&'\FEFF\200B\200C\200D','');
 w:=translate(w,U&'\00A0\000D\000A\0009','    ');
 w:=btrim(w,U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\00A0\1680\2000\2001\2002\2003\2004\2005\2006\2007\2008\2009\200A\2028\2029\202F\205F\3000');
 w:=normalize(w,NFC);
 IF p_language='tr' THEN
  w:=translate(w,'IİÇĞÖŞÜÂÎÛ','ıiçğöşüâîû');
  w:=translate(lower(w),'âîû','aiu');
 ELSE
  -- Java/Android English casing retains the combining dot in capital dotted I.
  w:=lower(replace(w,'İ',U&'i\0307'));
 END IF;
 RETURN normalize(w,NFC);
END $$;
