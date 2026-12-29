"""Capture production Compose screens on an actual Android emulator.
Default stays compatible with the branch release smoke. Extended is a
non-publishing screenshot audit, split by theme for CI. Pixel diversity is
a blank-frame check, not an accessibility contrast certification.
"""
import argparse
import hashlib
import json
import time
import statistics
from pathlib import Path
from verify_son_harf import adb
from verify_circuit import rgb_rows

THEMES=("black", "walnut", "petrol", "classic", "aurora", "neon", "blue-white")
BASIC=[("game_stage",s) for s in ("premium-board","arena","circuit-mind","atelier")]
EXTENDED=BASIC+[
    ("game_stage",s) for s in ("circuit-castles","circuit-result","throne","club-war-map",
        "club-keep","personal-village","critical-review","conversation-world","conversation-club","club-prestige","club-season","special-day","learning","daily-cipher","events-calendar","profile-theme","weekly-report","social-search","chat-theme","missions-theme","tile-materials","tile-collections","workshop-ai")
]+[("review_stage",s) for s in ("welcome-light","home-light","store-light","inbox-dark","audio-settings","controls-light","simultaneous-final")]

def capture(theme,stage_kind,stage):
    adb("shell","input","keyevent","3")
    time.sleep(2)
    adb("shell","am","force-stop","com.sonharf.game")
    adb("logcat","-c")
    adb("shell","am","start","-W","-n","com.sonharf.game/.UiScreenshotActivity",
        "--es",stage_kind,stage,"--es","theme_review",theme)
    time.sleep(6)
    png=adb("exec-out","screencap","-p")
    w,h,bpp,rows=rgb_rows(png)
    # The standalone profile card occupies the top viewport, not a full page.
    y0,y1=(h//20,h//4) if stage=="club-prestige" else (h//8,h*7//8)
    step=7 if stage=="club-prestige" else 9
    # Search is a short heading and an input at the top. Sample that actual
    # content densely, keeping the same minimum color diversity as other screens.
    if stage=="social-search":
        y0,y1,step=h//20,h*36//100,3
        for top,bottom in ((h//12,h//7),(h//4,h*34//100)):
            ink=[sum(rows[y][x*bpp:x*bpp+3]) for y in range(top,bottom,2)
                 for x in range(w//12,w//2,2)]
            assert max(ink)-min(ink)>180,(theme,stage,"missing heading or search value",top)
    colors={tuple(rows[y][x*bpp:x*bpp+3]) for y in range(y0,y1,step) for x in range(0,w,step)}
    log=adb("logcat","-d","-s","ThemeQA:I","AndroidRuntime:E").decode(errors="replace")
    image=Path(f"Game-revision-theme-{theme}-{stage}-Android.png")
    image.write_bytes(png)
    Path(f"Game-revision-theme-{theme}-{stage}-runtime.log").write_text(log)
    assert len(colors)>50,(theme,stage,"blank or incomplete color frame")
    assert f"theme={theme} dark={'true' if theme in ('black','petrol','aurora','neon') else 'false'}" in log,log
    assert "FATAL EXCEPTION" not in log,log
    # The outer gutter must use the selected palette, not a fixed white debug/host root.
    # This specifically catches white text on a white background in dark event/journal screens.
    gutter=None
    if stage in ("club-keep","personal-village","conversation-world","conversation-club","learning","special-day","store-light","events-calendar","profile-theme","weekly-report","social-search","chat-theme","missions-theme","daily-cipher"):
        samples=[rows[y][x*bpp:x*bpp+3] for x in (5,10,w-6,w-11)
                 for y in range(h//5,h*4//5,17)]
        gutter=statistics.median(.2126*r+.7152*g+.0722*b for r,g,b in samples)
        dark=theme in ("black","petrol","aurora","neon")
        assert (gutter<100 if dark else gutter>160),(theme,stage,"wrong root surface",gutter)
    reward_contrast=None
    # Cover both 48 and 68 px status-bar insets above the gift. Quantiles avoid
    # treating a single bright pixel as readable type. Test the title alone.
    if stage=="store-light" and (w,h)==(720,1280):
        def linear(channel):
            c=channel/255
            return c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
        light=[]
        for y in range(778,833):
            for x in range(137,360):
                r,g,b=rows[y][x*bpp:x*bpp+3]
                light.append(.2126*linear(r)+.7152*linear(g)+.0722*linear(b))
        light.sort()
        reward_contrast=(light[-len(light)//10]+.05)/(light[len(light)//10]+.05)
        assert reward_contrast>=4.5,(theme,stage,"daily gift title contrast",reward_contrast)
    print("Rendered",theme,stage,w,h,flush=True)
    return {"theme":theme,"screen":stage,"stage_kind":stage_kind,"width":w,"height":h,"distinct_sample_colors":len(colors),
            "reward_title_contrast":reward_contrast,"gutter_luma":gutter,"sha256":hashlib.sha256(png).hexdigest()}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--extended",action="store_true")
    p.add_argument("--themes",nargs="+",choices=THEMES,default=THEMES)
    p.add_argument("--compact",action="store_true",help="360dp wide with 115% system font scale")
    args=p.parse_args(); results=[];errors=[]
    if args.compact:
        adb("shell","wm","size","720x1280")
        adb("shell","wm","density","320")
        adb("shell","settings","put","system","font_scale","1.15")
    try:
        for theme in args.themes:
            for kind,stage in (EXTENDED if args.extended else BASIC):
                try: results.append(capture(theme,kind,stage))
                except Exception as error:
                    errors.append({"theme":theme,"screen":stage,"error":repr(error)[:750]})
                    print("FAIL",theme,stage,str(error)[:300],flush=True)
    finally:
        Path("Android-Theme-Matrix.json").write_text(json.dumps({"frames":results,"failures":errors,
            "compact":args.compact,"scope":"actual Android screens with debug-only fixture data; no contrast certification"},indent=2))
        if args.compact:
            adb("shell","wm","size","reset");adb("shell","wm","density","reset");adb("shell","settings","put","system","font_scale","1.0")
    assert not errors,errors
if __name__=="__main__": main()
