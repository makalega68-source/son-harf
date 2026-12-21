"""Run with adb against the isolated offline debug activity. No account or billing calls."""
import re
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
            focus = adb('shell','dumpsys','window').decode(errors='ignore')
            if any('mCurrentFocus' in line and 'Not Responding' in line and package not in line for line in focus.splitlines()):
                adb('shell','input','keyevent','KEYCODE_BACK')
        time.sleep(.7)
    (out/'interrupted.png').write_bytes(adb('exec-out','screencap','-p'))
    raise RuntimeError('No active game window')
def click(label):
    print('Trying',label,flush=True)
    for _ in range(3):
        root = xml()
        for node in root.iter('node'):
            if not any(' '.join(label.split()) == ' '.join(value.split()) for value in
                       (node.get('text',''),node.get('content-desc',''))): continue
            x,y,x2,y2 = map(int,re.findall(r'\d+', node.get('bounds')))
            if x2<=x or y2<=y: continue
            adb('shell','input','tap',str((x+x2)//2),str((y+y2)//2))
            time.sleep(.35)
            return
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

home()
save('lobby')
click('Kelime Avı')
click('Serbest av')
save('practice')
for letter in 'KALEM':
    click(letter)
click('GÖNDER  ➤')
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
