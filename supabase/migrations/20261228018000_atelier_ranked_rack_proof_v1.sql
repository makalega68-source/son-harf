-- Private ranked proof primitives. No public endpoint, no player data changes.
-- Live ranked entry points must store the server-generated plan before accepting a transcript.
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

CREATE OR REPLACE FUNCTION private.atelier_ranked_replay_v1(p_language text,p_plan jsonb,p_transcript text[])
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE stage integer:=0; mask integer:=0; completed integer:=0; score integer:=0;
 task jsonb; raw text; word text; rack text; letter text; short_len integer; long_len integer;
 seen text[]:=array[]::text[]; remainder text; ch text; idx integer; pos integer; added integer;
BEGIN
 IF p_language IS NULL OR p_language NOT IN ('tr','en') OR p_plan IS NULL OR jsonb_typeof(p_plan)<>'array'
 OR p_transcript IS NULL OR cardinality(p_transcript)>500 THEN RAISE EXCEPTION 'invalid_ranked_transcript'; END IF;
 IF jsonb_array_length(p_plan) NOT BETWEEN 1 AND 12 THEN RAISE EXCEPTION 'invalid_ranked_plan'; END IF;
 FOR task IN SELECT value FROM jsonb_array_elements(p_plan) LOOP
  rack:=task->>'rack';letter:=task->>'letter';short_len:=(task->>'short')::int;long_len:=(task->>'long')::int;
  IF rack IS NULL OR char_length(rack)<>7 OR rack !~ (CASE p_language WHEN 'tr' THEN '^[abcçdefgğhıijklmnoöprsştuüvyz]+$' ELSE '^[a-z]+$' END)
  OR letter IS NULL OR char_length(letter)<>1 OR strpos(rack,letter)=0
  OR short_len IS NULL OR short_len NOT BETWEEN 3 AND 4 OR long_len IS NULL OR long_len NOT BETWEEN 5 AND 7
  THEN RAISE EXCEPTION 'invalid_ranked_plan'; END IF;
 END LOOP;
 FOREACH raw IN ARRAY p_transcript LOOP
  word:=public.normalize_game_word(p_language,raw);
  IF word IS NULL OR char_length(word) NOT BETWEEN 3 AND 7 OR word=ANY(seen)
    OR private.word_siege_word_allowed_v1(word,p_language) IS NOT TRUE
  THEN RAISE EXCEPTION 'invalid_ranked_transcript'; END IF;
  task:=p_plan->stage; rack:=task->>'rack';remainder:=rack;
  FOR idx IN 1..char_length(word) LOOP
   ch:=substr(word,idx,1);pos:=strpos(remainder,ch);
   IF pos=0 THEN RAISE EXCEPTION 'ranked_rack_mismatch'; END IF;
   remainder:=substr(remainder,1,pos-1)||substr(remainder,pos+1);
  END LOOP;
  added:=0;
  IF (mask & 1)=0 AND char_length(word)=(task->>'short')::int THEN mask:=mask|1;added:=added+1; END IF;
  IF (mask & 2)=0 AND strpos(word,task->>'letter')>0 THEN mask:=mask|2;added:=added+1; END IF;
  IF (mask & 4)=0 AND char_length(word)=(task->>'long')::int THEN mask:=mask|4;added:=added+1; END IF;
  score:=score+char_length(word)*10+added*50;completed:=completed+added;seen:=array_append(seen,word);
  IF mask=7 AND stage+1<jsonb_array_length(p_plan) THEN stage:=stage+1;mask:=0; END IF;
 END LOOP;
 RETURN jsonb_build_object('score',score,'words',cardinality(seen),'tasks',completed,'stage',stage,'mask',mask);
END $function$;
REVOKE ALL ON FUNCTION private.atelier_ranked_replay_v1(text,jsonb,text[]) FROM PUBLIC,anon,authenticated;
