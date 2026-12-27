"""Real Android touches on the production final UI, using a debug-only deterministic transport."""
import time
from verify_son_harf import adb, await_ui, tap, capture, named, read_screen, PACKAGE

def start(theme, ai=False):
    adb("shell", "am", "force-stop", PACKAGE)
    out=adb("shell", "am", "start", "-W", "-n", PACKAGE+"/.UiScreenshotActivity",
            "--es", "review_stage", "simultaneous-final-ai" if ai else "simultaneous-final",
            "--es", "theme_review", theme).decode()
    assert "Error" not in out, out
    time.sleep(1.5)

def play(theme, ai=False):
    start(theme, ai)
    prep=await_ui("ÖLÜM KALIM FİNALİ", "FİNALE HAZIRLAN", timeout=9)
    assert not named(prep,"MUM (3)") and not named(prep,"MERAK (5)")
    capture("final-prep-"+theme)
    keys=await_ui("HER İKİ OYUNCU AYNI ANDA","GÖNDER",timeout=12)
    capture("final-live-"+theme)
    for key in "MASA":
        tap(keys,key)
    tap(keys,"GÖNDER")
    locked=await_ui("Kelimen güvenle kilitlendi",timeout=7)
    assert not any(n.get("enabled")=="true" and n.get("clickable")=="true" for n in named(locked,"GÖNDER"))
    assert not any("MUM (3)" in (n.get("text") or "") or "MERAK (5)" in (n.get("text") or "") for n in locked)
    capture("final-locked-"+theme)
    result=await_ui("KAYBETTİN" if ai else "KAZANDIN!","10 SANİYELİK FİNAL",timeout=16)
    assert named(result,"Sen · MASA (4)")
    assert named(result,"Rakip · MERAK (5)" if ai else "Rakip · MUM (3)")
    capture("final-result-"+theme)

play("black")
play("walnut",ai=True)
for theme in ("classic","petrol","aurora","neon","blue-white"):
    start(theme)
    await_ui("ÖLÜM KALIM FİNALİ","ORTAK BAŞLANGIÇ HARFİ",timeout=12)
    capture("final-prep-"+theme)
    await_ui("HER İKİ OYUNCU AYNI ANDA",timeout=14)
    capture("final-live-"+theme)
print("PASS: final device entry, locked submission, hidden opponent word, result comparison, AI and seven themes",flush=True)
