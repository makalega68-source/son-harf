-- New daily rounds require an authoritative word transcript. Legacy applications retain their
-- existing protected v2 protocol until a coordinated minimum-version change can be scheduled.
-- Rack history and task selection remain a distinct future proof: this migration verifies words,
-- exact letter-point floor, and combo ceiling; it does not claim complete anti-cheat.
begin;
alter table public.atelier_daily_runs add column if not exists proof_version integer not null default 2 check(proof_version in (2,3));
CREATE OR REPLACE FUNCTION public.start_atelier_daily_v3(p_language text, p_duration integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
 v_uid uuid:=auth.uid(); v_lang text:=case when p_language='en' then 'en' else 'tr' end;
 v_secs integer:=public.atelier_duration_v1(p_duration); v_day date:=public.atelier_today_v1();
 v_run public.atelier_daily_runs%rowtype;
begin
 if v_uid is null then raise exception 'unauthorized'; end if;
 insert into public.atelier_daily_runs(user_id,language,day,duration_seconds,proof_version)
 values(v_uid,v_lang,v_day,v_secs,3) on conflict(user_id,language,day,duration_seconds) do nothing;
 if found then return jsonb_build_object('started',true,'already_played',false,'day',v_day); end if;
 select * into v_run from public.atelier_daily_runs where user_id=v_uid and language=v_lang and day=v_day and duration_seconds=v_secs;
 return jsonb_build_object('started',false,'already_played',true,'day',v_day,'finished',v_run.finished_at is not null,'score',v_run.score);
end $function$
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
 if v_run.proof_version<>2 then raise exception 'proof_required'; end if;
 if v_run.started_at>now()-make_interval(secs=>v_secs-2) then raise exception 'round_not_finished'; end if;
 update public.atelier_daily_runs set score=p_score,words=p_words,tasks=p_tasks,finished_at=now()
 where user_id=v_uid and language=v_lang and duration_seconds=v_secs and day=v_run.day;
 select count(*)+1 into v_rank from public.atelier_daily_runs where language=v_lang and day=v_run.day and duration_seconds=v_secs and finished_at is not null and score>p_score;
 select count(*) into v_total from public.atelier_daily_runs where language=v_lang and day=v_run.day and duration_seconds=v_secs and finished_at is not null;
 return jsonb_build_object('rank',v_rank,'total',v_total,'score',p_score);
end $function$
;
create or replace function public.finish_atelier_daily_v3(p_language text,p_duration integer,p_day date,p_score integer,p_transcript text[],p_tasks integer)
returns jsonb language plpgsql security definer set search_path to '' as $$
declare
 v_uid uuid:=auth.uid(); v_lang text:=case when p_language='en' then 'en' else 'tr' end;
 v_secs integer:=public.atelier_duration_v1(p_duration);
 v_max_tasks integer:=case v_secs when 300 then 36 when 180 then 24 when 120 then 15 else 6 end;
 v_run public.atelier_daily_runs%rowtype; v_rank integer; v_total integer;
 v_words integer; v_points integer; canonical_words text[];
begin
 if v_uid is null then raise exception 'unauthorized'; end if;
 if p_day is null then raise exception 'no_open_run'; end if;
 select * into v_run from public.atelier_daily_runs
 where user_id=v_uid and language=v_lang and duration_seconds=v_secs and day=p_day for update;
 if not found then raise exception 'no_open_run'; end if;
 if v_run.proof_version<>3 then raise exception 'proof_required'; end if;
 if v_run.finished_at is null then
  if v_run.started_at<=now()-interval '15 minutes' then raise exception 'daily_expired'; end if;
  if v_run.started_at>now()-make_interval(secs=>v_secs-2) then raise exception 'round_not_finished'; end if;
  v_words:=cardinality(p_transcript);
  if p_score is null or p_tasks is null or p_score<0 or p_score>v_secs/60*6000
    or p_tasks<0 or p_tasks>v_max_tasks then raise exception 'implausible_score'; end if;
  if v_words is null or v_words>v_secs/60*100 then raise exception 'invalid_transcript'; end if;
  if p_tasks>v_words*3 then raise exception 'implausible_score'; end if;
  select coalesce(array_agg(public.normalize_game_word(v_lang, word) order by ord),array[]::text[])
   into canonical_words from unnest(p_transcript) with ordinality as t(word,ord);
  if (select count(distinct word) from unnest(canonical_words) word)<>v_words
    or exists(select 1 from unnest(canonical_words) word where word is null or length(word) not between 3 and 7
     or not private.word_siege_word_allowed_v1(word,v_lang))
  then raise exception 'invalid_transcript'; end if;
  select coalesce(sum(length(word)*10),0)+p_tasks*50 into v_points from unnest(canonical_words) word;
  if p_score<v_points or p_score>v_points+private.atelier_combo_ceiling_v1(v_words) then raise exception 'implausible_score'; end if;
  update public.atelier_daily_runs set score=p_score,words=v_words,tasks=p_tasks,finished_at=now()
   where user_id=v_uid and language=v_lang and duration_seconds=v_secs and day=p_day returning * into v_run;
 end if;
 -- Retrying the same saved day is idempotent, including after response loss.
 select count(*)+1 into v_rank from public.atelier_daily_runs where language=v_lang and day=p_day and duration_seconds=v_secs and finished_at is not null and score>v_run.score;
 select count(*) into v_total from public.atelier_daily_runs where language=v_lang and day=p_day and duration_seconds=v_secs and finished_at is not null;
 return jsonb_build_object('rank',v_rank,'total',v_total,'score',v_run.score);
end $$;
revoke all on function public.start_atelier_daily_v3(text,integer),public.finish_atelier_daily_v3(text,integer,date,integer,text[],integer) from public,anon;
grant execute on function public.start_atelier_daily_v3(text,integer),public.finish_atelier_daily_v3(text,integer,date,integer,text[],integer) to authenticated;
commit;
