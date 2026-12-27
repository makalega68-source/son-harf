CREATE ROLE anon;
CREATE ROLE authenticated;
CREATE SCHEMA auth;
CREATE SCHEMA private;
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $$ SELECT nullif(current_setting('test.user',true),'')::uuid $$;
CREATE TABLE public.atelier_tournament_runs(
 user_id uuid,event_start timestamptz,stage int,language text NOT NULL DEFAULT 'tr',started_at timestamptz NOT NULL,
 finished_at timestamptz,score int NOT NULL DEFAULT 0,words int NOT NULL DEFAULT 0,tasks int NOT NULL DEFAULT 0,xp int NOT NULL DEFAULT 0,
 PRIMARY KEY(user_id,event_start,stage));
CREATE TABLE public.atelier_daily_runs(
 user_id uuid,language text,day date,duration_seconds int,started_at timestamptz NOT NULL,finished_at timestamptz,
 score int NOT NULL DEFAULT 0,words int NOT NULL DEFAULT 0,tasks int NOT NULL DEFAULT 0,
 PRIMARY KEY(user_id,language,day,duration_seconds));
CREATE TABLE private.test_awards(user_id uuid,xp int);
CREATE FUNCTION public.normalize_game_word(text,text) RETURNS text LANGUAGE sql IMMUTABLE AS
$$ SELECT lower(trim($2)) $$;
CREATE FUNCTION private.word_siege_word_allowed_v1(text,text) RETURNS boolean LANGUAGE sql IMMUTABLE AS
$$ SELECT $1 IN ('kalem','masa','araba','kitap') $$;
CREATE FUNCTION private.atelier_stage_end(timestamptz,int) RETURNS timestamptz LANGUAGE sql AS $$ SELECT now()+interval '10 minutes' $$;
CREATE FUNCTION private.throne_hour_active(timestamptz) RETURNS boolean LANGUAGE sql AS $$ SELECT false $$;
CREATE FUNCTION private.throne_award_xp(uuid,text,text,text,int,int,int,int) RETURNS void LANGUAGE sql AS
$$ INSERT INTO private.test_awards VALUES($1,$5) $$;
CREATE FUNCTION public.atelier_duration_v1(int) RETURNS int LANGUAGE sql IMMUTABLE AS $$ SELECT CASE WHEN $1 IN(60,120,180,300) THEN $1 ELSE 60 END $$;
CREATE FUNCTION public.atelier_today_v1() RETURNS date LANGUAGE sql STABLE AS $$ SELECT current_date $$;
