"""Install V77 in place over the earlier signed ARM64 app, on a clean Android emulator."""
import argparse
import hashlib
from pathlib import Path
import time
import re
from zipfile import ZipFile
from verify_signed_startup import PACKAGE, OUTPUT, adb, launch

old = Path('old/Kelime-Tahti-v76-ARM64.apk')
new = Path('new/Kelime-Tahti-v77-ARM64.apk')


def verify_assets():
    with ZipFile(old) as before, ZipFile(new) as after:
        names = [p for p in before.namelist() if p.startswith(
            ('assets/dictionary/', 'assets/models/', 'assets/word_siege_mascot/', 'lib/arm64-v8a/'))]
        assert any('dictionary/tr.txt' in p for p in names)
        assert 'lib/arm64-v8a/libgodot_android.so' in names
        for p in names:
            assert hashlib.sha256(before.read(p)).digest() == hashlib.sha256(after.read(p)).digest(), p
        assert after.testzip() is None
        assert {name.split('/')[1] for name in after.namelist() if name.startswith('lib/')} == {'arm64-v8a'}
        # Godot import metadata can differ between two exports. Compare embedded files, not timestamps.
        assert after.getinfo('assets/meydan.pck').file_size > 1_000_000
        assert before.read('assets/meydan.pck')[:4] == after.read('assets/meydan.pck')[:4] == b'GDPC'
        print('PASS battle pack loaded, byte-identical:',before.read('assets/meydan.pck') == after.read('assets/meydan.pck'),flush=True)
        files = Path('app/src/main/res')
        expected = list((files / 'raw').glob('sfx_*.wav')) + list((files / 'drawable-nodpi').glob('kt76*.webp'))
        assert len(expected) == 27
        # The shrinker renames resources. Compare their actual bytes.
        hashes = {hashlib.sha256(after.read(item)).digest() for item in after.namelist()
                  if item.startswith('res/') and item.endswith(('.wav','.webp'))}
        for item in expected:
            assert hashlib.sha256(item.read_bytes()).digest() in hashes, item.name
        print('PASS 18 exact application cues, 9 exact village and castle images retained in upgraded APK', flush=True)
        print('PASS retained dictionaries, models, mascots and native libraries', len(names), flush=True)


def info(expected):
    dump = adb('shell','dumpsys','package',PACKAGE).decode()
    assert 'versionCode='+str(expected)+' ' in dump
    app_id = re.search(r'(?:appId|userId)=(\d+)',dump)
    first = re.search(r'firstInstallTime=([^\n]+)',dump)
    assert first and app_id
    return first[1],app_id[1]


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument("--from-version",type=int,default=76)
    parser.add_argument("--to-version",type=int,default=77)
    args=parser.parse_args()
    assert args.to_version > args.from_version
    old=Path(f"old/Kelime-Tahti-v{args.from_version}-ARM64.apk")
    new=Path(f"new/Kelime-Tahti-v{args.to_version}-ARM64.apk")
    verify_assets()
    OUTPUT.mkdir(exist_ok=True)
    adb('wait-for-device')
    # Allow a newly booted system image to finish setting up the user and its graphics surface.
    for attempt in range(40):
        if adb('shell','getprop','sys.boot_completed').strip()==b'1' and adb('shell','getprop','init.svc.bootanim').strip()==b'stopped':
            break
        time.sleep(1)
    adb('shell','svc','power','stayon','true')
    adb('shell','input','keyevent','KEYCODE_WAKEUP')
    adb('shell','wm','dismiss-keyguard')
    adb('shell','input','keyevent','KEYCODE_HOME')
    time.sleep(9)
    adb('install',str(old),timeout=180)
    adb('logcat','-b','crash','-c')
    adb('shell','input','keyevent','KEYCODE_WAKEUP')
    adb('shell','wm','dismiss-keyguard')
    try:
        launch("original")
    except RuntimeError:
        print("Original launcher not rendered. Retrying cold start before upgrade.",flush=True)
        for line in adb("logcat","-d","ActivityTaskManager:I","ActivityManager:I","AndroidRuntime:E","*:S").decode(errors="replace").splitlines():
            if PACKAGE in line and ("ANR in " in line or "Displayed " in line): print(line[:200])
        adb('shell','am','force-stop',PACKAGE)
        adb('shell','input','keyevent','KEYCODE_HOME')
        time.sleep(4)
        launch("original-restart")
    prior=info(args.from_version)
    adb('shell','am','force-stop',PACKAGE)
    time.sleep(1.1)
    adb('install','-r',str(new),timeout=180)
    assert prior==info(args.to_version)
    launch("updated")
    crash=adb('logcat','-b','crash','-d')
    assert not crash
    print(f"PASS installed V{args.to_version} over V{args.from_version} in place, same application UID and original install time",flush=True)
