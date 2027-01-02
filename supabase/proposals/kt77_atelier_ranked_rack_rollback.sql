-- Optional rollback of plan generation only; existing saved cohort plans remain intact.
CREATE OR REPLACE FUNCTION private.atelier_ranked_rack_plan_v1(p_language text,p_seed text,p_count integer)
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE plan jsonb;
BEGIN
 IF p_language IS NULL OR p_language NOT IN ('tr','en') OR p_seed IS NULL OR char_length(p_seed) NOT BETWEEN 1 AND 100
 OR p_count IS NULL OR p_count NOT BETWEEN 1 AND 12 THEN RAISE EXCEPTION 'invalid_ranked_plan_request'; END IF;
 -- Original rack/task witness pairs, chosen for familiar vocabulary. The witness
 -- spellings never leave this private function. Each set has two distinct solutions.
 WITH bank(lang,rack,shortword,longword,letter) AS (VALUES
    ('tr','kalemir','ela','kalem','k'),
    ('tr','kitapçı','kat','kitap','k'),
    ('tr','meraklı','kar','merak','m'),
    ('tr','denizci','din','deniz','d'),
    ('tr','çalışan','çan','çalışan','ç'),
    ('tr','bahçeli','bal','bahçe','b'),
    ('tr','portakl','kap','toprak','t'),
    ('tr','oyuncak','kan','oyuncak','o'),
    ('tr','şehirli','şer','şehir','ş'),
    ('tr','karınca','arı','karınca','k'),
    ('tr','yazılım','yaz','yazılım','y'),
    ('tr','çiçekli','çil','çiçek','ç'),
    ('tr','mektuba','tam','mabet','m'),
    ('tr','cesaret','ter','cesaret','c'),
    ('tr','krallık','kıl','krallık','k'),
    ('tr','maharet','mat','maharet','m'),
    ('tr','anlatım','alt','anlatım','a'),
    ('tr','tiyatro','toy','tiyatro','t'),
    ('tr','özgürce','göz','özgür','ö'),
    ('tr','işçilik','kil','işçilik','i'),
    ('tr','tarifli','fil','tarif','t'),
    ('tr','oynamak','yak','oynamak','o'),
    ('tr','bilmece','bel','bilmece','b'),
    ('tr','mekanik','kim','mekanik','m'),
    ('tr','papatya','yat','papatya','p'),
    ('tr','lavanta','nal','lavanta','l'),
    ('tr','patates','pas','patates','p'),
    ('en','letters','let','letters','l'),
    ('en','gardenx','rag','garden','g'),
    ('en','reading','dig','reading','r'),
    ('en','playing','lap','playing','p'),
    ('en','painter','pin','painter','p'),
    ('en','players','pay','players','p'),
    ('en','teacher','tea','teacher','t'),
    ('en','mastery','mat','mastery','m'),
    ('en','stories','sit','stories','s'),
    ('en','flowers','low','flowers','f'),
    ('en','kingdom','dog','kingdom','k'),
    ('en','castles','cat','castles','c'),
    ('en','wording','win','wording','w'),
    ('en','journey','joy','journey','j'),
    ('en','planets','pen','planets','p'),
    ('en','harvest','hat','harvest','h'),
    ('en','capture','cap','capture','c'),
    ('en','working','row','working','w'),
    ('en','treason','art','treason','t'),
    ('en','learned','ear','learned','l'),
    ('en','notices','cot','notices','n'),
    ('en','climber','rim','climber','c'),
    ('en','carving','van','carving','c'),
    ('en','station','tin','station','s'),
    ('en','retains','ran','retains','r'),
    ('en','monster','son','monster','m'),
    ('en','creator','rat','creator','c'),
    ('en','scoring','gin','scoring','s'),
    ('en','partner','pet','partner','p'),
    ('en','crowned','cow','crowned','c'),
    ('en','library','bar','library','l'),
    ('en','respect','set','respect','r'),
    ('en','explore','lop','explore','e'),
    ('en','trainer','air','trainer','t'),
    ('en','rainbow','bow','rainbow','r'),
    ('en','pattern','pan','pattern','p'),
    ('en','weather','wet','weather','w'),
    ('en','melting','met','melting','m'),
    ('en','testing','get','testing','t'),
    ('en','marbles','arm','marbles','m'),
    ('en','crafted','red','crafted','c'),
    ('en','builder','bid','builder','b'),
    ('en','curious','sir','curious','c'),
    ('en','riddles','lid','riddles','r'),
    ('en','orchard','rod','orchard','o'),
    ('en','silence','ice','silence','s'),
    ('en','musical','sum','musical','m'),
    ('en','seekers','see','seekers','s'),
    ('en','sharpen','ash','sharpen','s'),
    ('en','forests','for','forests','f'),
    ('en','fortify','fit','fortify','f'),
    ('en','artwork','war','artwork','a'),
    ('en','quality','lay','quality','q')
 ), eligible AS (
   SELECT rack,shortword,longword,letter,md5(p_language||'|'||p_seed||'|'||rack) AS sort_key
   FROM bank WHERE lang=p_language AND private.word_siege_word_allowed_v1(shortword,p_language)
    AND private.word_siege_word_allowed_v1(longword,p_language)
    AND char_length(longword)>=CASE WHEN p_count>=8 THEN 7 WHEN p_count>=5 THEN 6 ELSE 5 END
   ORDER BY sort_key,rack LIMIT p_count
 ), shuffled AS (
   SELECT e.*,(SELECT string_agg(substr(e.rack,i,1),'' ORDER BY md5(p_seed||'|'||e.rack||'|'||i),i)
   FROM generate_series(1,7) AS g(i)) AS letters FROM eligible e
 )
 SELECT coalesce(jsonb_agg(jsonb_build_object('rack',CASE WHEN letters=rack THEN substr(letters,2)||substr(letters,1,1) ELSE letters END,
   'short',char_length(shortword),'long',char_length(longword),'letter',letter) ORDER BY sort_key,rack),'[]'::jsonb)
 INTO plan FROM shuffled;
 IF jsonb_array_length(plan)<>p_count THEN RAISE EXCEPTION 'ranked_plan_unavailable'; END IF;
 RETURN plan;
END $function$;
REVOKE ALL ON FUNCTION private.atelier_ranked_rack_plan_v1(text,text,integer) FROM PUBLIC,anon,authenticated;
