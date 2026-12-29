-- Club prestige is computed from the existing, deduplicated war ledger.
-- There is no client-provided club id, score, level, cost or combat modifier.
create index if not exists tahti_war_results_winner_room
    on tahti_competition.war_results(winner,room_id) where winner is not null;

create function public.tahti_club_keep_v1()
returns jsonb language plpgsql stable security definer set search_path='' as $$
declare
    actor uuid:=auth.uid();
    mine uuid;
    victories bigint;
begin
    if actor is null then raise exception 'unauthorized'; end if;
    select m.club_id into mine from public.club_members m where m.user_id=actor;
    if mine is null then raise exception 'club_membership_required'; end if;
    select count(*) into victories
    from tahti_competition.war_results w join tahti_competition.rooms r on r.id=w.room_id
    where w.winner=mine and w.winner in(w.club0,w.club1)
      and r.format='clubs' and r.status='finished' and r.reward_reason='awarded';
    return jsonb_build_object('club_id',mine,'wins',victories);
end $$;
revoke all on function public.tahti_club_keep_v1() from public,anon,authenticated;
grant execute on function public.tahti_club_keep_v1() to authenticated;
