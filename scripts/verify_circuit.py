"""Real Android/GPU UI checks. These deterministic fixtures do not claim to be live matches."""
import time
import struct
import zlib
import re
from pathlib import Path
from verify_son_harf import adb, await_ui, tap, spell, capture


def open_stage(name):
    # Give Filament a lifecycle stop before releasing the GL surface.
    adb("shell", "input", "keyevent", "3")
    time.sleep(3)
    adb("shell", "am", "force-stop", "com.sonharf.game")
    adb("shell", "am", "start", "-W", "-n", "com.sonharf.game/.UiScreenshotActivity",
        "--es", "game_stage", name)



def rgb_rows(data):
    """Decode the stock adb RGBA/RGB PNG without any image-editing dependency."""
    offset=8;compressed=[];width=height=bpp=0
    while offset<len(data):
        length=struct.unpack_from(">I",data,offset)[0];kind=data[offset+4:offset+8]
        chunk=data[offset+8:offset+8+length];offset+=12+length
        if kind==b"IHDR":
            width,height,bits,color,_,_,interlace=struct.unpack(">IIBBBBB",chunk)
            assert bits==8 and color in (2,6)and interlace==0
            bpp=4 if color==6 else 3
        elif kind==b"IDAT":compressed.append(chunk)
        elif kind==b"IEND":break
    raw=zlib.decompress(b"".join(compressed));stride=width*bpp
    previous=bytearray(stride);rows=[];cursor=0
    for _ in range(height):
        mode=raw[cursor];cursor+=1;line=bytearray(raw[cursor:cursor+stride]);cursor+=stride
        if mode:
            for i in range(stride):
                left=line[i-bpp]if i>=bpp else 0
                up=previous[i];ul=previous[i-bpp]if i>=bpp else 0
                if mode==1:value=left
                elif mode==2:value=up
                elif mode==3:value=(left+up)//2
                else:
                    p=left+up-ul;d=(abs(p-left),abs(p-up),abs(p-ul))
                    value=(left,up,ul)[d.index(min(d))]
                line[i]=(line[i]+value)&255
        rows.append(line);previous=line
    return width,height,bpp,rows

def rack_spell(nodes, word):
    rack=[n for n in nodes if n.get("content-desc", "").startswith("Raftaki ")]
    used=set()
    for ch in word:
        i=next(i for i,n in enumerate(rack) if i not in used and n['content-desc'].split()[1].rstrip(',')==ch)
        used.add(i)
        x,y,x2,y2=map(int,re.findall(r"-?\d+",rack[i]['bounds']))
        adb("shell","input","tap",str((x+x2)//2),str((y+y2)//2));time.sleep(.27)
    return await_ui(word)


MODEL_ERRORS = []


def wait_model(label, scene):
    nodes=await_ui(label,timeout=45)
    node=next(n for n in nodes if n.get("content-desc")==label)
    left,top,right,bottom=map(int,re.findall(r"-?\d+",node["bounds"]))
    until=time.monotonic()+30
    while time.monotonic()<until:
        data=adb("exec-out","screencap","-p")
        width,height,bpp,rows=rgb_rows(data)
        bright=total=edge_bright=edge_total=0
        for y in range(max(0,top+5),min(height,bottom-5),5):
            for x in range(max(0,left+5),min(width,right-5),5):
                rgb=rows[y][x*bpp:x*bpp+3];visible=sum(rgb)>265
                total+=1;bright+=visible
                if x<left+12 or x>right-12 or y<top+12 or y>bottom-12:
                    edge_total+=1;edge_bright+=visible
        if total and bright/total>.012 and edge_bright/max(1,edge_total)<.15:
            print("PASS: visible, framed scene: "+label,flush=True)
            return
        time.sleep(.4)
    capture("circuit-"+scene+"-model-failure")
    MODEL_ERRORS.append("Scene missing or clipped: "+label)
    print("FAIL: "+MODEL_ERRORS[-1],flush=True)


def main():
    adb("logcat", "-c")
    open_stage("circuit-mind")
    keys=await_ui("AKIL SAVAŞI", "KELİMENİ KUR", "GÖNDER", timeout=45)
    wait_model("Üç boyutlu mekanik harf presi", "press")
    capture("circuit-mind")
    typed=rack_spell(keys,"KALEM")
    capture("circuit-typed")
    tap(typed,"GÖNDER")
    capture("circuit-press")
    await_ui("Kelime kabul edildi", "KELİMENİ KUR")
    open_stage("circuit-castles")
    keys=await_ui("ÜÇ KALE", "KALE 1", "KALE 2", "KALE 3", "GÖNDER", timeout=45)
    wait_model("Üç boyutlu üç kale savaş alanı", "castles")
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
    wait_model("Orijinal Obi", "final")
    capture("circuit-final")
    open_stage("circuit-result")
    await_ui("ZAFER!", "RÖVANŞ VER", "Arena merkezine dön")
    wait_model("Orijinal Obi", "result")
    capture("circuit-result")
    open_stage("circuit-obi")
    buttons=await_ui("Kutla", "Üzül", "Şaşır", "Heyecanlan", timeout=45)
    wait_model("Orijinal Obi", "obi")
    capture("circuit-obi")
    for label,name in [("Kutla","win"),("Üzül","lose"),("Şaşır","surprise"),("Heyecanlan","excited")]:
        tap(buttons,label)
        time.sleep(.25)
        capture("circuit-obi-"+name)
    log=adb("logcat", "-d", "-s", "AndroidRuntime:E", "Filament:E", "CircuitScene:I")
    Path("Game-circuit-runtime.log").write_bytes(log)
    assert b"FATAL EXCEPTION" not in log, log
    assert not MODEL_ERRORS, MODEL_ERRORS
    print("PASS: original Obi, production 3D scenery, seven letters, keyboard, press, castle selection, attack, repair, final and results")


if __name__=="__main__":
    main()
