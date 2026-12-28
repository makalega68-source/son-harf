-- Forward-only ranked tournament cohort. Existing runs/history/XP stay intact.
ALTER TABLE public.atelier_tournament_runs ADD COLUMN IF NOT EXISTS ranked_plan jsonb;
CREATE TABLE IF NOT EXISTS private.atelier_ranked_event_plans (
 event_start timestamptz NOT NULL,stage integer NOT NULL CHECK(stage BETWEEN 1 AND 3),
 language text NOT NULL CHECK(language IN ('tr','en')),plan jsonb NOT NULL,
 PRIMARY KEY(event_start,stage,language)
);
ALTER TABLE private.atelier_ranked_event_plans ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON private.atelier_ranked_event_plans FROM PUBLIC,anon,authenticated;

-- Old applications retain their own cohort and existing awards. They cannot finish
-- ranked runs through v1 or cross proof versions mid-event.
CREATE OR REPLACE FUNCTION public.start_atelier_tournament_v1(p_language text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  e timestamptz := private.atelier_event_start(now());
  s integer := private.atelier_stage_at(e, now());
  secs integer;
  lang text := case when p_language = 'en' then 'en' else 'tr' end;
  n integer;
begin
  if u is null then raise exception 'unauthorized'; end if;
  if s > 3 then raise exception 'tournament_closed'; end if;
  secs := case s when 1 then 60 when 2 then 120 else 180 end;
  if now() + make_interval(secs => secs + 5) > private.atelier_stage_end(e, s) then raise exception 'stage_entry_closed'; end if;
  if s > 1 and not exists (
    select 1 from public.atelier_tournament_runs
    where user_id = u and event_start = e and stage = s - 1 and finished_at is not null and language = lang and ranked_plan is null
  ) then raise exception 'previous_stage_required'; end if;
  insert into public.atelier_tournament_runs(user_id, event_start, language, stage)
  values (u, e, lang, s) on conflict do nothing;
  get diagnostics n = row_count;
  if n = 0 then raise exception 'stage_already_started'; end if;
  return jsonb_build_object(
    'event_start', e, 'stage', s, 'seconds', secs, 'seed_key', e::text || ':' || s || ':' || lang,
    'multiplier', case when private.throne_hour_active(e) then 2.0 else 1.5 end);
end
$function$;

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
  if r.ranked_plan is not null then raise exception 'proof_required'; end if;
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
$function$;

CREATE OR REPLACE FUNCTION public.get_atelier_tournament_v1()
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  e timestamptz := private.atelier_event_start(now());
  s integer := private.atelier_stage_at(e, now());
  rows jsonb;
  winners jsonb;
  previous timestamptz;
begin
  if u is null then raise exception 'unauthorized'; end if;
  select jsonb_agg(to_jsonb(t)) into rows from (
    select row_number() over(order by count(*) desc, sum(r.score) desc, max(r.finished_at), user_id)::int rank,
      user_id, coalesce(max(p.display_name), 'Oyuncu') name, sum(r.score)::int score, count(*)::int stages
    from public.atelier_tournament_runs r join public.profiles p on p.id = r.user_id
    where event_start = e and r.finished_at is not null and r.ranked_plan is null
    group by user_id order by count(*) desc, sum(r.score) desc, max(r.finished_at), user_id limit 50
  ) t;
  select max(event_start) into previous from public.atelier_tournament_runs
  where ranked_plan is null and private.atelier_stage_end(event_start, 3) + interval '15 seconds' <= now() and finished_at is not null;
  select jsonb_agg(to_jsonb(t)) into winners from (
    select row_number() over(order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id)::int rank,
      coalesce(p.display_name, 'Oyuncu') name, sum(r.score)::int score, count(*)::int stages
    from public.atelier_tournament_runs r join public.profiles p on p.id = r.user_id
    where r.event_start = previous and r.finished_at is not null and r.ranked_plan is null
    group by r.user_id, p.display_name
    order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id limit 3
  ) t;
  return jsonb_build_object(
    'server_time', now(), 'event_start', e, 'next_start', private.atelier_event_next(now()), 'active', s <= 3,
    'stage', least(s, 3), 'stage_ends', private.atelier_stage_end(e, least(s, 3)),
    'multiplier', case when private.throne_hour_active(e) then 2.0 else 1.5 end,
    'rows', coalesce(rows, '[]'::jsonb), 'winners', coalesce(winners, '[]'::jsonb),
    'my_stages', coalesce((
      select jsonb_agg(jsonb_build_object('stage', stage, 'finished', finished_at is not null, 'xp', xp))
      from public.atelier_tournament_runs where event_start = e and user_id = u), '[]'::jsonb));
end
$function$;

CREATE OR REPLACE FUNCTION public.get_atelier_tournament_board_v1()
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  e timestamptz;
  rows jsonb;
  me jsonb;
  total integer;
begin
  if u is null then raise exception 'unauthorized'; end if;
  select max(event_start) into e from public.atelier_tournament_runs where finished_at is not null and ranked_plan is null;
  if e is null then
    return jsonb_build_object('server_time', now(), 'event_start', null, 'live', false,
      'next_start', private.atelier_event_next(now()), 'rows', '[]'::jsonb, 'me', null, 'total', 0);
  end if;
  with ranked as (
    select row_number() over (order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id)::int as rank,
           r.user_id, coalesce(max(p.display_name), 'Oyuncu') as name,
           sum(r.score)::int as score, count(*)::int as stages
    from public.atelier_tournament_runs r
    join public.profiles p on p.id = r.user_id
    where r.event_start = e and r.finished_at is not null and r.ranked_plan is null
    group by r.user_id
  )
  select
    coalesce(jsonb_agg(jsonb_build_object('rank', rank, 'user_id', user_id, 'name', name, 'score', score,
      'stages', stages, 'me', user_id = u) order by rank) filter (where rank <= 100), '[]'::jsonb),
    (select jsonb_build_object('rank', x.rank, 'score', x.score, 'stages', x.stages) from ranked x where x.user_id = u),
    count(*)::int
  into rows, me, total
  from ranked;
  return jsonb_build_object('server_time', now(), 'event_start', e,
    'live', e = private.atelier_event_start(now()) and now() < e + interval '30 minutes',
    'next_start', private.atelier_event_next(now()), 'rows', rows, 'me', me, 'total', total);
end $function$;

CREATE OR REPLACE FUNCTION public.start_atelier_tournament_v2(p_language text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  e timestamptz := private.atelier_event_start(now());
  s integer := private.atelier_stage_at(e, now());
  secs integer;
  lang text := case when p_language = 'en' then 'en' else 'tr' end;
  n integer;
  plan jsonb;
  seed text;
begin
  if u is null then raise exception 'unauthorized'; end if;
  if s > 3 then raise exception 'tournament_closed'; end if;
  secs := case s when 1 then 60 when 2 then 120 else 180 end;
  if now() + make_interval(secs => secs + 5) > private.atelier_stage_end(e, s) then raise exception 'stage_entry_closed'; end if;
  if s > 1 and not exists (
    select 1 from public.atelier_tournament_runs
    where user_id = u and event_start = e and stage = s - 1 and finished_at is not null and language = lang and ranked_plan is not null
  ) then raise exception 'previous_stage_required'; end if;
  -- Cohort snapshot is private and immutable for all entrants in the same event/stage/language.
  seed := to_char(e AT TIME ZONE 'UTC','YYYYMMDDHH24MISS') || ':' || s || ':' || lang;
  select r.plan into plan from private.atelier_ranked_event_plans r where r.event_start=e and r.stage=s and r.language=lang;
  if not found then
    insert into private.atelier_ranked_event_plans(event_start,stage,language,plan)
    values(e,s,lang,private.atelier_ranked_rack_plan_v1(lang,seed,case s when 1 then 2 when 2 then 5 else 8 end))
    on conflict do nothing;
    select r.plan into strict plan from private.atelier_ranked_event_plans r where r.event_start=e and r.stage=s and r.language=lang;
  end if;
  insert into public.atelier_tournament_runs(user_id, event_start, language, stage,ranked_plan)
  values (u, e, lang, s,plan) on conflict do nothing;
  get diagnostics n = row_count;
  if n = 0 then raise exception 'stage_already_started'; end if;
  return jsonb_build_object(
    'event_start', e, 'stage', s, 'seconds', secs, 'seed_key', seed, 'ranked_plan', plan,
    'multiplier', case when private.throne_hour_active(e) then 2.0 else 1.5 end);
end
$function$;

CREATE OR REPLACE FUNCTION public.finish_atelier_tournament_v2(p_event timestamptz,p_stage integer,p_score integer,p_tasks integer,p_transcript text[])
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE u uuid:=auth.uid();r public.atelier_tournament_runs%rowtype;secs integer;replay jsonb;
 points integer; task_count integer; word_count integer; x integer; m integer;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 SELECT * INTO r FROM public.atelier_tournament_runs WHERE user_id=u AND event_start=p_event AND stage=p_stage FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'no_open_run'; END IF;
 IF r.ranked_plan IS NULL THEN RAISE EXCEPTION 'proof_required'; END IF;
 IF r.finished_at IS NOT NULL THEN RETURN jsonb_build_object('xp',r.xp,'score',r.score,'already_saved',true); END IF;
 secs:=CASE p_stage WHEN 1 THEN 60 WHEN 2 THEN 120 WHEN 3 THEN 180 ELSE NULL END;
 IF secs IS NULL OR p_transcript IS NULL OR cardinality(p_transcript)>secs/60*100 THEN RAISE EXCEPTION 'invalid_ranked_transcript'; END IF;
 IF now()<r.started_at+make_interval(secs=>secs-2) THEN RAISE EXCEPTION 'round_not_finished'; END IF;
 IF now()>private.atelier_stage_end(p_event,p_stage)+interval '15 seconds' THEN RAISE EXCEPTION 'stage_expired'; END IF;
 replay:=private.atelier_ranked_replay_v1(r.language,r.ranked_plan,p_transcript);
 points:=(replay->>'score')::int; task_count:=(replay->>'tasks')::int; word_count:=(replay->>'words')::int;
 -- The client score is only a consistency assertion; the persisted award comes from replay.
 IF p_score IS DISTINCT FROM points OR p_tasks IS DISTINCT FROM task_count THEN RAISE EXCEPTION 'ranked_score_mismatch'; END IF;
 m:=CASE WHEN private.throne_hour_active(p_event) THEN 200 ELSE 150 END;
 x:=least(120,35+points/(secs/60*20))*m/100;
 UPDATE public.atelier_tournament_runs SET finished_at=now(),score=points,words=word_count,tasks=task_count,xp=x WHERE user_id=u AND event_start=p_event AND stage=p_stage;
 PERFORM private.throne_award_xp(u,'atelier_tournament',p_event::text||':'||p_stage,'atelier',x,1,0,task_count);
 RETURN jsonb_build_object('xp',x,'score',points,'already_saved',false);
END $function$;

CREATE OR REPLACE FUNCTION public.get_atelier_tournament_v2(p_language text)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  lang text := case when p_language='en' then 'en' else 'tr' end;
  e timestamptz := private.atelier_event_start(now());
  s integer := private.atelier_stage_at(e, now());
  rows jsonb;
  winners jsonb;
  previous timestamptz;
begin
  if u is null then raise exception 'unauthorized'; end if;
  select jsonb_agg(to_jsonb(t)) into rows from (
    select row_number() over(order by count(*) desc, sum(r.score) desc, max(r.finished_at), user_id)::int rank,
      user_id, coalesce(max(p.display_name), 'Oyuncu') name, sum(r.score)::int score, count(*)::int stages
    from public.atelier_tournament_runs r join public.profiles p on p.id = r.user_id
    where event_start = e and r.finished_at is not null and r.ranked_plan is not null and r.language=lang
    group by user_id order by count(*) desc, sum(r.score) desc, max(r.finished_at), user_id limit 50
  ) t;
  select max(event_start) into previous from public.atelier_tournament_runs
  where ranked_plan is not null and language=lang and private.atelier_stage_end(event_start, 3) + interval '15 seconds' <= now() and finished_at is not null;
  select jsonb_agg(to_jsonb(t)) into winners from (
    select row_number() over(order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id)::int rank,
      coalesce(p.display_name, 'Oyuncu') name, sum(r.score)::int score, count(*)::int stages
    from public.atelier_tournament_runs r join public.profiles p on p.id = r.user_id
    where r.event_start = previous and r.finished_at is not null and r.ranked_plan is not null and r.language=lang
    group by r.user_id, p.display_name
    order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id limit 3
  ) t;
  return jsonb_build_object(
    'server_time', now(), 'event_start', e, 'next_start', private.atelier_event_next(now()), 'active', s <= 3,
    'stage', least(s, 3), 'stage_ends', private.atelier_stage_end(e, least(s, 3)),
    'multiplier', case when private.throne_hour_active(e) then 2.0 else 1.5 end,
    'rows', coalesce(rows, '[]'::jsonb), 'winners', coalesce(winners, '[]'::jsonb),
    'my_stages', coalesce((
      select jsonb_agg(jsonb_build_object('stage', stage, 'finished', finished_at is not null, 'xp', xp))
      from public.atelier_tournament_runs where event_start = e and user_id = u), '[]'::jsonb));
end
$function$;

CREATE OR REPLACE FUNCTION public.get_atelier_tournament_board_v2(p_language text)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  u uuid := auth.uid();
  lang text := case when p_language='en' then 'en' else 'tr' end;
  e timestamptz;
  rows jsonb;
  me jsonb;
  total integer;
begin
  if u is null then raise exception 'unauthorized'; end if;
  select max(event_start) into e from public.atelier_tournament_runs where finished_at is not null and ranked_plan is not null and language=lang;
  if e is null then
    return jsonb_build_object('server_time', now(), 'event_start', null, 'live', false,
      'next_start', private.atelier_event_next(now()), 'rows', '[]'::jsonb, 'me', null, 'total', 0);
  end if;
  with ranked as (
    select row_number() over (order by count(*) desc, sum(r.score) desc, max(r.finished_at), r.user_id)::int as rank,
           r.user_id, coalesce(max(p.display_name), 'Oyuncu') as name,
           sum(r.score)::int as score, count(*)::int as stages
    from public.atelier_tournament_runs r
    join public.profiles p on p.id = r.user_id
    where r.event_start = e and r.finished_at is not null and r.ranked_plan is not null and r.language=lang
    group by r.user_id
  )
  select
    coalesce(jsonb_agg(jsonb_build_object('rank', rank, 'user_id', user_id, 'name', name, 'score', score,
      'stages', stages, 'me', user_id = u) order by rank) filter (where rank <= 100), '[]'::jsonb),
    (select jsonb_build_object('rank', x.rank, 'score', x.score, 'stages', x.stages) from ranked x where x.user_id = u),
    count(*)::int
  into rows, me, total
  from ranked;
  return jsonb_build_object('server_time', now(), 'event_start', e,
    'live', e = private.atelier_event_start(now()) and now() < e + interval '30 minutes',
    'next_start', private.atelier_event_next(now()), 'rows', rows, 'me', me, 'total', total);
end $function$;

-- Explicit execute ACLs on new client-facing RPCs.
REVOKE ALL ON FUNCTION public.start_atelier_tournament_v2(text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.start_atelier_tournament_v2(text) TO authenticated;
REVOKE ALL ON FUNCTION public.finish_atelier_tournament_v2(timestamptz,integer,integer,integer,text[]) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.finish_atelier_tournament_v2(timestamptz,integer,integer,integer,text[]) TO authenticated;
REVOKE ALL ON FUNCTION public.get_atelier_tournament_v2(text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.get_atelier_tournament_v2(text) TO authenticated;
REVOKE ALL ON FUNCTION public.get_atelier_tournament_board_v2(text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.get_atelier_tournament_board_v2(text) TO authenticated;
