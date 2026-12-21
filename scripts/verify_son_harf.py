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
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.UiScreenshotActivity", "--es", "game_stage", name)
    time.sleep(3)


def capture(name):
    Path(f"Game-{name}-Android.png").write_bytes(adb("exec-out", "screencap", "-p"))


def read_screen():
    path = "/sdcard/sonharf-ui.xml"
    adb("shell", "rm", "-f", path)
    adb("shell", "uiautomator", "dump", "--compressed", path)
    root = ET.fromstring(adb("exec-out", "cat", path))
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
            print("Transient UI tree read:", type(exc).__name__, flush=True)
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


def verify_duel():
    adb("logcat", "-c")
    preview()
    stage("obi-materials")
    await_ui("GPU", "Uyumlu çizim")
    capture("obi-materials")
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
    verify_entry()
    runtime = adb("logcat", "-d", "-s", "AndroidRuntime:E")
    Path("Game-arena-runtime.log").write_bytes(runtime)
    assert b"FATAL EXCEPTION" not in runtime, runtime
    print("PASS: wrong initial, correction, MASA → ARI → IŞIK and expert LEM → MUR", flush=True)


if __name__ == "__main__":
    verify_duel()
