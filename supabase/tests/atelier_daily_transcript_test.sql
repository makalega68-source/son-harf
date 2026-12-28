do $$
declare a uuid:='aaaaaaaa-0000-0000-0000-000000000011'; b uuid:='aaaaaaaa-0000-0000-0000-000000000012'; today date:=current_date; r jsonb;
begin
 perform set_config('test.user',a::text,true);
 r:=public.start_atelier_daily_v3('tr',60);
 if not (r->>'started')::boolean then raise exception 'start failed'; end if;
 begin perform public.finish_atelier_daily_v3('tr',60,today,40,array['masa'],0); raise exception 'early save succeeded'; exception when others then if sqlerrm!='round_not_finished' then raise; end if; end;
 update public.atelier_daily_runs set started_at=now()-interval '60 seconds' where user_id=a;
 begin perform public.finish_atelier_daily_v2('tr',60,40,1,0); raise exception 'legacy bypass'; exception when others then if sqlerrm!='proof_required' then raise; end if; end;
 begin perform public.finish_atelier_daily_v3('tr',60,today,80,array['masa','MASA'],0); raise exception 'duplicate accepted'; exception when others then if sqlerrm!='invalid_transcript' then raise; end if; end;
 begin perform public.finish_atelier_daily_v3('tr',60,today,40,array['asdf'],0); raise exception 'invalid accepted'; exception when others then if sqlerrm!='invalid_transcript' then raise; end if; end;
 begin perform public.finish_atelier_daily_v3('tr',60,today,150,array['masa'],0); raise exception 'forged score accepted'; exception when others then if sqlerrm!='implausible_score' then raise; end if; end;
 r:=public.finish_atelier_daily_v3('tr',60,today,100,array['masa','kalem'],0);
 if (r->>'score')::int!=100 then raise exception 'valid transcript failed'; end if;
 r:=public.finish_atelier_daily_v3('tr',60,today,500,array['araba'],0);
 if (r->>'score')::int!=100 then raise exception 'retry changed score'; end if;
 if (select words from public.atelier_daily_runs where user_id=a)!=2 then raise exception 'retry changed transcript count'; end if;
 perform set_config('test.user',b::text,true);
 begin perform public.finish_atelier_daily_v3('tr',60,today,100,array['masa','kalem'],0); raise exception 'other player result exposed'; exception when others then if sqlerrm!='no_open_run' then raise; end if; end;
 perform public.start_atelier_daily_v2('tr',60);
 update public.atelier_daily_runs set started_at=now()-interval '60 seconds' where user_id=b;
 r:=public.finish_atelier_daily_v2('tr',60,40,1,0);
 if (r->>'score')::int!=40 then raise exception 'legacy client broken'; end if;
 if has_function_privilege('anon','public.finish_atelier_daily_v3(text,integer,date,integer,text[],integer)','execute') then raise exception 'anon finish allowed'; end if;
 raise notice 'PASS: canonical daily transcript, no early or legacy proof bypass, duplicates/invalid words/forged score rejected, retry idempotent, account isolation, old client retained';
end $$;
