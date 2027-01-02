"""Internal debug Android QA: current V77 navigation and actual local game controls.
A fresh emulator and synthetic debug screens, not live accounts or a release APK.
"""
from collections import Counter
from pathlib import Path
import sys
import time
import re
from verify_signed_startup import adb, launch, OUTPUT
from verify_son_harf import await_ui, capture, tap, named, read_screen
from verify_premium_revision import verify_duel_without_hierarchy, verify_third_round

PACKAGE = "com.sonharf.game"
WORDS = set(Path("app/src/main/assets/dictionary/tr.txt").read_text().splitlines())

def tr_lower(text):
    return text.translate(str.maketrans("Iİ", "ıi")).lower()

def tr_upper(text):
    return text.translate(str.maketrans("ıi", "Iİ")).upper()

def open_fixture(stage, *labels, route="review_stage", language="tr"):
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.UiScreenshotActivity",
        "--es", route, stage, "--es", "qa_language", language)
    nodes = await_ui(*labels, timeout=60)
    time.sleep(.55)
    capture("restoration-" + stage + ("-en" if language=="en" else ""))
    print("PASS debug fixture", route, stage, flush=True)
    return nodes

def open_catalogue():
    home = open_fixture("home-light", "Son Harf oyna", "Oyunlar")
    tap(home, "Oyunlar")
    nodes = await_ui("Ana oyunlar", "Son Harf", "Takım", timeout=50)
    capture("restoration-game-catalogue")
    return nodes

def tap_in_catalogue(nodes, label):
    for _ in range(7):
        if named(nodes, label):
            tap(nodes, label)
            return
        adb("shell", "input", "swipe", "420", "1700", "420", "740", "450")
        try:
            nodes = read_screen()
        except Exception:
            nodes = []
    raise AssertionError(("Missing current catalogue game", label))

def rack_nodes(nodes):
    result = [n for n in nodes if n.get("content-desc", "").startswith("Raftaki ")]
    assert len(result) == 7, [n.get("content-desc") for n in result]
    return result, [n["content-desc"].split()[1].rstrip(",") for n in result]

def valid_options(letters, min_length):
    available = Counter(tr_lower("".join(letters)))
    return sorted({w for w in WORDS if min_length <= len(w) <= 7 and Counter(w) <= available},
        key=lambda w: (len(w), w))

def verify_workshop():
    # An actual production Workshop AI screen, without a seeded/rack override.
    setup = open_fixture("workshop-ai", "ATÖLYE · AI RAKİP", "Usta", route="game_stage")
    tap(setup, "Usta")
    tap(await_ui("AI MAÇINI BAŞLAT", timeout=45), "AI MAÇINI BAŞLAT")
    time.sleep(3.5)
    nodes = await_ui("AKIL SAVAŞI", "KELİMEYİ BAS", "Alttan en az 3 harf seç", timeout=25)
    tiles, letters = rack_nodes(nodes)
    options = valid_options(letters, 3)
    assert len(options) >= 20, (letters, len(options))
    word = tr_upper(options[0])
    for attempt in range(2):
        used = set()
        for ch in word:
            i = next(i for i, c in enumerate(letters) if c == ch and i not in used)
            used.add(i)
            tap([tiles[i]], tiles[i]["content-desc"])
        tap(nodes, "KELİMEYİ BAS")
        time.sleep(1)
    accepted = await_ui("Bu kelimeyi zaten kullandın.", "1 kelime", "?", timeout=20)
    assert named(accepted, str(len(word) * 10)), "Accepted word's points missing"
    capture("restoration-workshop-duplicate")
    result = await_ui("AI İLE RÖVANŞ", timeout=100)
    assert any(re.search(r"AI · Usta · [1-9]\d* kelime buldu", n.get("text", "")) for n in result)
    capture("restoration-workshop-result")
    tap(result, "AI İLE RÖVANŞ")
    fresh = await_ui("AKIL SAVAŞI", "KELİMEYİ BAS", "Alttan en az 3 harf seç", timeout=40)
    _, new_letters = rack_nodes(fresh)
    assert Counter(new_letters) != Counter(letters), "Repeated rack after rematch"
    assert len(valid_options(new_letters, 3)) >= 20
    capture("restoration-workshop-rematch")
    print("PASS actual local AI: rich rack, accepted word, duplicate rejection, timer, AI result, different rematch rack", flush=True)

