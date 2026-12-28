-- Extend the isolated score fixture with deterministic event time and profiles.
ALTER TABLE public.atelier_tournament_runs ALTER COLUMN started_at SET DEFAULT now();
CREATE TABLE public.profiles(id uuid PRIMARY KEY,display_name text);
CREATE FUNCTION private.atelier_event_start(timestamptz) RETURNS timestamptz LANGUAGE sql STABLE AS $$ SELECT date_trunc('hour',$1) $$;
CREATE FUNCTION private.atelier_event_next(timestamptz) RETURNS timestamptz LANGUAGE sql STABLE AS $$ SELECT date_trunc('hour',$1)+interval '2 hours' $$;
CREATE FUNCTION private.atelier_stage_at(timestamptz,timestamptz) RETURNS integer LANGUAGE sql STABLE AS $$ SELECT coalesce(nullif(current_setting('test.stage',true),''),'1')::int $$;
