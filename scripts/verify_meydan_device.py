"""Exercise the real practice menu and activity in the instrumentable debug APK."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET

OUT = pathlib.Path("device")
OUT.mkdir(exist_ok=True)
APP = "com.sonharf.game"

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=45)

def shell(*args):
    return adb("shell", *map(str,args)).decode("utf-8", "replace")

def resumed():
    return next((s for s in shell("dumpsys", "activity", "activities").splitlines()
                 if "ResumedActivity" in s and APP in s), "")

def until(check, hint, limit=38):
    expire = time.monotonic()+limit
    while time.monotonic()<expire:
        if check(): return
        time.sleep(.7)
    raise RuntimeError(hint+" "+resumed())

def shot(name):
    data=adb("exec-out","screencap","-p")
    assert data.startswith(b"\x89PNG") and len(data)>10000, (name,len(data))
    (OUT/(name+".png")).write_bytes(data)
    print("capture",name,len(data),flush=True)

def stage(label):
    shell("am","force-stop",APP)
    shell("am","start","-W","-n",APP+"/.UiScreenshotActivity","--es","game_stage",label,"--es","theme_review","petrol")
    time.sleep(14 if label in ("circuit-castle-motion","forge-model","circuit-mind") else 6)
    until(lambda:"UiScreenshotActivity" in resumed(),label)
    shot(label)
    if label in ("circuit-castle-motion","forge-model","circuit-mind"):
        (OUT/(label+".log")).write_bytes(adb("logcat","-d","-v","brief","CircuitScene:I","Filament:E","AndroidRuntime:E","*:S"))

def log():
    return adb("logcat","-d","-v","brief","KaleMeydani:I","godot:I","AndroidRuntime:E","*:S").decode("utf-8","replace")

def play():
    # Fresh API 35 emulator images show Android's one-time "Viewing full screen"
    # education window. It swallows Back even though it lets letter touches through.
    shell("settings","put","secure","immersive_mode_confirmations","confirmed")
    stage("practice-gallery")
    main=shell("pidof",APP).strip()
    shell("uiautomator","dump","/sdcard/kt-window.xml")
    tree=ET.fromstring(shell("cat","/sdcard/kt-window.xml"))
    card=next(n for n in tree.iter() if any(s in (n.get("text","")+n.get("content-desc","")) for s in ["Kale Meydanı","Savaşa gir"]))
    x,y,r,b=map(int,re.findall(r"\d+",card.get("bounds")))
    w,h=map(int,re.findall(r"(\d+)x(\d+)",shell("wm","size"))[-1])
    for attempt in (1,2):
        adb("logcat","-c")
        shell("input","tap",(x+r)//2,(y+b)//2)
        until(lambda:"MeydanActivity" in resumed(),"No arena")
        until(lambda:"MEYDAN_READY" in log(),"No Godot frame",60)
        assert shell("pidof",APP+":meydan").strip() not in ("",main), "Expected isolated engine"
        time.sleep(6)
        if "immersivemodeconfirmation" in shell("dumpsys","window","windows").lower():
            # Fallback for images where SystemUI read its settings at boot.
            # The same point is inert scenery if the bubble disappeared already.
            shell("input","tap",round(w*.855),round(h*.265))
            time.sleep(1.5)
        shot("field"+str(attempt))
        if attempt==1:
            # 540 units wide with canvas_items / expand. The input panels hug the bottom.
            safe=min(43,max(0,540*h/w-960))
            for k in range(5):
                shell("input","tap",round((54+k*72)*w/540),round(h-(132+safe)*w/540))
                until(lambda: "selected="+str(k+1) in log(),"Letter selection "+str(k+1),16)
            time.sleep(1.5)
            shot("word")
            shell("input","tap",round(.54*w),round(h-(50+safe)*w/540))
            until(lambda:"MEYDAN_COMMAND" in log(),"First command not accepted",20)
            time.sleep(2)
            shot("archer")
            # Tap the actual pause icon, then the in-game Return to menu action.
            top=min((540*h/w-960-safe)*.29,38)
            before=log().count("MEYDAN_TOUCH")
            shell("input","tap",round(504*w/540),round((31+top)*w/540))
            until(lambda:log().count("MEYDAN_TOUCH")>before,"Pause tap not received",10)
            time.sleep(2)
            assert "MeydanActivity" in resumed(),"Pause should stay in the live game"
            shot("pause")
            shell("input","tap",w//2,round(h/2+(129-safe*.5)*w/540))
        else:
            # Back from a fresh round exits directly.
            shell("input","keyevent","4")
        until(lambda:"UiScreenshotActivity" in resumed(),"Did not return")
        assert main==shell("pidof",APP).strip(),"Lost main process"
        # Wait for the composited activity transition as well as the activity state.
        time.sleep(7)
        shot("return"+str(attempt))
        (OUT/("session%d.log"%attempt)).write_text(log())
    print("PASS - two entries, command, pause, resume host with unchanged PID",flush=True)

adb("logcat","-b","crash","-c")
failed=[]
try:
    play()
except Exception as e:
    print("FAILED",e,flush=True)
    failed.append(str(e))
    (OUT/"failed.log").write_text(log())
    (OUT/"failed.png").write_bytes(adb("exec-out","screencap","-p"))
def nodes():
    shell("uiautomator","dump","/sdcard/kt-76.xml")
    return list(ET.fromstring(shell("cat","/sdcard/kt-76.xml")).iter("node"))

def label(n):
    return n.get("text","")+" "+n.get("content-desc","")

def pick(items, text):
    ns=[n for n in items if text.casefold() in label(n).casefold()]
    if not ns: raise RuntimeError("Missing "+text+" "+str([label(n)[:36] for n in items if label(n).strip()][:26]))
    n=ns[0]
    x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds")))
    return ((x+r)//2,(y+b)//2)

def click(point,wait=0.35):
    shell("input","tap",*point)
    time.sleep(wait)

def guild():
    stage("guild-76")
    click(pick(nodes(),"Taç Kalesi"),1.5)
    shot("keep5")
    assert any("Ön izleme" in label(n) for n in nodes())
    stage("personal-village")
    click(pick(nodes(),"Evimi düzenle"),1)
    shot("village76")
    options=nodes()
    click(pick(options,"Çatı"))
    click(pick(options,"Sancak ·"))
    click(pick(options,"Geceye geç"),1.5)
    shot("styled")
    assert any("Gündüze geç" in label(n) for n in nodes())
    print("PASS Guild preview and local customization",flush=True)

def press():
    stage("press-76")
    click(pick(nodes(),"MAÇINI BAŞLAT"),5.8)
    shot("empty")
    letter_nodes=nodes()
    pts={a:pick(letter_nodes,"Raftaki "+a+",") for a in "KALEM"}
    for a in "KAM": click(pts[a])
    click(pick(nodes(),"Seçili harf 3 M"))
    shot("removed")
    for a in "LEM": click(pts[a])
    time.sleep(.8)
    shot("typed")
    click(pick(nodes(),"KELİMEYİ BAS"),1.2)
    shot("saved")
    after=nodes()
    assert any("KALEM" in label(n) and "+50" in label(n) for n in after), [label(n) for n in after if label(n).strip()][:35]
    print("PASS Workshop AI KALEM +50 and tile removal",flush=True)
    for a in "KALEM": click(pts[a],.18)
    click(pick(nodes(),"KELİMEYİ BAS"),.6)
    # Android may return the accessibility tree immediately before the new
    # frame is committed. Read the result, never resubmit the move on a retry.
    def duplicate_feedback():
        current=[label(n) for n in nodes()]
        return (any("zaten kullandın" in v for v in current) and
                any("KALEM" in v and "+50" in v for v in current) and
                any("1 kelime" in v for v in current) and
                any(v.strip()=="50" for v in current))
    until(duplicate_feedback,"Second KALEM must show a warning, exactly 1 accepted word and 50 points",13)
    shot("duplicate")
    print("PASS duplicate rejected, still one accepted word and 50 points",flush=True)

for scenario in (guild,press):
    try: scenario()
    except Exception as e:
        print("FAILED",scenario.__name__,e,flush=True)
        failed.append(str(e))
        shot(scenario.__name__+"-failure")
for label in ("circuit-mind","kale-atelier","forge-model"):
    try: stage(label)
    except Exception as e:
        print("FAILED",e,flush=True)
        failed.append(str(e))
crashes=adb("logcat","-b","crash","-d")
(OUT/"crash.log").write_bytes(crashes)
if failed or b"com.sonharf.game" in crashes: raise SystemExit(1)
