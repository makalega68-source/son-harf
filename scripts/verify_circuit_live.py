"""Network acceptance using three disposable anonymous sessions. Never reads real player data."""
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path
import json, os, re, time, uuid
import urllib.request, urllib.error

BASE="https://bzdtftzdjtjoqhtcqtxb.supabase.co"
CONFIG=Path("app/build.gradle.kts").read_text()
KEY=re.search(r'"(sb_publishable_[^"]+)"',CONFIG).group(1)
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args): return None
OPENER=urllib.request.build_opener(NoRedirect())
class RpcError(Exception):
    def __init__(self,status,payload):
        self.status=status
        self.detail=payload.get("message","") if isinstance(payload,dict) else ""
        super().__init__("RPC HTTP "+str(status))

def http(path,body=None,token=None):
    headers={"apikey":KEY,"Content-Type":"application/json"}
    if token: headers["Authorization"]="Bearer "+token
    req=urllib.request.Request(BASE+path,data=json.dumps(body or {}).encode(),headers=headers,method="POST")
    try:
        with OPENER.open(req,timeout=18)as response:
            raw=response.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        try: payload=json.loads(e.read())
        except Exception: payload={}
        raise RpcError(e.code,payload)from None

def stamp(value): return datetime.fromisoformat(value.replace("Z","+00:00")).timestamp()
def wait_until(value):
    end=stamp(value)+.25
    while time.time()<end: time.sleep(min(5,end-time.time()))
def norm(value): return value.strip().translate(str.maketrans({"I":"ı","İ":"i"})).lower()
WORDS=sorted({norm(w) for w in Path("app/src/main/assets/dictionary/tr.txt").read_text().splitlines()
              if 3<=len(norm(w))<=24 and norm(w).isalpha()},key=lambda w:(-len(w),w))

class Client:
    def __init__(self):
        session=http("/auth/v1/signup",{"data":{}})
        self.token=session["access_token"];self.refresh=session["refresh_token"];self.id=session["user"]["id"];self.last=0
        assert session["user"].get("is_anonymous"),"QA requires disposable anonymous accounts"
        print("QA_ACCOUNT_CREATED "+self.id,flush=True)
    def rpc(self,name,**params): return http("/rest/v1/rpc/"+name,params,self.token)
    def state(self,room): return self.rpc("tahti_arena_state_v1",p_room_id=room["id"])
    def reconnect(self):
        # Re-authenticate after a network gap, without creating another player.
        time.sleep(2)
        session=http("/auth/v1/token?grant_type=refresh_token",{"refresh_token":self.refresh})
        assert session["user"]["id"]==self.id
        self.token=session["access_token"];self.refresh=session["refresh_token"]
    def submit(self,room,word,target=1,defense=False,request=None,phase=None):
        pause=.48-(time.monotonic()-self.last)
        if pause>0: time.sleep(pause)
        result=self.rpc("tahti_arena_submit_v1",p_room_id=room["id"],p_word=word,p_request_id=request or str(uuid.uuid4()),
                        p_phase_no=room["phase_no"] if phase is None else phase,p_target=target,p_defense=defense)
        self.last=time.monotonic()
        return result

def candidates(room,used=(),long=False):
    if room["phase"]in("mind","castles"):
        rack=Counter(room["letters"])
        return [w for w in WORDS if len(w)<=7 and not(Counter(w)-rack)and w not in used]
    return sorted([w for w in WORDS if w.startswith(room["target"])and w not in used and(len(w)>=8 if long else True)],key=lambda w:(len(w),w))

def good(client,room,used=None,target=1,defense=False,long=False):
    used=used if used is not None else set()
    for word in candidates(room,used,long)[:60]:
        try:
            result=client.submit(room,word,target,defense)
            if result.get("accepted"):
                used.add(word);return result,word
            raise AssertionError("A timely word was not accepted")
        except RpcError as e:
            if "circuit_invalid_word" not in e.detail: raise
    raise AssertionError("No canonical word could be accepted from the supplied letters")

def pair(a,b,mode):
    room=a.rpc("tahti_arena_open_v1",p_format=mode,p_language="tr",p_public=False,p_region=4)
    assert room["status"]=="waiting" and len(room["players"])==1
    room=b.rpc("tahti_arena_join_v1",p_code=room["code"])
    assert room["status"]=="playing" and len(room["players"])==2
    mine=a.state(room)
    assert mine["starts_at"]==room["starts_at"] and mine["ends_at"]==room["ends_at"]
    wait_until(room["starts_at"])
    return a.state(room)

