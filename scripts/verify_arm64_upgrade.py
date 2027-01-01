"""Install V76 in place over the earlier signed ARM64 app, on a clean Android emulator."""
import hashlib
from pathlib import Path
import time
import re
from zipfile import ZipFile
from verify_signed_startup import PACKAGE, OUTPUT, adb, launch

old = Path('old/Kelime-Tahti-v75-ARM64.apk')
new = Path('new/Kelime-Tahti-v76-ARM64.apk')


def verify_assets():
    with ZipFile(old) as before, ZipFile(new) as after:
        names = [p for p in before.namelist() if p.startswith(
            ('assets/dictionary/', 'assets/models/', 'assets/word_siege_mascot/', 'lib/arm64-v8a/'))]
        assert any('dictionary/tr.txt' in p for p in names)
        assert 'lib/arm64-v8a/libgodot_android.so' in names
        for p in names:
            assert hashlib.sha256(before.read(p)).digest() == hashlib.sha256(after.read(p)).digest(), p
        print('PASS retained dictionaries, models, mascots and native libraries', len(names), flush=True)


def info(expected):
    dump = adb('shell','dumpsys','package',PACKAGE).decode()
    assert 'versionCode='+str(expected)+' ' in dump
    app_id = re.search(r'(?:appId|userId)=(\d+)',dump)
    first = re.search(r'firstInstallTime=([^\n]+)',dump)
    assert first and app_id
    return first[1],app_id[1]


if __name__=='__main__':
    verify_assets()
    OUTPUT.mkdir(exist_ok=True)
    adb('wait-for-device')
    adb('install',str(old),timeout=180)
    adb('logcat','-b','crash','-c')
    adb('shell','input','keyevent','KEYCODE_WAKEUP')
    adb('shell','wm','dismiss-keyguard')
    launch("original")
    prior=info(75)
    adb('shell','am','force-stop',PACKAGE)
    time.sleep(1.1)
    adb('install','-r',str(new),timeout=180)
    assert prior==info(76)
    launch("updated")
    crash=adb('logcat','-b','crash','-d')
    assert not crash
    print("PASS installed V76 over V75 in place, same application UID and original install time",flush=True)
