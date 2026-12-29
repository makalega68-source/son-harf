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
    diagnostic = "No readable hierarchy"
    for attempt in range(8):
        try:
            # Never accept the previous frame if the dump command silently fails.
            path = "/sdcard/qa-audio.xml"
            adb("shell", "rm", "-f", path)
            args = ["--compressed"] if attempt % 2 == 0 else []
            adb("shell", "uiautomator", "dump", *args, path)
            root = ET.fromstring(adb("exec-out", "cat", path))
            nodes = list(root.iter("node"))
            diagnostic = [(n.get("class"), n.get("text"), n.get("content-desc"), n.get("checked"))
                          for n in nodes if n.get("package") == APP]
            # Compose may put the spoken label, text and switch role on
            # separate nodes. Match only within a single, unambiguous row.
            found = {}
            for row in nodes:
                children = list(row.iter("node"))
                labels = {v for child in children for v in (child.get("content-desc"), child.get("text"))
                          if v in LABELS}
                controls = [child for child in children if child.get("checkable") == "true"]
                if len(labels) == len(controls) == 1 and controls[0].get("checked") in ("true", "false"):
                    found[labels.pop()] = controls[0]
            if set(found) == set(LABELS) and len(set(found.values())) == len(LABELS):
                return found
        except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
            diagnostic = str(error)
        time.sleep(2)
    raise AssertionError(("Audio switches inaccessible or incomplete", diagnostic))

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
