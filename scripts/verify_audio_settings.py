"""Exercise real Compose switches on Android; no accounts or purchases."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

APP = "com.sonharf.game"
LABELS = ("Müzik", "Ses efektleri", "Titreşim")
TAGS = dict(zip(LABELS, ("audio-music", "audio-effects", "audio-vibration")))

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=60)

def start(theme):
    adb("shell", "input", "keyevent", "3")
    time.sleep(2)
    adb("shell", "am", "force-stop", APP)
    output = adb("shell", "am", "start", "-W", "-n", APP + "/.UiScreenshotActivity",
        "--es", "review_stage", "audio-settings", "--es", "theme_review", theme).decode()
    print(output.strip(), flush=True)
    assert "Error" not in output, output
    time.sleep(3)

def switches():
    for attempt in range(8):
        try:
            adb("shell", "rm", "-f", "/sdcard/qa-audio.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/qa-audio.xml")
            root = ET.fromstring(adb("shell", "cat", "/sdcard/qa-audio.xml"))
            found = {}
            for n in root.iter("node"):
                if n.get("checkable") != "true":
                    continue
                for label, tag in TAGS.items():
                    desc = (n.get("content-desc") or "").strip()
                    resource = (n.get("resource-id") or "").split("/")[-1]
                    text = (n.get("text") or "").strip()
                    if resource == tag or label in desc or label in text:
                        if label not in desc and label not in text:
                            Path("Game-revision-audio-failure.xml").write_bytes(ET.tostring(root, encoding="utf-8"))
                            print(ET.tostring(root, encoding="unicode")[:14000], flush=True)
                            raise AssertionError((label, desc, text, resource))
                        found[label] = n
            if set(found) == set(LABELS):
                return found
        except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired):
            pass
        time.sleep(2)
    try:
        raw = adb("shell", "cat", "/sdcard/qa-audio.xml")
        Path("Game-revision-audio-failure.xml").write_bytes(raw)
        print(raw.decode()[:12000], flush=True)
        Path("Game-revision-audio-failure.png").write_bytes(adb("exec-out", "screencap", "-p"))
        print(adb("shell", "dumpsys", "activity", "activities").decode()[-3500:], flush=True)
    except Exception as exc:
        print("Audio diagnostic collection:", exc, flush=True)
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
