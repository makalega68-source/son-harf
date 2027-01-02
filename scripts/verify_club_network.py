"""Ten distinct JWT-authenticated HTTP sessions against disposable PostgREST.
CI only; no live Supabase hostname, service role, player or purchased data.
"""
import base64
import concurrent.futures
from datetime import datetime
import hashlib
import hmac
import json
import os
import re
import time
import urllib.error
import urllib.request
import uuid
from collections import Counter
from pathlib import Path

URL="http://127.0.0.1:18765"
SECRET=os.environ["QA_JWT_SECRET"].encode()
IDS=[str(uuid.UUID(int=i+10001)) for i in range(11)]
WORDS=("kalem","elma","merak","kira","sanat","sakat","kare","alem","masal")
RICH_QA=os.getenv("GITHUB_REF_NAME")=="codex/kt77-native-restoration-20270102"
if RICH_QA:
    WORDS=tuple(sorted({w for w in Path("app/src/main/assets/dictionary/tr.txt").read_text().splitlines()
                        if 3<=len(w)<=7 and re.fullmatch(r"[a-zçğıöşü]+",w)},key=lambda w:(-len(w),w)))

def b64(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()

def token(user):
    header=b64(b'{"alg":"HS256","typ":"JWT"}')
    claims=b64(json.dumps({"role":"authenticated","sub":user,"exp":int(time.time())+600},separators=(",",":")).encode())
    data=header+"."+claims
    return data+"."+b64(hmac.new(SECRET,data.encode(),hashlib.sha256).digest())

class RpcError(Exception):
    def __init__(self,code,message):
        self.code=code;self.message=message
        super().__init__(f"{code}: {message}")

class Actor:
    def __init__(self,user):
        self.user=user
        self.jwt=token(user)
    def rpc(self,name,**params):
        req=urllib.request.Request(URL+"/rpc/"+name,data=json.dumps(params).encode(),headers={
            "Content-Type":"application/json","Authorization":"Bearer "+self.jwt},method="POST")
        try:
            with urllib.request.urlopen(req,timeout=15)as res:
                raw=res.read();return json.loads(raw)if raw else None
        except urllib.error.HTTPError as err:
            try: data=json.load(err)
            except Exception: data={}
            raise RpcError(err.code,data.get("message","") if isinstance(data,dict)else "") from None
    def state(self,room):
        return self.rpc("tahti_arena_state_v1",p_room_id=room)

def verify_world():
    actors=[Actor(uid) for uid in IDS]
    request=str(uuid.uuid4())
    def replay(_):
        return actors[0].rpc("tahti_world_send_v1",p_body="  Merhaba   dünya  ",p_request_id=request)
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        ids=list(pool.map(replay,range(8)))
    assert len(set(ids))==1 and ids[0]
    def write(i):
        return actors[i].rpc("tahti_world_send_v1",p_body="Selam "+str(i),p_request_id=str(uuid.uuid4()))
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        assert len(set(pool.map(write,range(1,11))))==10
    for i,actor in enumerate(actors):
        feed=actor.rpc("tahti_world_feed_v1")
        visible={row["sender_id"] for row in feed}
        expected=set(IDS)
        if i in (0,10): expected.remove(IDS[10-i])
        assert visible==expected and len(feed)==len(expected)
        assert all(set(row)=={"sender_id","id","body","display_name","created_at"} for row in feed)
        assert all(row["body"]=="Merhaba dünya" for row in feed if row["sender_id"]==IDS[0])
    for body,key,error in [("   ",str(uuid.uuid4()),"chat_invalid_text"),
                           ("x"*301,str(uuid.uuid4()),"chat_invalid_text"),
                           ("changed",request,"chat_request_conflict"),
                           ("Merhaba dünya",str(uuid.uuid4()),"chat_rate_limited")]:
        try:
            actors[0].rpc("tahti_world_send_v1",p_body=body,p_request_id=key)
        except RpcError as exc:
            assert error in exc.message,exc
        else: raise AssertionError(error)
    print("PASS world feed: 11 sessions, replay, parallel send, two-way blocks, validation")
    return {"sessions":11,"parallel_retries":8,"passed":True}

def verify():
    actors=[Actor(uid)for uid in IDS]
    a,b=actors[0],actors[5]
    club_a=a.rpc("create_club_v1",p_name="Isolated North",p_tag="QAN",p_description="CI only")
    club_b=b.rpc("create_club_v1",p_name="Isolated South",p_tag="QAS",p_description="CI only")
    assert club_a!=club_b
    for index,x in enumerate(actors[:10]):
        if index not in (0,5):
            assert x.rpc("join_club_v1",p_club_id=club_a if index<5 else club_b)==(club_a if index<5 else club_b)
    a.rpc("set_my_club_emblem_v1",p_symbol="castle",p_tone="forest")
    b.rpc("set_my_club_emblem_v1",p_symbol="bolt",p_tone="ocean")
    room=a.rpc("tahti_arena_open_v1",p_format="clubs",p_language="tr",p_public=False,p_region=4)
    rid=room["id"];code=room["code"]
    assert room["status"]=="waiting"
    # Wait until eight additional distinct authenticated sessions have joined.
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        snapshots=list(pool.map(lambda x:x.rpc("tahti_arena_join_v1",p_code=code),actors[1:9]))
    assert all(s["status"]=="waiting" for s in snapshots)
    outsider=actors[-1]
    try:
        outsider.rpc("tahti_arena_join_v1",p_code=code)
        raise AssertionError("Clubless outsider joined")
    except RpcError as e:
        assert "circuit_club_required" in e.message,e
    room=actors[9].rpc("tahti_arena_join_v1",p_code=code)
    assert room["status"]=="playing" and len(room["players"])==10
    assert Counter(p["side"]for p in room["players"])=={0:5,1:5}
    assert {p["id"]for p in room["players"]}==set(IDS[:10])
    start=datetime.fromisoformat(room["starts_at"].replace("Z","+00:00")).timestamp()
    end=datetime.fromisoformat(room["ends_at"].replace("Z","+00:00")).timestamp()
    assert end-start==120
    time.sleep(max(0,start-time.time())+.3)
    rack=Counter(room["letters"])
    fits=[w for w in WORDS if not Counter(w)-rack]
    if RICH_QA:
        assert len(fits)>=30 and len(room["letters"])==7
        assert a.state(rid)["letters"]==b.state(rid)["letters"]==room["letters"]
        print("PASS live isolated 5+5 shared canonical rich rack:",len(fits),"valid choices",flush=True)
    word=fits[0]
    # Distinct JWTs submit in parallel. If a prior concurrent attack captures a
    # target, reread its actual ownership and retry a different hostile castle.
    def attack(x):
        for _ in range(10):
            state=x.state(rid)
            assert state["ends_at"]==room["ends_at"]
            side=state["my_side"]
            targets=[c for c in state["castles"] if c["owner"]!=side]
            if not targets:
                # The whole map is owned temporarily. A valid defense qualifies.
                targets=[c for c in state["castles"]if c["owner"]==side and c["health"]<100]
                defense=True
            else: defense=False
            if not targets:
                time.sleep(.15);continue
            target=min(targets,key=lambda c:c["health"])["slot"]
            rid_request=str(uuid.uuid4())
            args=dict(p_room_id=rid,p_word=word,p_request_id=rid_request,p_phase_no=room["phase_no"],p_target=target,p_defense=defense)
            try:
                result=x.rpc("tahti_arena_submit_v1",**args)
                assert result["accepted"] is True
                repeat=x.rpc("tahti_arena_submit_v1",**args)
                assert repeat["accepted"] is True
                return x.user
            except RpcError as e:
                if not any(code in e.message for code in ("circuit_attack_enemy_castle","circuit_defend_own_castle","circuit_castle_full")):raise
        raise AssertionError("Concurrent move could not be committed")
    with concurrent.futures.ThreadPoolExecutor(max_workers=10)as pool:
        accepted=list(pool.map(attack,actors[:10]))
    assert set(accepted)==set(IDS[:10])
    state=a.state(rid)
    assert state["score0"]==len(word)*50 and state["score1"]==len(word)*50
    assert len(state["words"])==10 and len({w["user_id"]for w in state["words"]})==10
    assert sum(c["captures"]for c in state["castles"])>0
    try:
        outsider.state(rid);raise AssertionError("Outsider read private club room")
    except RpcError as e: assert "circuit_not_participant" in e.message,e
    # One departure must not forfeit a team; when *all* five leave, rival wins.
    a.rpc("tahti_arena_leave_v1",p_room_id=rid)
    assert b.state(rid)["status"]=="playing"
    for x in actors[1:5]:x.rpc("tahti_arena_leave_v1",p_room_id=rid)
    result=b.state(rid)
    assert result["status"]=="finished" and result["winner"]==1
    assert result["reward_reason"]=="awarded",result.get("reward_reason")
    mapping=b.rpc("tahti_club_war_map_v1")
    region=next(r for r in mapping["regions"]if r["region"]==4)
    assert region["owner"]==club_b and region["symbol"]=="bolt"
    throne=b.rpc("tahti_club_throne_v1")
    assert any(r["club_id"]==club_b and r["wins"]==1 for r in throne["standings"])
    for i,member in enumerate(actors[:10]):
        assert member.rpc("tahti_club_keep_v1")=={"club_id":club_a if i<5 else club_b,"wins":int(i>=5)}
    try:
        outsider.rpc("tahti_club_keep_v1")
        raise AssertionError("Non-member accessed a keep")
    except RpcError as exc:
        assert "club_membership_required" in exc.message,exc
    print("PASS: both clubs see only their own awarded keep wins, non-member excluded")
    print("PASS: 10 independent authenticated REST sessions, 5+5 roster, ten parallel unique moves, exact score/retry, outsider privacy, surrender, region/crest and club throne")
    return {"passed":True,"distinct_sessions":10,"accepted_moves":len(accepted),"seconds":120,"namespace":"isolated CI PostgREST (not physical devices or hosted production)"}

if __name__=="__main__":
    report={"passed":False}
    try:
        world=verify_world()
        report=verify()
        report['world_chat']=world
    finally:
        Path("Club-Network-Acceptance.json").write_text(json.dumps(report,indent=2))
