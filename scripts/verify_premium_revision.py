"""Exercise production AI play and board controls on Android, with synthetic QA profiles only."""
import re
import time
import subprocess
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path
from verify_son_harf import adb, await_ui, tap, spell, capture, named, open_room
from verify_circuit import open_stage, rgb_rows, rack_spell


def tr_lower(text):
    return text.translate(str.maketrans("Iİ", "ıi")).lower()


def tr_upper(text):
    return text.translate(str.maketrans("ıi", "Iİ")).upper()


def verify_club_and_collection():
    # The visible shortcut must work without scrolling over a game card.
    adb("shell", "input", "keyevent", "3"); time.sleep(2)
    adb("shell", "am", "force-stop", "com.sonharf.game")
    adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity", "--es", "review_stage", "home-light")
    nodes=await_ui("Yeni Oyun", "Oyunlarım", "Kulüp Merkezi", timeout=45)
    capture("revision-journey-home")
    tap(nodes, "Kulüp Merkezi")
    await_ui("Kulüp Merkezi", "KULÜP SAVAŞLARI · 5\'E 5", timeout=45)
    capture("revision-club-centre")
    print("PASS: actual home entry opens the club centre", flush=True)


def verify_ai():
    open_room("Kelime Atölyesi", theme="home-light")
    lobby = await_ui("AI İLE OYNA", "Serbest Antrenman", "1 dk", "2 dk", "3 dk", "5 dk", timeout=45)
    capture("revision-workshop-menu")
    tap(lobby, "AI İLE OYNA")
    setup = await_ui("ATÖLYE · AI RAKİP", "Rahat", "Dengeli", "Usta", "AI MAÇINI BAŞLAT", timeout=45)
    capture("revision-ai-setup")
    tap(setup, "Usta")
    tap(await_ui("AI MAÇINI BAŞLAT"), "AI MAÇINI BAŞLAT")
    started = time.monotonic()
    nodes = await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER",
                     "Kelimeler süre bitene kadar gizli.", timeout=45)
    rack = [n["content-desc"].split()[1].rstrip(",") for n in nodes if n.get("content-desc", "").startswith("Raftaki ")]
    assert len(rack) == 7, rack
    available = Counter(tr_lower("".join(rack)))
    words = Path("app/src/main/assets/dictionary/tr.txt").read_text().splitlines()
    choices = sorted({tr_lower(w.strip()) for w in words if 3 <= len(w.strip()) <= 7
                      and not Counter(tr_lower(w.strip())) - available}, key=lambda w: (len(w), w))
    assert choices, rack
    word = tr_upper(choices[0])
    assert not any(n.get("text", "").startswith("HEDEF ") for n in nodes), "Son Harf target leaked into mind phase"
    assert not named(nodes, "Q"), "Full keyboard is still present in Atölye"
    rack_nodes=[n for n in nodes if n.get("content-desc", "").startswith("Raftaki ")]
    # A full accessibility dump can take 10s on software GL. Reuse fixed physical
    # positions, including separate copies of a repeated letter, across both attempts.
    for attempt in range(2):
        used=set()
        for ch in word:
            i=next(i for i,v in enumerate(rack) if v==ch and i not in used)
            used.add(i)
            tap([rack_nodes[i]], rack_nodes[i]["content-desc"])
        tap(nodes, "GÖNDER")
        time.sleep(1.2)
        if attempt==0:
            capture("revision-ai-play")
    accepted = await_ui("Bu kelimeyi zaten kullandın.", word)
    # A duplicate rejection and exactly one word's points jointly verify the first
    # acceptance and ensure submitting it twice cannot increase the score.
    assert named(accepted, str(len(word) * 10)), "Accepted word did not earn provisional points"
    assert named(accepted, "?"), "AI score leaked before the end"
    capture("revision-ai-duplicate")
    # Let the actual production 60-second timer finish; do not inject a final score.
    deadline = started + 100
    result = None
    while time.monotonic() < deadline:
        nodes = await_ui("ATÖLYE · AI RAKİP", timeout=15)
        if named(nodes, "AI İLE RÖVANŞ"):
            result = nodes
            break
        time.sleep(2)
    assert result is not None, "AI round did not finish after its real deadline"
    assert not named(result, "Bu kelimeyi zaten kullandın."), "A typing error leaked into the final result"
    assert any(re.search(r"AI · Usta · [1-9]\d* kelime buldu", n.get("text", "")) for n in result), "AI never made a move"
    capture("revision-ai-result")
    tap(result, "AI İLE RÖVANŞ")
    fresh=await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER", "Kelimeler süre bitene kadar gizli.", timeout=45)
    rack=[n["content-desc"].split()[1].rstrip(",") for n in fresh if n.get("content-desc","").startswith("Raftaki ")]
    assert len(rack)==7
    sample="".join(rack[:3])
    selected=rack_spell(fresh,sample)
    tap(selected,"Seçili harf 1 "+sample[0])
    tap(await_ui(sample[1:], "TEMİZLE"), "TEMİZLE")
    fresh=await_ui("KELİMENİ KUR")
    shuffle=next(n for n in fresh if n.get("content-desc")=="Harfleri karıştır")
    coords=list(map(int,re.findall(r"\d+",shuffle["bounds"])))
    adb("shell","input","tap",str((coords[0]+coords[2])//2),str((coords[1]+coords[3])//2))
    mixed=await_ui("KELİMENİ KUR")
    rerack=[n["content-desc"].split()[1].rstrip(",") for n in mixed if n.get("content-desc","").startswith("Raftaki ")]
    assert sorted(rerack)==sorted(rack), "Shuffle changed the hand"
    print("PASS: real Atelier menu, three AI levels, seven-letter rack, accepted/duplicate words, hidden scores, full timed result and rematch", flush=True)


def verify_wood_actions():
    open_room("Kelime Kuşatması", theme="home-light")
    tap(await_ui("AI İLE OYNA"), "AI İLE OYNA")
    nodes = await_ui("Başlangıç mührü", "HAMLEYİ ONAYLA", timeout=50)
    if named(nodes, "Maskotu gizle"):
        tap(nodes, "Maskotu gizle")
        nodes = await_ui("Maskotu göster", "Başlangıç mührü")
    if named(nodes, "Skor ayrıntıları"):
        tap(nodes, "Skor ayrıntıları")
        tap(await_ui("TOPLAM", "KELİME", "KÜP", "Küçült"), "Küçült")
        nodes = await_ui("Başlangıç mührü", "HAMLEYİ ONAYLA")
    seal = named(nodes, "Başlangıç mührü")[0]
    x1,y1,x2,y2=map(int,re.findall(r"-?\d+",seal['bounds']))
    assert (x2-x1)*15/1080 >= .86, ('Board still letterboxed',seal['bounds'])
    rack=[n for n in nodes if n.get('content-desc','').startswith('Raftaki ')]
    letters=[n['content-desc'].split()[1].rstrip(',') for n in rack]
    available=Counter(tr_lower(''.join(letters)))
    choices=sorted({tr_lower(w.strip()) for w in Path('app/src/main/assets/dictionary/tr.txt').read_text().splitlines()
                    if 2<=len(w.strip())<=5 and not Counter(tr_lower(w.strip()))-available},key=lambda w:(len(w),w))
    assert choices, ('No opening word in test rack',letters)
    word=tr_upper(choices[0]);used=set()
    for offset,ch in enumerate(word):
        index=next(i for i,c in enumerate(letters) if c==ch and i not in used);used.add(index)
        a,b,c,d=map(int,re.findall(r"-?\d+",rack[index]['bounds']))
        adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.25)
        adb('shell','input','tap',str((x1+x2)//2+offset*(x2-x1)),str((y1+y2)//2));time.sleep(.25)
    controls=await_ui('HAMLEYİ ONAYLA')
    recording=subprocess.Popen(['adb','shell','screenrecord','--size','540x1200','--bit-rate','2500000','--time-limit','12','/sdcard/wood-actions.mp4'])
    try:
        time.sleep(.7);tap(controls,'HAMLEYİ ONAYLA')
        recording.wait(timeout=20)
        adb('pull','/sdcard/wood-actions.mp4','Game-revision-wood-actions-Android.mp4')
    finally:
        if recording.poll() is None: recording.terminate()
    nodes=await_ui('HAMLEYİ ONAYLA', timeout=45)
    assert named(nodes,'Başlangıç mührü '+word[0]), ('Opening was not committed',word)
    capture('revision-wood-actual-match')
    print('PASS: full-width wood board, score details, real dictionary word submitted and native action recording',word,flush=True)


def board_pref():
    result = subprocess.run(["adb", "shell", "run-as", "com.sonharf.game", "cat",
        "shared_prefs/word_siege_board_presentation.xml"], capture_output=True, timeout=20)
    if result.returncode:
        return True  # The preference has not been written on a fresh install.
    root = ET.fromstring(result.stdout)
    value = next((n.get("value") for n in root if n.get("name") == "companion_visible"), "true")
    return value == "true"


def board_frame(visible, name):
    # A moving native view makes UiAutomator traversal of the pan board unreliable.
    # Verify its actual pixels, in addition to the preference written by a real button tap.
    deadline = time.monotonic() + 18
    last = None
    while time.monotonic() < deadline:
        data = adb("exec-out", "screencap", "-p")
        width, height, bpp, rows = rgb_rows(data)
        assert (width, height) == (1080, 2400), (width, height)
        blue = 0
        for y in range(int(height * .12), int(height * .85), 4):
            for x in range(0, width, 4):
                r, g, b = rows[y][x*bpp:x*bpp+3]
                blue += r > 150 and b > 160 and g < 145 and r - g > 60 and b - g > 75
        last = blue
        if board_pref() == visible and (blue > 80 if visible else blue < 40):
            Path(f"Game-{name}-Android.png").write_bytes(data)
            return
        time.sleep(.6)
    raise AssertionError(("Rendered companion visibility did not match", visible, last, board_pref()))


def pan_toggle():
    # Find the actual gold eye icon. The toolbar moves when the board's presentation
    # changes, while traversing the animated native companion can stall UiAutomator.
    width, height, bpp, rows = rgb_rows(adb("exec-out", "screencap", "-p"))
    assert (width, height) == (1080, 2400), (width, height)
    bands = []
    start = None
    for y in range(int(height * .08), int(height * .45)):
        gold = 0
        for x in range(int(width * .73), int(width * .78), 2):
            r, g, b = rows[y][x*bpp:x*bpp+3]
            gold += r > 180 and g > 105 and b < 110 and r - g > 25
        if gold >= 3:
            if start is None:
                start = y
        elif start is not None:
            if 12 <= y - start <= 60:
                bands.append((start, y))
            start = None
    assert len(bands) == 1, ("Expected one real mascot toolbar icon", bands)
    top, bottom = bands[0]
    adb("shell", "input", "tap", str(int(width * .75)), str((top + bottom) // 2))
    time.sleep(.6)


def verify_board():
    open_stage("premium-board")
    time.sleep(3)
    if not board_pref():
        pan_toggle()
    board_frame(True, "revision-siege-original-obi")
    pan_toggle()
    board_frame(False, "revision-siege-clean")
    open_stage("premium-board")
    time.sleep(3)
    board_frame(False, "revision-siege-hidden-restored")
    pan_toggle()
    board_frame(True, "revision-siege-shown")
    pan_toggle()
    board_frame(False, "revision-siege-hidden-again")
    print("PASS: original Obi pixels, actual live-board toggle, fresh-process persistence, show and hide again", flush=True)
    # The other production board: an actual local AI practice, with the saved hidden preference.
    open_room("Kelime Kuşatması", theme="home-light")
    tap(await_ui("AI İLE OYNA", timeout=45), "AI İLE OYNA")
    practice = await_ui("ALIŞTIRMA", "Maskotu göster", "Başlangıç mührü", timeout=50)
    assert not named(practice, "Maskot")
    capture("revision-siege-ai-clean")
    # Its current button bounds come from the real stationary board hierarchy.
    tap(practice, "Maskotu göster")
    board_frame(True, "revision-siege-ai-obi")
    tap(practice, "Maskotu göster")  # Same unchanged toolbar position; now hides it.
    hidden = await_ui("Maskotu göster", "Başlangıç mührü")
    assert not named(hidden, "Maskot")
    rack = [n for n in hidden if n.get("content-desc", "").startswith("Raftaki ")]
    assert len(rack) == 7
    first = rack[0]["content-desc"]
    tap(hidden, first)
    tap(hidden, "Başlangıç mührü")
    placed = await_ui("Başlangıç mührü " + first.split()[-1], "GERİ AL")
    capture("revision-siege-ai-placement")
    tap(placed, "GERİ AL")
    tap(await_ui("Maskotu göster", "Başlangıç mührü"), "Maskotu göster")
    board_frame(True, "revision-siege-ai-restored")
    # Remove only the synthetic debug entitlement before legacy purchase/menu regressions.
    adb("shell", "input", "keyevent", "3")
    time.sleep(3)
    adb("shell", "am", "force-stop", "com.sonharf.game")
    adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity",
        "--es", "game_stage", "entry", "--ez", "clear_qa_mascot", "true")
    print("PASS: AI practice respects the preference, renders/hides Obi, places on the seal and undoes correctly", flush=True)


def verify_third_round():
    open_stage("third-round")
    end=time.monotonic()+45
    snapped=False
    while time.monotonic()<end:
        data=adb("logcat","-d","-s","RoundClockQA:I").decode(errors="replace")
        times=[(int(a),int(b)) for a,b in re.findall(r"prep=(\d+) turn=(\d+)",data)]
        if times and not snapped and 3<=times[-1][0]<=8:
            capture("revision-round-3-countdown")
            snapped=True
        if times and times[-1][0]==0 and times[-1][1]<15:
            break
        time.sleep(.35)
    assert snapped and len(times)>=6 and times[-1][0]==0 and times[-1][1]<15, times
    assert all(a>=b for a,b in zip(times,times[1:])),times
    assert all(t==15 for p,t in times if p>0),times
    capture("revision-round-3-turn")
    print("PASS: real-time third round countdown and player clock",times,flush=True)


def verify_duel():
    # On overloaded software renderers UiAutomator can return no hierarchy at all.
    # Retry a fresh debug room once only in that case. Visible wrong UI still fails.
    try:
        play_duel()
    except AssertionError as exc:
        if not exc.args or not isinstance(exc.args[0], tuple) or exc.args[0][-1] != []:
            raise
        print("No hierarchy from UiAutomator; verifying physical taps against debug fixture state", flush=True)
        verify_duel_without_hierarchy()


def verify_duel_without_hierarchy():
    # The debug fixture reports actual, current screen bounds measured by Compose.
    # No hard-coded coordinates or injected game input: ADB sends physical taps only.
    open_stage("arena")
    pid = adb("shell", "pidof", "com.sonharf.game").decode().strip()
    assert pid.isdigit(), pid

    def state(count, typed, required, mine, score, timeout=20):
        expected = f"count={count} input={typed} required={required} mine={str(mine).lower()} score={score}"
        end = time.monotonic() + timeout
        last = ""
        while time.monotonic() < end:
            log = adb("logcat", "-d", "--pid=" + pid, "-s", "DuelReviewQA:I").decode(errors="replace")
            lines = [line for line in log.splitlines() if "count=" in line]
            last = lines[-1].split("count=", 1)[-1] if lines else ""
            if last and "count=" + last == expected:
                return
            time.sleep(.3)
        raise AssertionError(("Duel state did not match after a physical tap", expected, last))

    state(1, "", "M", True, 0)
    frame = adb("exec-out", "screencap", "-p")
    width, height, _, _ = rgb_rows(frame)
    assert (width, height) == (1080, 2400), (width, height)
    Path("Game-revision-son-harf-Android.png").write_bytes(frame)
    def press_measured(key):
        end = time.monotonic() + 15
        while time.monotonic() < end:
            log = adb("logcat", "-d", "--pid=" + pid, "-s", "DuelKeyBoundsQA:I").decode(errors="replace")
            # The latest measurement is used for this exact key. Preserve a strict screen-bound
            # check, so an absent or clipped control fails rather than tapping elsewhere.
            hits = re.findall(r"key=" + re.escape(key) + r" box=(\d+),(\d+),(\d+),(\d+)", log)
            if hits:
                x, y, x2, y2 = map(int, hits[-1])
                assert 0 <= x < x2 <= width and 0 <= y < y2 <= height, (key, hits[-1])
                adb("shell", "input", "tap", str((x+x2)//2), str((y+y2)//2))
                return
            time.sleep(.3)
        raise AssertionError(("No measured physical key bounds", key))
    typed = ""
    for letter in "MASA":
        press_measured(letter)
        typed += letter
        state(1, typed, "M", True, 0)
    capture("revision-son-harf-typed")
    press_measured("submit")
    state(2, "", "A", False, 12)
    capture("revision-son-harf-transfer")
    state(3, "", "I", True, 12, timeout=35)
    capture("revision-son-harf-return")
    print("PASS: physical keyboard taps, accepted MASA, score, rival turn and ARI return (debug fixture)", flush=True)


def play_duel():
    open_stage("arena")
    time.sleep(3)
    nodes = await_ui("KALEM", "Hedef M", "HAMLE SIRASI SENDE", "GÖNDER", timeout=45)
    capture("revision-son-harf")
    tap(spell(nodes, "MASA"), "GÖNDER")
    time.sleep(1.6)
    capture("revision-son-harf-transfer")
    await_ui("ARI", "Hedef I", "HAMLE SIRASI SENDE", timeout=45)
    print("PASS: Son Harf arena and real key submission", flush=True)


if __name__ == "__main__":
    adb("logcat", "-c")
    failures = []
    for check in (verify_board, verify_ai, verify_wood_actions, verify_club_and_collection, verify_duel, verify_third_round):
        try:
            check()
        except Exception as exc:
            capture("revision-" + check.__name__ + "-failure")
            failures.append((check.__name__, repr(exc)))
            print("FAIL:", check.__name__, repr(exc), flush=True)
    runtime = adb("logcat", "-d", "-s", "AndroidRuntime:E", "ObiGlass:W")
    Path("Game-revision-runtime.log").write_bytes(runtime)
    assert b"FATAL EXCEPTION" not in runtime and b"compatible orb material" not in runtime, runtime
    assert not failures, failures
