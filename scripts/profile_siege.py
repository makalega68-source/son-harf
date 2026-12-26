"""Compare real Android idle rendering of the previous and current Siege screen."""
import argparse,json,re,subprocess,time,os
from pathlib import Path
from verify_circuit import rgb_rows
p=argparse.ArgumentParser();p.add_argument('--baseline');args=p.parse_args()
def adb(*a,check=True):
    return subprocess.run(['adb',*a],capture_output=True,check=check,timeout=45).stdout
assert adb('shell','getprop','ro.kernel.qemu').strip()==b'1','Profiling installer is emulator-only'
if args.baseline:
    adb('uninstall','com.sonharf.game',check=False)
    adb('install','-t',args.baseline)
    adb('shell','am','start','-W','-n','com.sonharf.game/.UiScreenshotActivity','--es','game_stage','sculpted-board')
    time.sleep(2)
adb('shell','input','keyevent','3');time.sleep(2)
adb('shell','am','force-stop','com.sonharf.game')
adb('shell','am','start','-W','-n','com.sonharf.game/.UiScreenshotActivity','--es','game_stage','premium-board','--ez','board_motion','true')
time.sleep(4)
adb('shell','dumpsys','gfxinfo','com.sonharf.game','reset')
time.sleep(6)
raw=adb('shell','dumpsys','gfxinfo','com.sonharf.game').decode(errors='replace')
m=re.search(r'Total frames rendered:\s*(\d+)',raw)
assert m,'Missing Android frame statistics'
result={'frames_in_six_idle_seconds':int(m.group(1)),'android_api':35}
def snapshot(stage):
    frame=adb('exec-out','screencap','-p')
    if not args.baseline:
        Path('Game-revision-profile-'+stage+'-Android.png').write_bytes(frame)
    return frame

def difference(a,b):
    # Sample just the central playing field, ignoring status bar, player cards and notices.
    def points(data):
        w,h,step,rows=rgb_rows(data)
        return [tuple(rows[y][x*step:x*step+3]) for y in range(h//3,3*h//5,12)
                for x in range(w//6,5*w//6,12)]
    left,right=points(a),points(b)
    return round(sum(max(abs(a-b) for a,b in zip(p,q))>20 for p,q in zip(left,right))/len(left),4)

before=snapshot("fit")
# Inject a genuine two-pointer MotionEvent stream. Two ordinary taps do not zoom.
sdk=Path(os.environ['ANDROID_HOME']); build=Path('pinch-tool');build.mkdir(exist_ok=True)
jar=build/'pinch.jar'
if not jar.exists():
    subprocess.run(['javac','-source','8','-target','8','-cp',str(sdk/'platforms/android-36/android.jar'),'-d',str(build),'scripts/SiegePinch.java'],check=True,timeout=45)
    subprocess.run([str(sdk/'build-tools/36.0.0/d8'),'--min-api','26','--lib',str(sdk/'platforms/android-36/android.jar'),'--output',str(build),str(build/'SiegePinch.class')],check=True,timeout=45)
    import zipfile
    with zipfile.ZipFile(jar,'w') as z: z.write(build/'classes.dex','classes.dex')
adb('push',str(jar),'/data/local/tmp/siege-pinch.jar')
assert b'PINCH_OK' in adb('shell','env','CLASSPATH=/data/local/tmp/siege-pinch.jar','app_process','/system/bin','SiegePinch')
time.sleep(2)
result['two_pointer_zoom_injected']=True
zoom=snapshot('zoom')
adb('shell','dumpsys','gfxinfo','com.sonharf.game','reset')
for i in range(3):
    adb('shell','input','swipe','540','1000','760','1190','560')
    if i==0:
        time.sleep(.65)
        shifted=snapshot('shift')
    adb('shell','input','swipe','760','1190','540','1000','560')
time.sleep(1)
moving=adb('shell','dumpsys','gfxinfo','com.sonharf.game').decode(errors='replace')
result['pan_frame_percentiles_ms']={k:int(v) for k,v in re.findall(r'(50th|90th|95th|99th) percentile:\s*(\d+)ms',moving)}
result['pan_frames_rendered']=int(re.search(r'Total frames rendered:\s*(\d+)',moving).group(1))
result['zoom_change']=difference(before,zoom)
result['pan_change']=difference(zoom,shifted)
result['motion_sample_valid']=result['pan_frames_rendered']>=5 and min(result['zoom_change'],result['pan_change'])>.025
if not result['motion_sample_valid']:
    result['pan_frame_percentiles_ms']={}
result['scope']='Android emulator, identical synthetic scene and six pan gestures; not physical-device FPS'
raw += '\nPAN GESTURES\n' + moving

if args.baseline:
    Path('Siege-Baseline-Profile.json').write_text(json.dumps(result))
    Path('Siege-Baseline-gfx.txt').write_text(raw)
    adb('uninstall','com.sonharf.game')
else:
    previous=json.loads(Path('Siege-Baseline-Profile.json').read_text())
    comparable=previous['frames_in_six_idle_seconds']>=20
    if comparable:
        assert result['frames_in_six_idle_seconds']<=max(8,previous['frames_in_six_idle_seconds']*.30),(previous,result)
    report={'previous':previous,'current':result,'comparison_valid':comparable,'scope':'Same synthetic Pan game, mascot hidden, six idle seconds; emulator measurement, not a physical-device FPS claim.'}
    Path('Siege-Render-Profile.json').write_text(json.dumps(report,indent=2))
    Path('Siege-Current-gfx.txt').write_text(raw)
    print('PASS Android idle renderer profile:',json.dumps(report),flush=True)
    assert result['motion_sample_valid'],('No verified zoom or pan motion',result)
