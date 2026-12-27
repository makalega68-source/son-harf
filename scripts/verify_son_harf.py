"""Check entry, Google handoff, the native Obi preview and the duel keyboard."""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.sonharf.game"


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=45)


def stage(name):
    adb("shell", "input", "keyevent", "3")
    time.sleep(3)
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.UiScreenshotActivity", "--es", "game_stage", name)
    time.sleep(3)


def capture(name):
    Path(f"Game-{name}-Android.png").write_bytes(adb("exec-out", "screencap", "-p"))


def read_screen():
    path = "/sdcard/sonharf-ui.xml"
    adb("shell", "rm", "-f", path)
    # Bound the process on the device too: an animated window can stall UiAutomator.
    # Killing only the host adb command leaves its accessibility session attached.
    # A busy animated home may spend 10 seconds waiting for idle before writing its
    # hierarchy. Leave time for serialization instead of terminating it mid-file.
    subprocess.check_output(["adb", "shell", "timeout", "25", "uiautomator", "dump", "--compressed", path], timeout=30)
    data = adb("exec-out", "cat", path)
    try:
        root = ET.fromstring(data)
    except ET.ParseError:
        Path("Mascot-ui-incomplete.xml").write_bytes(data)
        print("Incomplete Android UI dump:", len(data), repr(data[:240]), flush=True)
        raise
    Path("Mascot-arena-last.xml").write_bytes(ET.tostring(root))
    return [el.attrib for el in root.iter("node")]


def named(nodes, label):
    return [n for n in nodes if any(label == n.get(k, "") or
            (label == "GÖNDER" and n.get(k, "").startswith(label)) for k in ("text", "content-desc"))]


def await_ui(*labels, timeout=28):
    end = time.monotonic() + timeout
    seen = []
    while time.monotonic() < end:
        try:
            seen = read_screen()
        except (ET.ParseError, subprocess.SubprocessError) as exc:
            print("Transient UI tree read:", type(exc).__name__, str(exc)[:200], flush=True)
            time.sleep(.8)
            continue
        if all(named(seen, item) for item in labels):
            return seen
        time.sleep(.7)
    capture("failure")
    raise AssertionError((labels, [n.get("text") or n.get("content-desc") for n in seen]))


