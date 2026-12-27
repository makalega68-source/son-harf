-- Club emblems are free visual identity, never a scoring or purchase modifier.
CREATE TABLE IF NOT EXISTS tahti_competition.club_emblems (
 club_id uuid PRIMARY KEY REFERENCES public.clubs(id) ON DELETE CASCADE,
 symbol text NOT NULL CHECK(symbol IN ('shield','castle','bolt','flag','star','crown')),
 tone text NOT NULL CHECK(tone IN ('gold','forest','ocean','ember','violet','slate')),
 updated_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE tahti_competition.club_emblems ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON tahti_competition.club_emblems FROM PUBLIC,anon,authenticated;

CREATE OR REPLACE FUNCTION public.get_club_emblem_v1(p_club_id uuid)
RETURNS jsonb LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE result jsonb;
BEGIN
 IF auth.uid() IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 SELECT jsonb_build_object('club_id',c.id,'symbol',coalesce(e.symbol,'shield'),'tone',coalesce(e.tone,'gold'))
 INTO result FROM public.clubs c LEFT JOIN tahti_competition.club_emblems e ON e.club_id=c.id WHERE c.id=p_club_id;
 IF result IS NULL THEN RAISE EXCEPTION 'club_not_found'; END IF;
 RETURN result;
END $$;

CREATE OR REPLACE FUNCTION public.set_my_club_emblem_v1(p_symbol text,p_tone text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $$
DECLARE u uuid:=auth.uid(); club uuid;
BEGIN
 IF u IS NULL THEN RAISE EXCEPTION 'unauthorized'; END IF;
 IF p_symbol IS NULL OR p_symbol NOT IN ('shield','castle','bolt','flag','star','crown')
 OR p_tone IS NULL OR p_tone NOT IN ('gold','forest','ocean','ember','violet','slate') THEN
  RAISE EXCEPTION 'invalid_club_emblem';
 END IF;
 SELECT c.id INTO club FROM public.clubs c JOIN public.club_members m ON m.club_id=c.id
 WHERE c.owner_id=u AND m.user_id=u AND m.role='owner' FOR UPDATE OF c;
 IF club IS NULL THEN RAISE EXCEPTION 'club_owner_required'; END IF;
 INSERT INTO tahti_competition.club_emblems(club_id,symbol,tone) VALUES(club,p_symbol,p_tone)
 ON CONFLICT(club_id) DO UPDATE SET symbol=excluded.symbol,tone=excluded.tone,updated_at=now();
 RETURN public.get_club_emblem_v1(club);
END $$;
REVOKE ALL ON FUNCTION public.get_club_emblem_v1(uuid),public.set_my_club_emblem_v1(text,text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.get_club_emblem_v1(uuid),public.set_my_club_emblem_v1(text,text) TO authenticated;
