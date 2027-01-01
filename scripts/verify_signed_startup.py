"""Exercise the Android launcher on a fresh emulator, including a cold restart."""
from pathlib import Path
from subprocess import check_output, TimeoutExpired, CalledProcessError
import time
from xml.etree import ElementTree as ET

PACKAGE = 'com.sonharf.game'
OUTPUT = Path('startup')


def adb(*args, timeout=90):
    return check_output(['adb', *args], timeout=timeout)


def snapshot(label):
    data = adb('exec-out', 'screencap', '-p')
    assert data.startswith(b'\x89PNG')
    (OUTPUT / (label + '.png')).write_bytes(data)
    return len(data)


def has_start():
    try:
        adb('shell', 'uiautomator', 'dump', '/data/local/tmp/startup.xml', timeout=12)
        tree = ET.fromstring(adb('exec-out', 'cat', '/data/local/tmp/startup.xml'))
        labels = [a.get('text','') + ' ' + a.get('content-desc','') for a in tree.iter('node') if a.get('package') == PACKAGE]
        text = ' '.join(labels).lower()
        return 'başla' in text or 'taht seni' in text or 'start' in text
    except (TimeoutExpired, CalledProcessError, ET.ParseError):
        return False


def launch(label):
    start = time.monotonic()
    result = adb('shell','am','start','-W','-a','android.intent.action.MAIN','-c',
                 'android.intent.category.LAUNCHER','-n', PACKAGE+'/.LauncherMascotHappy')
    print(result.decode(), flush=True)
    for deadline in (5,12,22,42,70,95):
        time.sleep(max(0, start + deadline - time.monotonic()))
        size = snapshot(label+'-'+str(deadline))
        pid = adb('shell','pidof', PACKAGE).strip()
        state = adb('shell','dumpsys','activity','activities').decode(errors='replace')
        foreground = any('ResumedActivity' in line and PACKAGE in line for line in state.splitlines())
        print(label, 'elapsed', round(time.monotonic()-start,1), 'png bytes', size,
              'pid', pid, 'foreground', foreground, flush=True)
        if size > 200000 and pid and foreground and has_start():
            time.sleep(2)
            assert snapshot(label+'-ready') > 200000
            print('PASS',label,'launcher controls visible', flush=True)
            return
    raise RuntimeError(label+' failed to show the start screen')


if __name__ == '__main__':
    OUTPUT.mkdir(exist_ok=True)
    adb('wait-for-device')
    adb('install','-r','phone/Kelime-Tahti-v75.apk',timeout=180)
    adb('logcat','-b','crash','-c')
    adb('shell','input','keyevent','KEYCODE_WAKEUP')
    adb('shell','wm','dismiss-keyguard')
    try:
        launch('first')
        adb('shell','am','force-stop',PACKAGE)
        time.sleep(2)
        launch('again')
    finally:
        crash = adb('logcat','-b','crash','-d')
        print('Crash buffer bytes',len(crash))
        events = adb('logcat','-d','ActivityTaskManager:I','ActivityManager:I','*:S').decode(errors='replace')
        for line in events.splitlines():
            if PACKAGE in line and ('Displayed ' in line or 'ANR in ' in line):
                print(line[:230])
        assert not crash
