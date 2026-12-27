-- Score arithmetic follows the actual engine: 10 per letter, 50 per completed task,
-- combo increments 10/20/30 (cap 30). This is a transcript bound, not proof of rack history.
CREATE OR REPLACE FUNCTION private.atelier_combo_ceiling_v1(p_words integer)
RETURNS integer LANGUAGE sql IMMUTABLE SET search_path TO ''
AS $$ SELECT CASE WHEN p_words>=2 THEN 10 ELSE 0 END
    + CASE WHEN p_words>=3 THEN 20 ELSE 0 END + 30*greatest(0,p_words-3) $$;
REVOKE ALL ON FUNCTION private.atelier_combo_ceiling_v1(integer) FROM PUBLIC,anon,authenticated;

CREATE OR REPLACE FUNCTION public.finish_atelier_tournament_v1(p_event timestamp with time zone, p_stage integer, p_score integer, p_words integer, p_tasks integer, p_transcript text[])
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  r public.atelier_tournament_runs%rowtype;
  secs integer;
  max_tasks integer;
  m integer;
  x integer;
  base_points integer;
  canonical_words text[];
begin
  if u is null then raise exception 'unauthorized'; end if;
  select * into r from public.atelier_tournament_runs
  where user_id = u and event_start = p_event and stage = p_stage for update;
  if not found then raise exception 'no_open_run'; end if;
  if r.finished_at is not null then return jsonb_build_object('xp', r.xp, 'score', r.score, 'already_saved', true); end if;
  secs := case p_stage when 1 then 60 when 2 then 120 else 180 end;
  max_tasks := case p_stage when 1 then 6 when 2 then 15 else 24 end;
  if p_score is null or p_words is null or p_tasks is null
    or p_score < 0 or p_score > secs / 60 * 6000
    or p_words < 0 or p_words > secs / 60 * 100
    or p_tasks < 0 or p_tasks > max_tasks
    or p_tasks > p_words * 3 or p_score > p_words * 130 + p_tasks * 50
  then raise exception 'implausible_score'; end if;
  if p_transcript is null or cardinality(p_transcript) <> p_words then raise exception 'invalid_transcript'; end if;
  select coalesce(array_agg(public.normalize_game_word(r.language, word) order by ord),array[]::text[])
  into canonical_words from unnest(p_transcript) with ordinality as t(word,ord);
  if (select count(distinct word) from unnest(canonical_words) word) <> p_words
    or exists(select 1 from unnest(canonical_words) word
      where word is null or length(word) not between 3 and 7
        or not private.word_siege_word_allowed_v1(word,r.language))
  then raise exception 'invalid_transcript'; end if;
  select coalesce(sum(length(word)*10),0)+p_tasks*50 into base_points from unnest(canonical_words) word;
  if p_score<base_points or p_score>base_points+private.atelier_combo_ceiling_v1(p_words)
  then raise exception 'implausible_score'; end if;
  if now() < r.started_at + make_interval(secs => secs - 2) then raise exception 'round_not_finished'; end if;
  if now() > private.atelier_stage_end(p_event, p_stage) + interval '15 seconds' then raise exception 'stage_expired'; end if;
  m := case when private.throne_hour_active(p_event) then 200 else 150 end;
  x := least(120, 35 + p_score / (secs / 60 * 20)) * m / 100;
  update public.atelier_tournament_runs
  set finished_at = now(), score = p_score, words = p_words, tasks = p_tasks, xp = x
  where user_id = u and event_start = p_event and stage = p_stage;
  perform private.throne_award_xp(u, 'atelier_tournament', p_event::text || ':' || p_stage, 'atelier', x, 1, 0, p_tasks);
  return jsonb_build_object('xp', x, 'score', p_score, 'already_saved', false);
end
$function$
;
CREATE OR REPLACE FUNCTION public.finish_atelier_daily_v2(p_language text, p_duration integer, p_score integer, p_words integer, p_tasks integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
 v_uid uuid:=auth.uid(); v_lang text:=case when p_language='en' then 'en' else 'tr' end;
 v_secs integer:=public.atelier_duration_v1(p_duration); v_day date:=public.atelier_today_v1();
 v_max_tasks integer:=case v_secs when 300 then 36 when 180 then 24 when 120 then 15 else 6 end;
 v_run public.atelier_daily_runs%rowtype; v_rank integer; v_total integer;
begin
 if v_uid is null then raise exception 'unauthorized'; end if;
 if p_score is null or p_words is null or p_tasks is null or p_score<0 or p_score>v_secs/60*6000
 or p_words<0 or p_words>v_secs/60*100 or p_tasks<0 or p_tasks>v_max_tasks
 or p_tasks>p_words*3 then raise exception 'implausible_score'; end if;
 -- Legacy daily clients do not send their words. Bound the score by the legal
 -- 3–7 letter range and exact maximum combo increments, without changing the API.
 if p_score < p_words*30+p_tasks*50
 or p_score > p_words*70+p_tasks*50+private.atelier_combo_ceiling_v1(p_words)
 then raise exception 'implausible_score'; end if;
 select * into v_run from public.atelier_daily_runs
 where user_id=v_uid and language=v_lang and duration_seconds=v_secs and day in(v_day,v_day-1)
 and finished_at is null and started_at>now()-interval '15 minutes'
 order by started_at desc limit 1 for update;
 if not found then raise exception 'no_open_run'; end if;
 if v_run.started_at>now()-make_interval(secs=>v_secs-2) then raise exception 'round_not_finished'; end if;
 update public.atelier_daily_runs set score=p_score,words=p_words,tasks=p_tasks,finished_at=now()
 where user_id=v_uid and language=v_lang and duration_seconds=v_secs and day=v_run.day;
 select count(*)+1 into v_rank from public.atelier_daily_runs where language=v_lang and day=v_run.day and duration_seconds=v_secs and finished_at is not null and score>p_score;
 select count(*) into v_total from public.atelier_daily_runs where language=v_lang and day=v_run.day and duration_seconds=v_secs and finished_at is not null;
 return jsonb_build_object('rank',v_rank,'total',v_total,'score',p_score);
end $function$
;
