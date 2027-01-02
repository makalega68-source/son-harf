"""Concurrent authenticated queue calls in the isolated Docker Postgres service only."""
import json, os, subprocess, time
from pathlib import Path

if os.environ.get("CI") != "true" or not os.environ.get("CONTAINER_ID"):
    raise SystemExit("This acceptance check requires the isolated CI Postgres container.")
CONTAINER=os.environ["CONTAINER_ID"]

def command(sql):
    return ["docker","exec","-i",CONTAINER,"psql","-X","-qAt","-v","ON_ERROR_STOP=1","-U","postgres","-d","circuit","-c",sql]

def query(sql):
    return subprocess.check_output(command(sql),text=True,timeout=30).strip()

def authenticated(uid,sql):
    return "begin; set local role authenticated; set local request.jwt.claim.sub='"+uid+"'; "+sql+"; commit;"

fixture=Path("supabase/tests/circuit_ci_fixture.sql").read_text()
files=["supabase/migrations/20261223044921_competition_circuit_v1.sql","supabase/migrations/20261223053939_competition_circuit_queue_serialization.sql","supabase/migrations/20261226142000_arena_pace_and_reviews.sql"]
if os.getenv("GITHUB_REF_NAME")=="codex/kt77-native-restoration-20270102":
    files.append("supabase/proposals/kt77_arena_rich_racks_v2.sql")
setup=fixture+"\n"+"\n".join(Path(p).read_text() for p in files)+"\ncommit;\n"
subprocess.run(["docker","exec","-i",CONTAINER,"psql","-X","-q","-v","ON_ERROR_STOP=1","-U","postgres","-d","circuit"],input=setup,text=True,check=True,timeout=30)
users=query("select id from public.profiles order by id limit 2").splitlines()
assert len(users)==2
for mode in ["mind","castles","deathmatch"]:
    sql="select public.tahti_arena_open_v1('"+mode+"','tr',true,4)"
    # A emits its waiting-room response, then holds the uncommitted room for 1.5 s.
    # B arrives while A's room is invisible. Both must still resolve to the same room.
    owner=subprocess.Popen(command(authenticated(users[0],sql+"; select pg_sleep(1.5)")),text=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
    try:
        line=owner.stdout.readline()
        first=json.loads(line)
        second=json.loads(query(authenticated(users[1],sql)))
        _,err=owner.communicate(timeout=15)
        assert owner.returncode==0,err
        assert first["id"]==second["id"],"Concurrent players were split into separate waiting rooms"
        assert second["status"]=="playing" and len(second["players"])==2
        assert second["my_side"]==1
        assert len(second["letters"])==7
        query(authenticated(users[0],"select public.tahti_arena_leave_v1('"+first["id"]+"'::uuid)"))
        print("PASS: simultaneous public queue -> same "+mode+" room",flush=True)
    finally:
        if owner.poll() is None:
            owner.kill();owner.communicate()
for index,uid in enumerate(users):
    club=query("insert into public.clubs(name,tag,owner_id)values('QueueClub"+str(index)+"','Q"+str(index)+"','"+uid+"'::uuid)returning id")
    query("insert into public.club_members(club_id,user_id,role)values('"+club+"'::uuid,'"+uid+"'::uuid,'owner')")
regions=[]
for index,uid in enumerate(users):
    room=json.loads(query(authenticated(uid,"select public.tahti_arena_open_v1('clubs','tr',true,"+str(index)+")")))
    assert room["status"]=="waiting" and room["region"]==index
    regions.append(room["id"])
assert len(set(regions))==2,"Public club queues ignored the selected map region"
for uid,room in zip(users,regions):
    query(authenticated(uid,"select public.tahti_arena_leave_v1('"+room+"'::uuid)"))
print("PASS: public club matchmaking respects the selected weekly region",flush=True)
assert query("select count(*) from public.profiles where diamonds<>0 or rating<>1000 or wins<>0 or losses<>0")=="0"
print("PASS: concurrent matchmaking leaves legacy player balances unchanged",flush=True)
