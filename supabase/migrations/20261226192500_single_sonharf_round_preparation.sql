-- The turn-producing RPCs may already have included the break. Derive the
-- ONE visible preparation window from the start of the transition. No rewrite
-- of existing rows, no effect on ordinary moves, paused bots or reconnections.
create or replace function public.sonharf_round_prep_deadline_v1()
returns trigger language plpgsql set search_path = '' as $fn$
begin
  if new.turn_deadline is not null
    and new.status in ('playing','final','sudden_death')
    and (new.round_no > old.round_no
      or (new.status = 'sudden_death' and old.status is distinct from 'sudden_death')) then
    new.turn_deadline := clock_timestamp() + make_interval(
      secs => public.sonharf_turn_seconds_for_round_v1(new.round_no) + 10);
  end if;
  return new;
end
$fn$;
revoke all on function public.sonharf_round_prep_deadline_v1() from public, anon, authenticated;
