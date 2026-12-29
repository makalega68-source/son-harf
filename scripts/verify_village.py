import subprocess, time, re
from xml.etree import ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args],timeout=50)

def start():
    adb("shell","am","force-stop","com.sonharf.game")
    adb("shell","am","start","-W","-n","com.sonharf.game/.UiScreenshotActivity","--es","review_stage","village")
    time.sleep(3)

def locate(label):
    path="/sdcard/village.xml"
    for _ in range(5):
        adb("shell","rm","-f",path)
        try:
            adb("shell","uiautomator","dump",path)
            root=ET.fromstring(adb("exec-out","cat",path))
            labels=[n.get("text","") for n in root.iter("node")]
            for n in root.iter("node"):
                if n.get("text")==label:
                    return list(map(int,re.findall(r"\d+",n.get("bounds"))))
        except (ET.ParseError,subprocess.CalledProcessError):
            labels=[]
        time.sleep(1)
    raise AssertionError((label,labels))

def tap(label):
    a,b,c,d=locate(label)
    adb("shell","input","tap",str((a+c)//2),str((b+d)//2))
    time.sleep(.5)

for before,after in [("Geceye geç","Gündüze geç"),("Gündüze geç","Geceye geç")]:
    start()
    locate("Haftalık altın sancak kazanıldı")
    tap("Evimi ve köyümü düzenle")
    tap(before)
    locate(after)
print("PASS: village prestige, theme change, persistence and restoration")