def run(a,b,c):
    room=pair(a,b,"mind")
    used=set();room,shared=good(a,room,used)
    request=str(uuid.uuid4())
    theirs=b.submit(room,shared,request=request)
    again=b.submit(room,shared,request=request)
    assert theirs["score1"]==again["score1"] and len(again["words"])==1
    assert all(not w.get("shared") for w in again["words"]),"Shared words leaked before the deadline"
    assert all(w["user_id"]==b.id for w in again["words"]),"Opponent words leaked"
    room,unique=good(a,a.state(room),used)
    b.reconnect()
    denied=b.state(room)
    assert denied["letters"]==room["letters"] and denied["ends_at"]==room["ends_at"]
    assert denied["score0"]==-1 and all(w["user_id"]==b.id for w in denied["words"])
    assert denied["phase_no"]==room["phase_no"]
    print("PASS: refreshed authentication after network gap retains same room, rack, deadline and privacy",flush=True)
    assert not a.submit(room,unique,phase=room["phase_no"]+99)["accepted"]
    try: c.state(room);raise AssertionError("Outsider read a private room")
    except RpcError as e: assert "circuit_not_participant" in e.detail
    wait_until(room["ends_at"])
    result=a.state(room)
    assert result["status"]=="finished" and result["score0"]==len(unique)*10 and result["score1"]==0
    assert all(w["shared"]for w in result["words"]if w["word"]==shared)
    print("PASS: real sessions, 7 letters, hidden words, shared=0, unique=10/letter, retries and outsiders",flush=True)
    voted=a.rpc("tahti_arena_rematch_v1",p_room_id=result["id"])
    assert voted["status"]=="finished"
    rematch=b.rpc("tahti_arena_rematch_v1",p_room_id=result["id"])
    assert rematch["status"]=="playing" and rematch["id"]!=result["id"]
    assert a.state(rematch)["my_side"]==1
    a.rpc("tahti_arena_leave_v1",p_room_id=rematch["id"])
    print("PASS: mutual rematch and swapped starting sides",flush=True)

    room=pair(a,b,"castles");used=set()
    room,word=good(a,room,used,target=0,defense=True)
    assert next(x["health"]for x in room["castles"]if x["slot"]==0)==min(100,80+len(word)*4)
    while next(x["owner"]for x in room["castles"]if x["slot"]==1)!=0:
        room,_=good(a,room,used,target=1)
    assert room["flags0"]==1
    b.rpc("tahti_arena_leave_v1",p_room_id=room["id"])
    assert a.state(room)["winner"]==0
    print("PASS: real castle defense, damage, capture, flag and forfeit",flush=True)

    room=pair(a,b,"deathmatch")
    room,_=good(a,room,long=True)
    delta=stamp(room["turn_deadline"])-stamp(room["server_time"])
    assert room["last_action"]=="critical"and 10.5<delta<=12.1
    wait_until(room["turn_deadline"])
    room=a.state(room)
    assert room["round_no"]==2 and room["wins0"]==1 and room["turn_user"]==b.id
    wait_until(room["starts_at"])
    room,_=good(b,room,long=True)
    wait_until(room["turn_deadline"])
    room=a.state(room)
    assert room["phase"]=="final"and room["wins0"]==room["wins1"]==1
    assert stamp(room["ends_at"])-stamp(room["starts_at"])==10
    wait_until(room["starts_at"])
    room,_=good(a,room)
    assert b.state(room)["score0"]==-1
    wait_until(room["ends_at"])
    result=a.state(room)
    assert result["status"]=="finished"and result["winner"]==0 and result["wins0"]==2
    print("PASS: critical attack, opposite round wins, synchronized 10-second final and result",flush=True)

    room=pair(a,b,"throne")
    room,_=good(a,room,long=True)
    wait_until(room["turn_deadline"]);room=a.state(room)
    assert room["phase"]=="castles"and room["wins0"]==1
    assert {p["id"]for p in room["players"]}=={a.id,b.id}
    wait_until(room["starts_at"])
    room,_=good(b,room,target=1)
    wait_until(room["ends_at"]);room=a.state(room)
    assert room["phase"]=="mind"and room["wins0"]==room["wins1"]==1
    assert {p["id"]for p in room["players"]}=={a.id,b.id}
    wait_until(room["starts_at"]);room,_=good(a,room)
    wait_until(room["ends_at"]);result=a.state(room)
    assert result["status"]=="finished"and result["winner"]==0 and result["wins0"]==2
    print("PASS: same opponents across all three games and best-of-three personal series (club crown is separate)",flush=True)

def main():
    clients=[];cleanup=[];success=False
    try:
        # A permission response proves the RPC exists without creating or reading any room.
        for attempt in range(36):
            try: http("/rest/v1/rpc/tahti_arena_state_v1",{"p_room_id":str(uuid.uuid4())})
            except RpcError as e:
                if e.status!=404: break
            if attempt==35: raise RuntimeError("Circuit schema is not deployed")
            time.sleep(5)
        for i in range(3):
            client=Client();clients.append(client)
            client.rpc("complete_profile_identity_v2",p_display_name="ArenaQA"+uuid.uuid4().hex[:10],p_gender="erkek")
        for client in clients:
            try:
                client.rpc("tahti_world_feed_v1")
            except RpcError as exc:
                assert exc.detail=="world_membership_required", "Unexpected world feed response"
            else:
                raise AssertionError("Temporary guest could access world conversation")
        print("PASS: 3 guest accounts denied world feed",flush=True)
        run(*clients);success=True
    finally:
        for client in clients:
            try:
                response=http("/functions/v1/delete-account",{},client.token)
                if not response.get("deleted"): raise RuntimeError("Cleanup not confirmed")
            except Exception: cleanup.append(client.id)
        report={"source":os.environ.get("GITHUB_SHA"),"passed":success,"temporary_accounts_removed":len(clients)-len(cleanup),"cleanup_required":cleanup}
        Path("Arena-Live-Report.json").write_text(json.dumps(report,indent=2))
        if cleanup: raise RuntimeError("Temporary QA cleanup needs attention: "+",".join(cleanup))
        print("QA temporary accounts removed: "+str(len(clients)),flush=True)
if __name__=="__main__": main()
