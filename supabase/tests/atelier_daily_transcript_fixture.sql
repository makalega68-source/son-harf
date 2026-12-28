-- Added to the isolated score-bounds fixture only; never edits production.
alter table public.atelier_daily_runs alter column started_at set default now();
CREATE OR REPLACE FUNCTION public.start_atelier_daily_v2(p_language text, p_duration integer)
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
 insert into public.atelier_daily_runs(user_id,language,day,duration_seconds)
 values(v_uid,v_lang,v_day,v_secs) on conflict(user_id,language,day,duration_seconds) do nothing;
 if found then return jsonb_build_object('started',true,'already_played',false,'day',v_day); end if;
 select * into v_run from public.atelier_daily_runs where user_id=v_uid and language=v_lang and day=v_day and duration_seconds=v_secs;
 return jsonb_build_object('started',false,'already_played',true,'day',v_day,'finished',v_run.finished_at is not null,'score',v_run.score);
end $function$
;
