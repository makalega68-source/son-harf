-- Club membership administration is server authorised, never a player/account deletion.
CREATE OR REPLACE FUNCTION public.manage_my_club_member_v1(p_user_id uuid,p_action text)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); club uuid; actual_owner uuid; actor_role text; target_role text;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 IF p_action IS NULL OR p_action NOT IN ('promote','demote','remove','transfer') THEN RAISE EXCEPTION 'invalid_club_member_action'; END IF;
 IF p_user_id IS NULL OR p_user_id=u THEN RAISE EXCEPTION 'invalid_club_member_target'; END IF;
 SELECT m.club_id,m.role INTO club,actor_role FROM public.club_members m WHERE m.user_id=u;
 IF club IS NULL THEN RAISE EXCEPTION 'club_required'; END IF;
 IF actor_role NOT IN ('owner','moderator') OR (actor_role='moderator' AND p_action<>'remove') THEN RAISE EXCEPTION 'club_management_forbidden'; END IF;
 -- Serialize removal with the target's normal arena open/join. Rematch modifies
 -- players before it checks memberships, so the short table lock also fences rematches.
 IF p_action='remove' THEN
  PERFORM pg_advisory_xact_lock(hashtextextended('circuit:'||p_user_id::text,0));
  LOCK TABLE tahti_competition.players IN SHARE ROW EXCLUSIVE MODE;
 END IF;
 SELECT m.club_id INTO club FROM public.club_members m WHERE m.user_id=u;
 IF club IS NULL THEN RAISE EXCEPTION 'club_required'; END IF;
 SELECT owner_id INTO actual_owner FROM public.clubs WHERE id=club FOR UPDATE;
 SELECT role INTO actor_role FROM public.club_members WHERE club_id=club AND user_id=u FOR UPDATE;
 IF actor_role IS NULL OR NOT (actor_role='owner' AND actual_owner IS NOT DISTINCT FROM u OR actor_role='moderator' AND p_action='remove') THEN RAISE EXCEPTION 'club_management_forbidden'; END IF;
 SELECT role INTO target_role FROM public.club_members WHERE club_id=club AND user_id=p_user_id FOR UPDATE;
 IF target_role IS NULL THEN RAISE EXCEPTION 'target_not_member'; END IF;
 IF target_role='owner' OR p_user_id=actual_owner OR actor_role='moderator' AND target_role<>'member' THEN RAISE EXCEPTION 'club_management_forbidden'; END IF;
 IF p_action='promote' THEN
  UPDATE public.club_members SET role='moderator' WHERE club_id=club AND user_id=p_user_id AND role='member';
 ELSIF p_action='demote' THEN
  UPDATE public.club_members SET role='member' WHERE club_id=club AND user_id=p_user_id AND role='moderator';
 ELSIF p_action='transfer' THEN
  UPDATE public.club_members SET role='member' WHERE club_id=club AND user_id=u;
  UPDATE public.club_members SET role='owner' WHERE club_id=club AND user_id=p_user_id;
  UPDATE public.clubs SET owner_id=p_user_id,updated_at=now() WHERE id=club;
 ELSE
  IF EXISTS(SELECT 1 FROM tahti_competition.players p JOIN tahti_competition.rooms r ON r.id=p.room_id
     WHERE p.user_id=p_user_id AND NOT p.withdrawn AND r.format='clubs' AND r.status IN ('waiting','playing')) THEN RAISE EXCEPTION 'club_member_active_war'; END IF;
  DELETE FROM public.club_members WHERE club_id=club AND user_id=p_user_id;
 END IF;
END $$;
REVOKE ALL ON FUNCTION public.manage_my_club_member_v1(uuid,text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.manage_my_club_member_v1(uuid,text) TO authenticated;
-- Keep the existing RPC compatible and route it through the same ownership check.
CREATE OR REPLACE FUNCTION public.transfer_club_owner_v1(p_user_id uuid)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $$
BEGIN
 IF p_user_id=auth.uid() AND EXISTS(SELECT 1 FROM public.club_members m JOIN public.clubs c ON c.id=m.club_id WHERE m.user_id=auth.uid() AND m.role='owner' AND c.owner_id=auth.uid()) THEN RETURN; END IF;
 PERFORM public.manage_my_club_member_v1(p_user_id,'transfer');
END $$;
REVOKE ALL ON FUNCTION public.transfer_club_owner_v1(uuid) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.transfer_club_owner_v1(uuid) TO authenticated;
-- Serialize legacy voluntary departures with owner transfer: re-read role
-- after the club row lock rather than trusting a potentially stale owner role.
CREATE OR REPLACE FUNCTION public.leave_club_v1()
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); club uuid; member_role text; member_count integer;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 PERFORM pg_advisory_xact_lock(hashtextextended('circuit:'||u::text,0));
 LOCK TABLE tahti_competition.players IN SHARE ROW EXCLUSIVE MODE;
 SELECT club_id INTO club FROM public.club_members WHERE user_id=u;
 IF club IS NULL THEN RAISE EXCEPTION 'not_in_club'; END IF;
 PERFORM 1 FROM public.clubs WHERE id=club FOR UPDATE;
 SELECT role INTO member_role FROM public.club_members WHERE club_id=club AND user_id=u FOR UPDATE;
 IF member_role IS NULL THEN RAISE EXCEPTION 'not_in_club'; END IF;
 IF EXISTS(SELECT 1 FROM tahti_competition.players p JOIN tahti_competition.rooms r ON r.id=p.room_id
   WHERE p.user_id=u AND NOT p.withdrawn AND r.format='clubs' AND r.status IN ('waiting','playing')) THEN RAISE EXCEPTION 'club_member_active_war'; END IF;
 SELECT count(*) INTO member_count FROM public.club_members WHERE club_id=club;
 IF member_role='owner' AND member_count>1 THEN RAISE EXCEPTION 'transfer_owner_before_leaving'; END IF;
 IF member_role='owner' THEN
  -- Do not lose completed club war and crown records via a cascade.
  IF EXISTS(SELECT 1 FROM tahti_competition.war_results WHERE club0=club OR club1=club)
   OR EXISTS(SELECT 1 FROM tahti_competition.club_throne_history WHERE club_id=club) THEN RAISE EXCEPTION 'club_history_requires_successor'; END IF;
  DELETE FROM public.clubs WHERE id=club;
 ELSE DELETE FROM public.club_members WHERE club_id=club AND user_id=u;
 END IF;
END $$;
REVOKE ALL ON FUNCTION public.leave_club_v1() FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.leave_club_v1() TO authenticated;
