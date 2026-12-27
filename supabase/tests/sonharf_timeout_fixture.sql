-- Disposable schema matching the fields and dependencies used by the deployed expiry RPC.
CREATE ROLE authenticated;
CREATE ROLE anon;
CREATE SCHEMA auth;
CREATE SCHEMA private;
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS
$$ SELECT nullif(current_setting('test.user_id',true),'')::uuid $$;
CREATE TABLE public.game_rooms(
 id uuid PRIMARY KEY, host_id uuid NOT NULL, guest_id uuid, status text NOT NULL DEFAULT 'playing',
 current_player_id uuid, turn_deadline timestamptz, disconnected_player_id uuid, reconnect_deadline timestamptz,
 is_bot boolean NOT NULL DEFAULT false, bot_turn boolean NOT NULL DEFAULT false,
 winner_id uuid, winner_is_bot boolean NOT NULL DEFAULT false, finished_at timestamptz,
 last_event text, last_event_player_id uuid, host_score int NOT NULL DEFAULT 0, guest_score int NOT NULL DEFAULT 0,
 host_streak int NOT NULL DEFAULT 0, guest_streak int NOT NULL DEFAULT 0,
 host_round_score int NOT NULL DEFAULT 0, guest_round_score int NOT NULL DEFAULT 0,
 host_round_words int NOT NULL DEFAULT 0, guest_round_words int NOT NULL DEFAULT 0,
 round_no int NOT NULL DEFAULT 1, game_mode text NOT NULL DEFAULT 'normal',
 final_moves_remaining int NOT NULL DEFAULT 0, stats_applied boolean NOT NULL DEFAULT false,
 test_finish_count int NOT NULL DEFAULT 0
);
CREATE FUNCTION public.sonharf_turn_deadline_for_round_v1(int) RETURNS timestamptz LANGUAGE sql AS
$$ SELECT clock_timestamp()+interval '15 seconds' $$;
CREATE FUNCTION private.sonharf_consume_missed_slot_v1(uuid,uuid) RETURNS public.game_rooms LANGUAGE sql AS
$$ UPDATE public.game_rooms SET host_round_words=host_round_words+CASE WHEN host_id=$2 THEN 1 ELSE 0 END,
guest_round_words=guest_round_words+CASE WHEN guest_id=$2 THEN 1 ELSE 0 END WHERE id=$1 RETURNING * $$;
CREATE FUNCTION public.sonharf_apply_finish(uuid) RETURNS public.game_rooms LANGUAGE plpgsql AS
$$ DECLARE r public.game_rooms; BEGIN
 UPDATE public.game_rooms SET stats_applied=true,test_finish_count=test_finish_count+1 WHERE id=$1 AND NOT stats_applied;
 SELECT * INTO r FROM public.game_rooms WHERE id=$1; RETURN r; END $$;
CREATE FUNCTION public.sonharf_finish_room(uuid,uuid,boolean,text) RETURNS public.game_rooms LANGUAGE plpgsql AS
$$ BEGIN UPDATE public.game_rooms SET status='finished',winner_id=$2,winner_is_bot=$3,last_event=$4,
finished_at=clock_timestamp(),turn_deadline=null,bot_turn=false WHERE id=$1;
RETURN public.sonharf_apply_finish($1); END $$;
