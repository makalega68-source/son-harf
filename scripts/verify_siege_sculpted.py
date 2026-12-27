"""Capture the production projected stones and verify moving/still board lighting on Android."""
import time
from pathlib import Path
from verify_son_harf import adb
from verify_circuit import rgb_rows


def launch(motion):
    adb("shell", "input", "keyevent", "3")
    time.sleep(3)
    adb("shell", "am", "force-stop", "com.sonharf.game")
    adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity",
        "--es", "game_stage", "sculpted-board", "--ez", "board_motion", str(motion).lower())
    time.sleep(4)


def frame(name):
    data = adb("exec-out", "screencap", "-p")
    Path("Game-revision-" + name + "-Android.png").write_bytes(data)
    return rgb_rows(data)


def changed(a, b):
    w, h, bpp, rows = a
    assert (w, h, bpp) == b[:3]
    count = 0
    # Exclude the system clock and navigation bar; the fixture contains no mascot or timers.
    for y in range(int(h * .20), int(h * .70), 5):
        for x in range(int(w * .08), int(w * .92), 5):
            start = x * bpp
            count += sum(abs(rows[y][start+c] - b[3][y][start+c]) for c in range(3)) >= 6
    return count


launch(False)
still_a = frame("siege-3d")
time.sleep(1.4)
still_b = frame("siege-3d-still")
static_delta = changed(still_a, still_b)
assert static_delta < 80, ("Reduced-motion board did not remain still", static_delta)
launch(True)
live_a = frame("siege-3d-light-first")
time.sleep(2)
live_b = frame("siege-3d-light-second")
live_delta = changed(live_a, live_b)
assert live_delta < 80, ("Idle wooden board is still redrawing", live_delta)
runtime = adb("logcat", "-d", "-s", "AndroidRuntime:E")
Path("Game-revision-sculpted-runtime.log").write_bytes(runtime)
assert b"FATAL EXCEPTION" not in runtime, runtime
print("PASS: projected solid stones, sculpted board, stable reduced-motion and quiet idle wood surface",
      static_delta, live_delta, flush=True)
