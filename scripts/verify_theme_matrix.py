"""Render four actual application themes across the three game modes on Android."""
import subprocess
import time
from pathlib import Path
from verify_son_harf import adb
from verify_circuit import rgb_rows

for theme in ("black", "walnut", "petrol", "classic", "aurora", "neon", "blue-white"):
    for stage in ("premium-board", "arena", "circuit-mind", "atelier"):
        adb("shell", "input", "keyevent", "3")
        time.sleep(2)
        adb("shell", "am", "force-stop", "com.sonharf.game")
        adb("logcat", "-c")
        adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity",
            "--es", "game_stage", stage, "--es", "theme_review", theme)
        time.sleep(6)
        png = subprocess.check_output(["adb", "exec-out", "screencap", "-p"])
        w,h,bpp,rows=rgb_rows(png)
        colors={tuple(rows[y][x*bpp:x*bpp+3]) for y in range(h//8, h*7//8, 9) for x in range(0,w,9)}
        assert len(colors)>50, (theme,stage,"blank or incomplete color frame")
        log = adb("logcat", "-d", "-s", "ThemeQA:I", "AndroidRuntime:E").decode(errors="replace")
        assert f"theme={theme} dark={'true' if theme in ('black','petrol','aurora','neon') else 'false'}" in log, log
        assert "FATAL EXCEPTION" not in log, log
        Path(f"Game-revision-theme-{theme}-{stage}-Android.png").write_bytes(png)
        print("Rendered",theme,stage,w,h,flush=True)
