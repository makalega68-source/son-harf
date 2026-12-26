begin;
-- Run against temporary rows only, using the deployed trigger function.
create temp table clock_test(id int primary key, round_no int, status text, turn_deadline timestamptz) on commit drop;
create trigger prep before update of round_no,status,turn_deadline on clock_test
for each row execute function public.sonharf_round_prep_deadline_v1();
insert into clock_test values(1,1,'playing',null),(2,2,'playing',null),(3,3,'playing',null),(4,2,'playing',null),(5,1,'playing',null),(6,1,'playing',null),(7,2,'playing',null);
do $test$
declare base timestamptz := clock_timestamp(); actual timestamptz;
begin
  -- Normal and expert paths, sudden death, unchanged move, bot opening, closed room and an older client.
  update clock_test set round_no=2,turn_deadline=base+interval '25 seconds' where id=1;
  update clock_test set round_no=3,turn_deadline=base+interval '25 seconds' where id=2;
  update clock_test set status='sudden_death',turn_deadline=base+interval '15 seconds' where id=3;
  update clock_test set turn_deadline=base+interval '12 seconds' where id=4;
  update clock_test set round_no=2 where id=5;
  update clock_test set round_no=2,status='finished',turn_deadline=base where id=6;
  update clock_test set round_no=3,status='final',turn_deadline=base+interval '15 seconds' where id=7;
  if exists(select from clock_test where id in (1,2,3,7) and
     (turn_deadline is null or abs(extract(epoch from turn_deadline-base)-25)>.5))
     then raise exception 'preparation_window'; end if;
  if exists(select from clock_test where (id=4 and turn_deadline is distinct from base+interval '12 seconds')
    or (id=5 and turn_deadline is not null) or (id=6 and turn_deadline is distinct from base))
     then raise exception 'unrelated_turn_changed'; end if;
  select turn_deadline into actual from clock_test where id=2;
  update clock_test set turn_deadline=turn_deadline where id=2;
  if (select turn_deadline from clock_test where id=2) is distinct from actual then raise exception 'extra_preparation';end if;
end $test$;
select id,round_no,status,round(extract(epoch from (turn_deadline-clock_timestamp()))) seconds_left from clock_test order by id;

rollback;