def tap(nodes, label):
    found = named(nodes, label)
    # Match the keyboard's text rather than an individual glyph in a word rack.
    key = next((n for n in found if n.get("text", "").startswith(label)), found[0])
    x, y, x2, y2 = map(int, re.findall(r"-?\d+", key["bounds"]))
    assert x2 > x and y2 > y, (label, key["bounds"])
    adb("shell", "input", "tap", str((x+x2)//2), str((y+y2)//2))
    time.sleep(.27)


def spell(nodes, word):
    for ch in word:
        tap(nodes, ch)
    return await_ui(word)


def preview():
    stage("obi")
    buttons = await_ui("El salla", "Zıpla", "Kutla", "Maskot")
    capture("obi")
    # Capture is optional. These are only generated scenes without sign-in or real profiles.
    recording = subprocess.Popen(["adb", "shell", "screenrecord", "--size", "540x1200",
                                  "--bit-rate", "3500000", "--time-limit", "10", "/sdcard/obi.mp4"])
    try:
        time.sleep(1)
        for action, pause in (("El salla", 2.0), ("Zıpla", 1.65), ("Kutla", 2.0), ("Maskot", 1.7)):
            tap(buttons, action)
            time.sleep(pause)
        try:
            if recording.wait(timeout=9) == 0:
                subprocess.run(["adb", "pull", "/sdcard/obi.mp4", "Mascot-Obi.mp4"], check=False, timeout=30)
        except subprocess.TimeoutExpired:
            print("Optional emulator capture timed out")
    finally:
        if recording.poll() is None:
            recording.terminate()
    await_ui("Maskot", "Kutla")
    log = adb("logcat", "-d", "-s", "ObiGlass:W", "AndroidRuntime:E")
    Path("Game-obi-runtime.log").write_bytes(log)
    assert b"FATAL EXCEPTION" not in log and b"compatible orb material" not in log, log
    print("PASS: Obi dynamic material and three native actions", flush=True)


def verify_entry():
    stage("entry")
    entry = await_ui("TÜRKÇE", "ENGLISH", "BAŞLA")
    capture("welcome")
    tap(await_ui("Obi’nin sihirli kitabı"), "Obi’nin sihirli kitabı")
    time.sleep(.38)
    capture("royal-cast")
    tap(entry, "ENGLISH")
    english = await_ui("LET'S PLAY", "TÜRKÇE")
    capture("welcome-en")
    tap(english, "TÜRKÇE")
    tap(await_ui("BAŞLA"), "BAŞLA")
    methods = await_ui("Google ile devam et", "E-posta ile giriş yap", "Misafir olarak oyna")
    capture("entry")
    tap(methods, "E-posta ile giriş yap")
    await_ui("GİRİŞ YAP", "ÜYE OL")
    capture("email")
    adb("shell", "input", "keyevent", "4")
    methods = await_ui("Misafir olarak oyna", "Google ile devam et")
    tap(methods, "Misafir olarak oyna")
    guest = await_ui("HEMEN OYNA", "Erkek", "Kadın")
    tap(guest, "HEMEN OYNA")
    await_ui("Oyuncu adı en az 2 karakter olmalı.")
    capture("guest")
    adb("shell", "input", "keyevent", "4")
    await_ui("Google ile devam et")
    stage("google-return")
    checks = await_ui("PKCE and cancellation verified", timeout=40)
    verified = bool(named(checks, "Google redirect verified"))
    print("PASS: intro, languages, methods, email, guest validation, PKCE and cancel", flush=True)
    print("Google provider redirect matches the Android web client:", verified, flush=True)
    capture("google-check")


def open_room(label, theme="home-dark"):
    adb("shell", "input", "keyevent", "3")
    time.sleep(3)
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.UiScreenshotActivity", "--es", "review_stage", theme)
    time.sleep(3)
    home = await_ui("Yeni Oyun", "Oyunlarım")
    if label == "Kelime Kuşatması":
        capture("realms")
    if named(home, label):
        # The actual device hierarchy already contains the visible card. Tap that
        # validated control instead of scrolling it and reattaching to a moving home.
        tap(home, label)
        return
    # Reveal the cards above any navigation bar or floating companion.
    adb("shell", "input", "swipe", "410", "1470", "410", "820", "450")
    time.sleep(1)
    tap(await_ui(label), label)


def verify_realms():
    open_room("Kelime Kuşatması")
    modes = await_ui("12 SAAT", "24 SAAT", "HIZLI DÜELLO", "AI İLE OYNA")
    capture("siege")
    tap(modes, "AI İLE OYNA")
    board = await_ui("KELİME KUŞATMASI", "Pes et", "ALIŞTIRMA", "Başlangıç mührü", "GERİ AL", timeout=50)
    assert not any("Sözlük yüklenemedi" in n.get("text", "") for n in board)
    capture("siege-ai")
    rack = [n for n in board if n.get("content-desc", "").startswith("Raftaki ")]
    assert rack, "Missing rack letters"
    first = rack[0]["content-desc"]
    tap(rack, first)
    tap(board, "Başlangıç mührü")
    placed = await_ui("Başlangıç mührü " + first.split()[-1], "GERİ AL")
    capture("siege-move")
    tap(placed, "GERİ AL")
    await_ui("Başlangıç mührü", first)
    print("PASS: lobby to siege, AI, placement on the seal and undo", flush=True)

    open_room("Kelime Atölyesi")
    lobby = await_ui("1 dk", "2 dk", "3 dk", "5 dk", "Serbest Antrenman", timeout=45)
    # The lobby restores its saved duration after entering. Re-read settled bounds
    # before tapping; a hierarchy captured during that layout change can be stale.
    practice = None
    for attempt in range(3):
        time.sleep(1)
        lobby = await_ui("1 dk", "2 dk", "3 dk", "5 dk", "Serbest Antrenman")
        tap(lobby, "2 dk")
        time.sleep(.6)
        selected = read_screen()
        if named(selected, "2 Dakika · 15 görev"):
            practice = selected
            break
        print("Retrying actual two-minute control after lobby layout settled", attempt + 1, flush=True)
    assert practice is not None, ("Two-minute control did not select its real duration", selected)
    capture("workshop")
    tap(practice, "Serbest Antrenman")
    pool = await_ui("Atölye", "Gönder", "Temizle", timeout=45)
    capture("workshop-play")
    letters = [n for n in pool if re.fullmatch(r"[A-ZÇĞİÖŞÜ]", n.get("content-desc", ""))]
    assert len(letters) == 7, "Expected seven usable letters"
    ch = letters[0]["content-desc"]
    tap(letters, ch)
    picked = await_ui("Seçili " + ch, "Temizle")
    capture("workshop-move")
    tap(picked, "Temizle")
    clean = await_ui("Temizle", "Gönder")
    assert not named(clean, "Seçili " + ch)
    print("PASS: lobby to workshop, four durations, two-minute practice, pick and clear", flush=True)


def verify_duel_controls():
    stage("arena")
    keys = await_ui("KALEM", "Hedef M", "HAMLE SIRASI SENDE", "GÖNDER")
    capture("arena")
    invalid = spell(keys, "AY")
    tap(invalid, "GÖNDER")
    correction = await_ui("Hedef harfle başlamalı.", "HAMLE SIRASI SENDE", "TEMİZLE")
    capture("correction")
    tap(correction, "TEMİZLE")
    answer = spell(correction, "MASA")
    capture("typed")
    tap(answer, "GÖNDER")
    locked = await_ui("MASA", "Hedef A", "HAMLE SIRASI RAKİPTE")
    assert not any(n.get("enabled") == "true" and n.get("clickable") == "true"
                   for n in named(locked, "GÖNDER")), "Send was live during rival's turn"
    capture("handoff")
    again = await_ui("ARI", "Hedef I", "HAMLE SIRASI SENDE", timeout=40)
    answer = spell(again, "IŞIK")
    tap(answer, "GÖNDER")
    await_ui("IŞIK", "Hedef K", "HAMLE SIRASI RAKİPTE")
    capture("return")
    stage("expert")
    keys = await_ui("Hedef LEM", "KALEM", "HAMLE SIRASI SENDE")
    partial = spell(keys, "LE")
    assert not named(partial, "Hedef harfle başlamalı."), "A valid partial link must not be rejected"
    tap(keys, "M")
    await_ui("LEM")
    capture("expert")
    tap(keys, "U")
    tap(keys, "R")
    tap(await_ui("LEMUR"), "GÖNDER")
    await_ui("LEMUR", "Hedef MUR")
    capture("expert-result")
    stage("critical")
    await_ui("Hedef LEM", "KALEM", "HAMLE SIRASI SENDE")
    capture("critical")
    stage("compact")
    await_ui("MUVAFFAKİYETSİZLEŞTİRİCİLERDEN", "Hedef M", "GÖNDER")
    capture("compact")
    print("PASS: wrong initial, correction, MASA → ARI → IŞIK and expert LEM → MUR", flush=True)


def verify_duel():
    adb("logcat", "-c")
    preview()
    stage("obi-materials")
    await_ui("GPU", "Uyumlu çizim")
    capture("obi-materials")
    try:
        verify_duel_controls()
    except AssertionError as exc:
        # A null root is an instrumentation failure, not acceptance of a move.
        # Retry all duel assertions with the emulator's reduced-motion system
        # setting; the original animated rendering was already exercised above
        # and by verify_premium_revision. Never retry a wrong visible state.
        if not exc.args or not isinstance(exc.args[0], tuple) or exc.args[0][-1] != []:
            raise
        print("Empty Android hierarchy; repeating all duel controls with reduced motion", flush=True)
        scale = adb("shell", "settings", "get", "global", "animator_duration_scale").decode().strip()
        try:
            adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
            verify_duel_controls()
        finally:
            if scale == "null":
                adb("shell", "settings", "delete", "global", "animator_duration_scale")
            else:
                adb("shell", "settings", "put", "global", "animator_duration_scale", scale)
    verify_entry()
    verify_realms()
    runtime = adb("logcat", "-d", "-s", "AndroidRuntime:E")
    Path("Game-arena-runtime.log").write_bytes(runtime)
    assert b"FATAL EXCEPTION" not in runtime, runtime
    print("PASS: no fatal runtime errors after all Son Harf and entry checks", flush=True)


if __name__ == "__main__":
    verify_duel()
