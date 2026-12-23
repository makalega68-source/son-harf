"""Exercise production AI play and board controls on Android, with synthetic QA profiles only."""
import re
import time
from collections import Counter
from pathlib import Path
from verify_son_harf import adb, await_ui, tap, spell, capture, named, open_room
from verify_circuit import open_stage


def tr_lower(text):
    return text.translate(str.maketrans("Iİ", "ıi")).lower()


def tr_upper(text):
    return text.translate(str.maketrans("ıi", "Iİ")).upper()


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
    nodes = await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER", timeout=45)
    rack = [n["content-desc"].split()[-1] for n in nodes if n.get("content-desc", "").startswith("Raftaki ")]
    assert len(rack) == 7, rack
    available = Counter(tr_lower("".join(rack)))
    words = Path("app/src/main/assets/dictionary/tr.txt").read_text().splitlines()
    choices = sorted({tr_lower(w.strip()) for w in words if 3 <= len(w.strip()) <= 7
                      and not Counter(tr_lower(w.strip())) - available}, key=lambda w: (len(w), w))
    assert choices, rack
    word = tr_upper(choices[0])
    # Rack generation happens before the countdown. Wait for the actual playable state,
    # rather than timing from the setup-button tap (slow devices need longer to prepare).
    nodes = await_ui("Kelimeler süre bitene kadar gizli.", "KELİMENİ KUR", "GÖNDER", timeout=25)
    typed = spell(nodes, word)
    tap(typed, "GÖNDER")
    accepted = await_ui("Kelime kabul edildi", "KELİMENİ KUR")
    assert named(accepted, str(len(word) * 10)), "Accepted word did not earn provisional points"
    assert named(accepted, "?"), "AI score leaked before the end"
    capture("revision-ai-play")
    tap(spell(accepted, word), "GÖNDER")
    await_ui("Bu kelimeyi zaten kullandın.")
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
    await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER")
    print("PASS: real Atelier menu, three AI levels, seven-letter rack, accepted/duplicate words, hidden scores, full timed result and rematch", flush=True)


def verify_board():
    open_stage("premium-board")
    time.sleep(4)
    capture("revision-probe-before-hide")
    # The button location was read from the actual 1080x2400 Android frame.
    adb("shell", "input", "tap", "930", "676")
    nodes = await_ui("Maskotu göster", "Maskot kapalı", timeout=70)
    assert not named(nodes, "Maskot")
    capture("revision-probe-after-hide")
    print("PASS: rendered toolbar hides Obi and the stationary board hierarchy is readable", flush=True)


if __name__ == "__main__":
    adb("logcat", "-c")
    failures = []
    for check in (verify_board, verify_ai):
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
