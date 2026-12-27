"""Exercise real Compose switches on Android; no accounts or purchases."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

APP = "com.sonharf.game"
LABELS = ("Müzik", "Ses efektleri", "Titreşim")

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=60)

def start(theme):
    adb("shell", "input", "keyevent", "3")
    time.sleep(2)
    adb("shell", "am", "force-stop", APP)
    adb("shell", "am", "start", "-W", "-n", APP + "/.UiScreenshotActivity",
        "--es", "review_stage", "audio-settings", "--es", "theme_review", theme)
    time.sleep(3)

def switches():
    for attempt in range(5):
        try:
            adb("shell", "uiautomator", "dump", "--compressed", "/sdcard/qa-audio.xml")
            root = ET.fromstring(adb("shell", "cat", "/sdcard/qa-audio.xml"))
            found = {n.get("content-desc"): n for n in root.iter("node")
                     if n.get("checkable") == "true" and n.get("content-desc") in LABELS}
            if set(found) == set(LABELS):
                return found
        except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired):
            pass
        time.sleep(2)
    raise AssertionError("Audio switches inaccessible or incomplete")

def states(nodes):
    return {name: node.get("checked") == "true" for name, node in nodes.items()}

def toggle(node):
    x1,y1,x2,y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
    time.sleep(1)

start("black")
original = states(switches())
expected = dict(original)
try:
    for name in LABELS:
        toggle(switches()[name])
        expected[name] = not expected[name]
        assert states(switches()) == expected, (name, expected)
    # Kill and restart the Activity/process, not merely a recomposition.
    start("black")
    assert states(switches()) == expected, "Audio preferences did not persist"
finally:
    # Restore previous emulator choices even if an assertion failed.
    for name, node in switches().items():
        if (node.get("checked") == "true") != original[name]:
            toggle(node)
assert states(switches()) == original

for theme in ("black", "classic", "petrol", "walnut", "aurora", "neon", "blue-white"):
    start(theme)
    assert states(switches()) == original, theme
    png = adb("exec-out", "screencap", "-p")
    assert png.startswith(b"\x89PNG\r\n\x1a\n") and len(png) > 5000
    Path(f"Game-revision-audio-{theme}-Android.png").write_bytes(png)
print("PASS: independent labeled audio switches persist across restart and seven themes", flush=True)
