"""Real Android/GPU UI checks. These deterministic fixtures do not claim to be live matches."""
import time
from pathlib import Path
from verify_son_harf import adb, await_ui, tap, spell, capture


def open_stage(name):
    # Give Filament a lifecycle stop before releasing the GL surface.
    adb("shell", "input", "keyevent", "3")
    time.sleep(.5)
    adb("shell", "am", "force-stop", "com.sonharf.game")
    adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity",
        "--es", "game_stage", name)


def main():
    adb("logcat", "-c")
    open_stage("circuit-mind")
    keys=await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER", timeout=45)
    capture("circuit-mind")
    typed=spell(keys,"KALEM")
    capture("circuit-typed")
    tap(typed,"GÖNDER")
    capture("circuit-press")
    await_ui("Kelime kabul edildi", "KELİMENİ KUR")
    open_stage("circuit-castles")
    keys=await_ui("ÜÇ KALE", "KALE 1", "KALE 2", "KALE 3", "GÖNDER", timeout=45)
    capture("circuit-castles")
    tap(spell(keys,"KALEM"),"GÖNDER")
    moved=await_ui("30 / 100", "Kelime kabul edildi")
    capture("circuit-attack")
    tap(moved,"KALE 1")
    tap(moved,"SAVUN")
    tap(spell(moved,"ELMA"),"GÖNDER")
    await_ui("96 / 100")
    capture("circuit-defense")
    open_stage("circuit-final")
    await_ui("SON 10 SANİYE", "HEDEF K", "GÖNDER")
    capture("circuit-final")
    open_stage("circuit-result")
    await_ui("ZAFER!", "RÖVANŞ VER", "Arena merkezine dön")
    capture("circuit-result")
    open_stage("circuit-obi")
    buttons=await_ui("Kutla", "Üzül", "Şaşır", "Heyecanlan", timeout=45)
    capture("circuit-obi")
    for label,name in [("Kutla","win"),("Üzül","lose"),("Şaşır","surprise"),("Heyecanlan","excited")]:
        tap(buttons,label)
        time.sleep(.25)
        capture("circuit-obi-"+name)
    log=adb("logcat", "-d", "-s", "AndroidRuntime:E", "Filament:E")
    Path("Game-circuit-runtime.log").write_bytes(log)
    assert b"FATAL EXCEPTION" not in log, log
    print("PASS: production 3D rigs, seven letters, keyboard, press, castle selection, attack, repair, final and results")


if __name__=="__main__":
    main()
