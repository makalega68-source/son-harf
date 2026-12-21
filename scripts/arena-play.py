"""Drive the actual launcher, then debug navigation fixtures on the isolated offline emulator."""
import re, sys
from pathlib import Path
import subprocess
import time
import xml.etree.ElementTree as ET

package = 'com.sonharf.game.arena'
out = Path("arena-check")
def adb(*args):
    return subprocess.check_output(['adb', *args])
def xml():
    for i in range(3):
        msg=adb('shell', 'uiautomator', 'dump', '/sdcard/a11y.xml')
        if b'dumped to' in msg.lower():
            root=ET.fromstring(adb('exec-out', 'cat', '/sdcard/a11y.xml'))
            if any(node.get('package') == package for node in root.iter('node')):
                return root
            if any("Quickstep isn't responding" in node.get('text','') or "Launcher isn't responding" in node.get('text','')
                   for node in root.iter("node")):
                for node in root.iter('node'):
                    if node.get('text')=='Close app':
                        tap(node)
                        time.sleep(1)
                        break
            focus = adb('shell','dumpsys','window').decode(errors='ignore')
            if any('mCurrentFocus' in line and 'Not Responding' in line and package not in line for line in focus.splitlines()):
                adb('shell','input','keyevent','KEYCODE_BACK')
        time.sleep(.7)
    (out/'interrupted.png').write_bytes(adb('exec-out','screencap','-p'))
    raise RuntimeError('No active game window')
def tap(node):
    x,y,x2,y2 = map(int,re.findall(r'\d+', node.get('bounds')))
    if x2<=x or y2<=y: return False
    adb('shell','input','tap',str((x+x2)//2),str((y+y2)//2))
    time.sleep(.35)
    return True
def type_word(word):
    root=xml()
    keys={n.get("text",""):n for n in root.iter("node")}
    for c in word:
        if c not in keys or not tap(keys[c]):
            raise ValueError("Missing letter "+c)
    click('GÖNDER  ➤')
    time.sleep(.6)
def click(label):
    print('Trying',label,flush=True)
    for _ in range(3):
        root = xml()
        for node in root.iter('node'):
            if not any(' '.join(label.split()) == ' '.join(value.split()) for value in
                       (node.get('text',''),node.get('content-desc',''))): continue
            if tap(node): return
        time.sleep(.6)
    save('missing-control')
    raise ValueError('Control not found: '+label)
def save(name):
    (out/(name+'.xml')).write_bytes(ET.tostring(xml(), encoding='utf-8'))
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def home():
    adb("shell","am","force-stop",package)
    adb('shell','am','start','-W','-n',package+'/com.sonharf.game.UiScreenshotActivity','--es','review_stage','home-light')
    time.sleep(3)

def launcher():
    adb("shell","am","force-stop",package)
    adb("shell","am","start","-W","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-p",package)
    time.sleep(4)
def back():
    adb("shell","input","keyevent","4")
    time.sleep(.9)
def check(name,label):
    save(name)
    assert label in (out/(name+'.xml')).read_text(), (name,label)
if 'first' in sys.argv:
    launcher()
    check("first-launch","Kuşatma")
    click("Son Harf")
    click("Zinciri başlat")
    type_word("KALEM")
    check("chain", "Zincir  1")
    type_word("MASA")
    check("chain-2", "Zincir  2")
    back()
    click("Atölye")
    time.sleep(2)
    click("OYNA")
    time.sleep(2)
    save("live-workshop")
    assert "Serbest Antrenman" not in (out/"live-workshop.xml").read_text()
    back()
    back()
    click("Av")
    type_word("KALEM")
    check("live-hunt","1 / 6")
    back()
    click("Kuşatma")
    time.sleep(3)
    save("live-siege")
    assert "GİRİŞ YAP VEYA KAYDOL" not in (out/"live-siege.xml").read_text()
    print("Launcher and all four unsigned practice games started")
    sys.exit(0)

if 'store' in sys.argv:
    adb("shell","am","force-stop",package)
    adb("shell","am","start","-W","-n",package+"/com.sonharf.game.UiScreenshotActivity","--es","review_stage","store-dark")
    time.sleep(3)
    click("Sonraki")
    check("store-boards","Tahtanı seç")
    click("Sonraki")
    click("K")
    click("A")
    check("store-keys",'text="KA"')
    print("Catalog preview, board art and interactive keycaps OK")
    sys.exit(0)

home()
save('lobby')
click('Kelime Avı')
click('Serbest av')
save('practice')
type_word('KALEM')
time.sleep(1)
save('guess')
assert '1 / 6' in (out/'guess.xml').read_text()
adb('shell','input','keyevent','4')
time.sleep(1)
save('return')
assert 'Kelime Kuşatması' in (out/'return.xml').read_text()
for label,name in (('Son Harf','duel'),('Kelime Kuşatması','siege'),('Kelime Atölyesi','workshop')):
    home()
    click(label)
    time.sleep(2)
    save('entered-'+name)
    assert 'Oyunlarım' not in (out/('entered-'+name+'.xml')).read_text() or 'Kelime Avı' not in (out/('entered-'+name+'.xml')).read_text()
    adb('shell','pidof',package)
print("All four home routes, local word submission, back navigation OK")
