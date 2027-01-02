"""Internal debug-only Android QA. Runs on a fresh emulator, never an existing player's phone."""
from pathlib import Path
import sys
from verify_signed_startup import adb, launch, OUTPUT
from verify_son_harf import await_ui, capture, tap

PACKAGE = "com.sonharf.game"

def open_review(stage, *labels):
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.UiScreenshotActivity",
        "--es", "review_stage", stage)
    await_ui(*labels, timeout=50)
    capture("restoration-" + stage)
    print("PASS debug review", stage, flush=True)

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
        launch("debug-first")
        adb("shell", "am", "force-stop", PACKAGE)
        launch("debug-cold-restart")
        open_review("obi-materials", "GPU", "Uyumlu çizim")
        open_review("home-light", "Yeni Oyun", "Oyunlarım", "Kulüp Merkezi")
        tap(await_ui("Tüm oyunlar", timeout=40), "Tüm oyunlar")
        catalogue = await_ui("Ana oyunlar", "Son Harf", "Takım", timeout=45)
        capture("restoration-game-catalogue")
        tap(catalogue, "Takım")
        await_ui("Kulüp Savaşı", timeout=40)
        capture("restoration-team-filter")
        print("PASS catalogue section and working team filter", flush=True)
    finally:
        crash = adb("logcat", "-b", "crash", "-d")
        Path("restoration-runtime-crash.log").write_bytes(crash)
        assert not crash, crash.decode(errors="replace")
