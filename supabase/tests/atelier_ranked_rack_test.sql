DO $test$
DECLARE plan jsonb:='[{"rack":"kalemir","short":3,"long":5,"letter":"k"},{"rack":"kitapçı","short":3,"long":5,"letter":"k"}]'; r jsonb; a jsonb; b jsonb; l text;
BEGIN
 r:=private.atelier_ranked_replay_v1('tr',plan,array['kalem','ELA','kitap','kat']);
 IF r<>'{"score":460,"words":4,"tasks":6,"stage":1,"mask":7}'::jsonb THEN RAISE EXCEPTION 'score/task replay mismatch: %',r; END IF;
 r:=private.atelier_ranked_replay_v1('tr',plan,array['kalem']);
 IF r<>'{"score":150,"words":1,"tasks":2,"stage":0,"mask":6}'::jsonb THEN RAISE EXCEPTION 'partial proof mismatch: %',r; END IF;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr',plan,array['masa']); RAISE EXCEPTION 'rack bypass'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'ranked_rack_mismatch' THEN RAISE; END IF; END;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr',plan,array['kellik']); RAISE EXCEPTION 'multiplicity bypass'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'ranked_rack_mismatch' THEN RAISE; END IF; END;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr',plan,array['kalem','KALEM']); RAISE EXCEPTION 'duplicate bypass'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_ranked_transcript' THEN RAISE; END IF; END;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr',plan,array['xyz']); RAISE EXCEPTION 'dictionary bypass'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_ranked_transcript' THEN RAISE; END IF; END;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr',plan,array['kat']); RAISE EXCEPTION 'stage bypass'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'ranked_rack_mismatch' THEN RAISE; END IF; END;
 BEGIN PERFORM private.atelier_ranked_replay_v1('tr','[{"rack":"kalemir","short":1,"long":5,"letter":"k"}]'::jsonb,array[]::text[]); RAISE EXCEPTION 'bad plan accepted'; EXCEPTION WHEN OTHERS THEN IF SQLERRM<>'invalid_ranked_plan' THEN RAISE; END IF; END;
 FOREACH l IN ARRAY ARRAY['tr','en'] LOOP
  a:=private.atelier_ranked_rack_plan_v1(l,'2026-12-28',12);
  b:=private.atelier_ranked_rack_plan_v1(l,'2026-12-28',12);
  IF a<>b OR jsonb_array_length(a)<>12 OR EXISTS(SELECT 1 FROM jsonb_array_elements(a) x WHERE x ? 'shortword' OR x ? 'longword' OR char_length(x->>'rack')<>7) THEN RAISE EXCEPTION 'unstable or leaking plan'; END IF;
  IF a=private.atelier_ranked_rack_plan_v1(l,'2026-12-29',12) THEN RAISE EXCEPTION 'day variation missing'; END IF;
 END LOOP;
 IF has_function_privilege('anon','private.atelier_ranked_replay_v1(text,jsonb,text[])','execute') OR has_function_privilege('authenticated','private.atelier_ranked_replay_v1(text,jsonb,text[])','execute') OR has_function_privilege('authenticated','private.atelier_ranked_rack_plan_v1(text,text,integer)','execute') THEN RAISE EXCEPTION 'private verifier exposed'; END IF;
 RAISE NOTICE 'PASS: deterministic multilingual plan, no answers, rack multiplicity, stage order, exact tasks and score, dictionary, duplicate and private ACL';
END $test$;
