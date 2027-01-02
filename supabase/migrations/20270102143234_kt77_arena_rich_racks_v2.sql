-- Production safety gate: refuse a changed function or a busy arena.
DO $gate$
BEGIN
 IF md5(pg_get_functiondef('tahti_competition.start_round(uuid,text)'::regprocedure)) <> '93544905437f55b4a49a5124ef9cc067' OR to_regprocedure('tahti_competition.rich_letters_v2(text,uuid,text)') IS NOT NULL THEN RAISE EXCEPTION 'kt77_arena_baseline_changed'; END IF;
 IF EXISTS(SELECT 1 FROM tahti_competition.rooms WHERE (status='playing' AND ends_at>now()) OR (status='waiting' AND created_at>now()-interval '15 minutes')) THEN RAISE EXCEPTION 'kt77_arena_busy'; END IF;
END $gate$;

-- PROPOSAL: apply to an isolated PostgreSQL service first. No user/table writes.
-- The source bank has 256 unique canonical multisets per language, all >=30 options.
-- Existing room values, clocks, scoring, public RPCs, wallets and stored matches are unchanged.
-- Non-rack phases preserve the last rack so the most recent played rack survives the final.
create or replace function tahti_competition.rack_signature_v2(p_letters text) returns text
language sql immutable set search_path='' as $$
 select coalesce(string_agg(substr(p_letters,i,1),'' order by substr(p_letters,i,1) collate "C"),'')
 from generate_series(1,char_length(coalesce(p_letters,''))) g(i)
$$;

