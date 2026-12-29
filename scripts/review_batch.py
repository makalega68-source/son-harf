"""Run all independent UI checks, reporting every failure to CI."""
from pathlib import Path
import subprocess
import sys

failed = []
for suite in ("village", "audio_settings", "son_harf", "circuit"):
    path = Path(__file__).with_name("verify_" + suite + ".py")
    print("Testing", suite, flush=True)
    try:
        subprocess.run([sys.executable, str(path)], check=True, timeout=600)
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
        failed.append(suite)
        subprocess.run(["adb", "shell", "am", "force-stop", "com.sonharf.game"], timeout=30)
if failed:
    sys.exit("Failed Android checks: " + ", ".join(failed))