def verify_siege():
    nodes = open_catalogue()
    tap_in_catalogue(nodes, "Kelime Kuşatması")
    tap(await_ui("AI İLE OYNA", timeout=50), "AI İLE OYNA")
    nodes = await_ui("Başlangıç mührü", "HAMLEYİ ONAYLA", timeout=60)
    if named(nodes, "ATLA"):
        tap(nodes, "ATLA")
        nodes = await_ui("Başlangıç mührü", "HAMLEYİ ONAYLA", timeout=30)
    tiles, letters = rack_nodes(nodes)
    options = valid_options(letters, 2)
    assert len(options) >= 12 and sum(len(w)>=3 for w in options) >= 4, (letters, len(options))
    word = tr_upper(next(w for w in options if 3 <= len(w) <= 5))
    seal = named(nodes, "Başlangıç mührü")[0]
    x1,y1,x2,y2 = map(int, re.findall(r"-?\d+", seal["bounds"]))
    used = set()
    for offset, ch in enumerate(word):
        i = next(i for i,c in enumerate(letters) if c == ch and i not in used)
        used.add(i)
        tap([tiles[i]], tiles[i]["content-desc"])
        adb("shell", "input", "tap", str((x1+x2)//2 + offset*(x2-x1)), str((y1+y2)//2))
    tap(await_ui("HAMLEYİ ONAYLA", timeout=35), "HAMLEYİ ONAYLA")
    await_ui("Başlangıç mührü " + word[0], timeout=45)
    capture("restoration-siege-move")
    print("PASS actual local siege: rich rack and center opening accepted", flush=True)

def verify_catalogue():
    catalogue = open_catalogue()
    tap(catalogue, "Takım")
    await_ui("Kulüp Savaşı", timeout=45)
    capture("restoration-team-filter")
    print("PASS catalogue section and working team filter", flush=True)

def verify_premium_daily():
    # Exercise the real offline puzzle controls in a separate debug user/archive.
    nodes = open_fixture("daily-missing", "Kayıp Harf", "Kontrol et", route="game_stage")
    labels = [n["content-desc"] for n in nodes if n.get("content-desc", "").startswith("Harf seç: ")]
    assert len(labels) == 4, labels
    tap(nodes, labels[0])
    await_ui("Seçimin: " + labels[0].split(": ")[1], timeout=12)
    tap(await_ui("Sil", timeout=12), "Sil")
    nodes = await_ui("Kontrol et", timeout=12)
    tap(nodes, labels[1])
    tap(await_ui("Kontrol et", timeout=12), "Kontrol et")
    result=await_ui("Sonraki", timeout=25)
    assert any(n.get("text","").startswith(("Doğru!","Doğru kelime:")) for n in result)
    capture("restoration-daily-missing-result")
    tap(result,"Sonraki")
    await_ui("2 / 5",timeout=25)
    open_fixture("daily-shuffle","Harf Karışıklığı","Kontrol et",route="game_stage")
    open_fixture("daily-memory","Hafıza Turu","Kelimeye 4 saniye bak, sonra hatırla.",route="game_stage")
    await_ui("Kontrol et",timeout=20)
    capture("restoration-daily-memory-input")
    open_fixture("daily-missing","Missing Letter","Check",route="game_stage",language="en")
    open_fixture("daily-cipher","KELİME AVI","TAHMİN",route="game_stage")
    print("PASS actual local daily puzzle choose, clear, submit, feedback, next, TR/EN and three distinct daily art screens; cipher fixture",flush=True)

def verify_result_art():
    open_fixture("result-light-win","Zafer","Zafer maskotu","Yeniden oyna",route="game_stage")
    open_fixture("result-light-lose","Yenilgi","Yenilgi maskotu","Yeniden oyna",route="game_stage")
    open_fixture("result-full-win","Zafer","Yeniden oyna",route="game_stage")
    await_ui("Zafer maskotu",timeout=25)
    capture("restoration-result-video-released")
    print("PASS result static fallback for both outcomes, full mode finishes to same original art; no release APK",flush=True)

def verify_audio_preferences():
    # Accessible real settings controls and persistence; does not claim audible playback
    # (the CI emulator runs without an audio output device).
    labels = ("Müzik", "Ses efektleri", "Titreşim")
    def switch_nodes():
        nodes = await_ui(*labels, timeout=30)
        found = {label: next((n for n in named(nodes,label) if n.get("checkable")=="true"),None)
                 for label in labels}
        assert all(found.values()), found
        return found
    def values(nodes):
        return {label: node.get("checked")=="true" for label,node in nodes.items()}
    open_fixture("audio-settings", *labels)
    initial = values(switch_nodes())
    expected = dict(initial)
    try:
        for label in labels:
            tap([switch_nodes()[label]],label)
            expected[label] = not expected[label]
            assert values(switch_nodes()) == expected
        open_fixture("audio-settings", *labels)
        assert values(switch_nodes()) == expected
        capture("restoration-audio-preferences")
    finally:
        for label in labels:
            nodes = switch_nodes()
            if values(nodes)[label] != initial[label]:
                tap([nodes[label]],label)
    assert values(switch_nodes()) == initial
    print("PASS independent audio and vibration preferences persist across restart (silent emulator)",flush=True)

def verify_obi():
    open_fixture("obi-materials", "GPU", "Uyumlu çizim", route="game_stage")

if __name__ == "__main__":
    apk = Path(sys.argv[1])
    assert apk.is_file()
    OUTPUT.mkdir(exist_ok=True)
    adb("wait-for-device")
    adb("install", "-r", "-t", str(apk), timeout=180)
    adb("logcat", "-b", "crash", "-c")
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    adb("shell", "wm", "dismiss-keyguard")
    try:
        failures = []
        # Do not hide failures or skip the remaining independent screens if the
        # emulator's launcher or app cold restart fails. Retain both outcomes.
        for label in ("debug-first", "debug-cold-restart"):
            try:
                launch(label)
            except Exception as error:
                failures.append((label, repr(error)))
                print("FAIL", label, repr(error), flush=True)
            finally:
                adb("shell", "am", "force-stop", PACKAGE)
                time.sleep(2)
        for check in (verify_obi, verify_catalogue, verify_premium_daily, verify_result_art, verify_audio_preferences, verify_workshop, verify_siege, verify_duel_without_hierarchy, verify_third_round):
            try:
                check()
            except Exception as error:
                capture("restoration-" + check.__name__ + "-failure")
                failures.append((check.__name__, repr(error)))
                print("FAIL", check.__name__, repr(error), flush=True)
        assert not failures, failures
    finally:
        crash = adb("logcat", "-b", "crash", "-d")
        Path("restoration-runtime-crash.log").write_bytes(crash)
        assert not crash, crash.decode(errors="replace")