create or replace function tahti_competition.rich_rack_bank_v2(p_language text) returns text[]
language sql immutable set search_path='' as $$
 select case p_language when 'tr' then array[
      'aeitvyz','eeimntğ','eiilstş','eeilmrv','aceikns','eiknrtu','adeeltv','aeilntv',
      'efiiklş','eeikklş','almnosu','aeirsty','aaiknrş','eiikmrt','aabiktt','ahiklnı',
      'eiilmtş','aiklopt','ceiiklş','aktçıış','aakortç','aknotış','alopttı','ammorsu',
      'eiiklnr','aeekltç','aeimntt','aakkrsı','akrtıış','akmszıı','eiilmrs','deiiklr',
      'aakrğış','aeghilr','beeilmt','eefklmü','eeklnst','aaikrst','ahilmzı','deegiln',
      'eefilns','aekmrsu','aarttış','egimotz','eeklort','aakrstı','aklsıış','aaknyçı',
      'eeilmmç','aaflrtı','deikmrü','akszıış','aikllmı','eeikmpt','aaknrtt','eekkmrt',
      'akmtuuy','eeiklpç','aefiltz','ceeikmş','afilsty','acdlmoı','aaklopt','admruuy',
      'aailmst','beiiknş','abceent','aakkyçı','agnorsu','eeikmst','abikmno','arttıış',
      'eegilmş','admnotı','aeinort','akknoçı','eiknttu','deikmot','eiilmnt','eiiklnn',
      'eeknrtü','deekmöş','artçıış','eiilmst','aklnotı','abeikor','aenprtu','eekmnsö',
      'aallmos','aalnpçı','ailpstı','aalmyyı','eiiklty','aahlmor','aallmyı','eiiklrç',
      'aakmnoy','aagnrtı','aeikltt','aiiklln','aaeinrş','abklozı','akoprtu','eiklmop',
      'abklçıı','adeiltv','deiklmı','aakknış','eiikltt','eeiilmn','eeilnry','aefiklt',
      'aaeikrş','aaflmos','aklmıış','aalmtçı','aamnptı','aahiltt','eeikllm','ahiimnt',
      'alryıış','aiilptz','akmuuçş','aabknrı','cdeiimr','aadksçı','deeinry','aahlmış',
      'egiilmr','eeimnyş','aklnozı','aacprsı','aampryı','aaenrtv','abeiklr','eeikmrş',
      'eerstvü','aelmnot','abhiint','eiklröş','deiiklz','beeilst','aehiklr','akktıış',
      'aalsçğı','beeiklş','aklnyıı','beeikmr','eeimnnt','aeirtvy','aailnst','abeekrt',
      'aiikklt','eiilrtş','aklruyı','defiikl','abrtıış','aadmnot','aabekrt','aeeknst',
      'aalmprı','aklrçıı','akmnyıı','aalmnot','adeknot','aadklru','amrstuu','afiiltt',
      'aagkmrı','aakmopr','acklnoı','eikkort','aahlstı','ekkorst','cdeiiln','ackmrıı',
      'aaikltz','eeiklrs','aaknoyç','aaflmrı','aahiltı','aaiprtz','aaklost','abeikls',
      'amstıış','aklrsıı','ceilmot','aailpsy','deiilrs','akrszıı','aabfikr','aalmtuz',
      'aaklsçı','aalntçı','adknsıı','aamrtçı','beiilmn','eeilmss','aklrğıı','aakllnı',
      'aalmsvı','aeiklns','aabmrtu','ceeilmn','eeiklmn','aiknott','aaklmot','aaekkrs',
      'aeikprt','aabktçı','akllrıı','alnortı','aikmnsı','aeekrtt','aklnçıı','abikrçı',
      'abcdeir','ainrstu','aakmtuy','acefikr','aelprst','aehirvz','eeiklrç','aalmopr',
      'afhiilt','almorsu','aadkloy','ammortu','aahityz','aabeglt','aaprçış','eiilmnç',
      'aabkuyş','aklyıış','eikklms','aiimnrt','aakrtçı','eiikmtç','aahltçı','amrtuuy',
      'aablltı','aakntuy','abrstuü','aaprszı','aklmçıı','adkrıış','eikllzö','agklyıı',
      'eiiklst','akmnouş','aikklno','aefklmu','aeiprty','adiklmı','aadiltt','ceiikrs'
    ]::text[]
 when 'en' then array[
      'eghoprs','eilrrtw','efoorsw','ehlossv','ceprrsu','aeilnss','eilmpru','affirst',
      'adeghpr','abcdeel','aeoprvy','acemmrs','adepprw','abekmns','ceiimns','elorstw',
      'aeeknsw','einoors','aelsttw','cddeeis','ceehort','aellrsu','adeprtu','aeelrrt',
      'bghortu','deimptu','eorrstt','einnstv','effinrs','aeinnst','ehlrstu','aegikln',
      'egilrst','ademrsw','cdelmsu','eefllst','deiortt','benrrsu','abemnot','imrsstu',
      'aceemrs','aacmrss','aehilns','ceikstw','acdelos','aelmpst','denorst','ademrtu',
      'bdeirtu','ahinpst','cdeeios','eelnpss','ehiorss','acddeln','deforst','acejkst',
      'ceimpsu','aerssty','ilnsstu','ccehort','adeilmm','elnostv','emoorrs','eiinrtv',
      'abdeort','aeeglnr','deprruy','eimpstu','eloppst','abeilnp','aefirst','eginnrt',
      'dejlost','einsttw','aacelps','aefgiln','aehkrss','bbdeils','adelnst','efgorry',
      'anprsuw','cginorw','elopsst','aehmrst','eemprst','ceorssu','beggrsu','adeelps',
      'abeegls','aimprst','bdeeirr','beinorw','deiprss','aefilns','deilrvy','acehnrr',
      'adefrst','defnost','adennsu','adegglr','adellst','ddeegrs','deiirst','eenrstu',
      'cdeostu','aenrssw','defmors','abiorrs','aopstuy','addeips','aceklns','eilprtx',
      'bdenstu','ademnos','abeglmr','ailmnpt','deeprss','aabelpr','enooprs','berttuy',
      'ejlosst','eghirtt','adeemst','cgilnow','aacdelr','defloor','aeghinr','ddeilrs',
      'egnostu','adelrrs','deginnr','bbelrsu','aademnt','aeehrss','ceprssu','deglops',
      'cdelost','eemsttu','abdeknu','eilppst','adegnrt','beeimrs','abellss','aehlost',
      'aegimos','elmppru','aeelnst','adimstu','ellpstu','eillmrs','aegimrt','adiosvw',
      'ehilrst','eeglnor','einnrtv','deirrst','ceorstu','bemorsy','aceirrs','eeilrtt',
      'begoors','deilmor','efhinst','aellrty','accdors','adeenst','bbelmru','aefinrr',
      'bennost','acelnor','definsu','acmosst','eeilsvw','aehilss','abelmrr','ddeilms',
      'eijnrsu','aegllsy','aacimns','ceeipru','eiprsst','eikrssv','eilortu','aekmrrs',
      'adeelpt','ddeikln','ekoprrs','eeimprt','aeilpsy','adegoss','deipssu','eellrst',
      'eeinops','eelmrst','adeestt','bceklsu','aekrsty','eilmoss','deimsst','agginst',
      'acerrsv','aeggins','aefhlss','deeoprw','einqstu','ehiinrt','eilorst','adeilrs',
      'cdehikn','cdinstu','ainnstt','aghnotu','aciknst','eiosstv','deeipss','ilnorst',
      'adinnrs','gilmnoo','defhist','eimopss','acelost','ddeefns','eehirss','aegortu',
      'abdegno','aeghint','aghilst','aeirstt','dekopst','agimnsu','adelmst','gimnpsu',
      'ceghint','ahilsty','aadehrw','addeemr','aenoprt','eefrrst','acehkrs','bcdeiks',
      'aceorsu','aelorvy','abbcerr','acelpst','ilmosty','ehnosst','ademnrs','adegnpr',
      'ahiprsw','aeglnsw','acorrst','enoprty','acderrs','abghint','gilnosv','aghilrt'
    ]::text[]
 else array[]::text[] end
$$;

create or replace function tahti_competition.rich_letters_v2(p_language text,p_room_id uuid,p_previous text) returns text
language plpgsql volatile set search_path='' as $$
declare excluded text[]; picked text; mixed text;
begin
 if p_language is null or p_language not in ('tr','en') then raise exception 'circuit_invalid_language';end if;
 -- At most 8 previous rooms for each active roster member, plus the current rack.
 -- The existing (user_id, joined_at DESC) index bounds each participant's lookup.
 select coalesce(array_agg(distinct tahti_competition.rack_signature_v2(recent.letters)),array[]::text[])
 into excluded from (
    select coalesce(p_previous,'') as letters
    union all
    select previous.letters
    from tahti_competition.players cp
    cross join lateral (
        select past.letters
        from tahti_competition.players old
        join tahti_competition.rooms past on past.id=old.room_id
        where old.user_id=cp.user_id and old.room_id<>p_room_id
          and past.language=p_language and char_length(past.letters)=7
          and past.status in ('playing','finished','cancelled')
        order by old.joined_at desc,old.room_id
        limit 8
    ) previous
    where cp.room_id=p_room_id and not cp.withdrawn
 ) recent;
 select candidate.rack into picked
 from unnest(tahti_competition.rich_rack_bank_v2(p_language)) candidate(rack)
 where not candidate.rack=any(excluded)
 order by random() limit 1;
 -- 256 racks and a legitimate roster of at most 10 means >=175 remain.
 if picked is null then raise exception 'circuit_rack_unavailable';end if;
 select string_agg(substr(picked,i,1),'' order by random()) into mixed from generate_series(1,7) g(i);
 return mixed;
end $$;

revoke all on function tahti_competition.rack_signature_v2(text),
 tahti_competition.rich_rack_bank_v2(text),tahti_competition.rich_letters_v2(text,uuid,text) from public,anon,authenticated;

create or replace function tahti_competition.start_round(p_id uuid,p_phase text) returns void
language plpgsql set search_path='' as $$
declare r tahti_competition.rooms; t timestamptz:=clock_timestamp()+interval '3 seconds';
begin
 select * into strict r from tahti_competition.rooms where id=p_id for update;
 if r.format='clubs' and exists(select 1 from tahti_competition.players p where p.room_id=p_id and not exists(select 1 from public.club_members m where m.user_id=p.user_id and m.club_id=case p.side when 0 then r.host_club else r.guest_club end)) then raise exception 'circuit_wrong_club';end if;
 insert into tahti_competition.castles values(p_id,0,0,80,0),(p_id,1,-1,60,0),(p_id,2,1,80,0)
  on conflict(room_id,slot) do update set owner=excluded.owner,health=excluded.health,captures=0;
 update tahti_competition.rooms set status='playing',phase=p_phase,phase_no=phase_no+1,overtime=case when p_phase='final' then overtime+1 else 0 end,
  starts_at=t,ends_at=t+make_interval(secs=>case p_phase when 'final' then 10 when 'mind' then 60 when 'castles' then case when r.format='clubs' then 120 else 90 end else 60 end),
  turn_deadline=t+interval '15 seconds',
  turn_user=(select user_id from tahti_competition.players where room_id=p_id and side=case when r.round_no%2=1 then 0 else 1 end order by joined_at limit 1),
  letters=case when p_phase in ('mind','castles') or char_length(r.letters)<>7
    then tahti_competition.rich_letters_v2(r.language,r.id,r.letters) else r.letters end,
  target=(case when r.language='en' then array['a','s','t','m'] else array['a','k','s','m'] end)[1+floor(random()*4)::int],
  score0=0,score1=0,flags0=0,flags1=0,last_word='',last_action='round_start',event_seq=event_seq+1 where id=p_id;
end $$;

revoke all on function tahti_competition.start_round(uuid,text) from public,anon,authenticated;
