"""Reproducible short non-musical game effects. No samples and no runtime synthesis."""
from pathlib import Path
import wave
import numpy as np

RATE = 32000
OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
RNG = np.random.default_rng(2684)


def air(t, width):
    n = RNG.normal(0, 1, len(t))
    return np.convolve(n, np.ones(width)/np.sqrt(width), "same")


def strike(t, freq, decay, material):
    shape = {
        'ash': [(1,.75,1),(2.77,.48,.49),(5.62,.29,.26),(8.41,.12,.19)],
        'steel': [(1,.61,1),(1.018,.32,1.17),(2.32,.4,.46),(3.94,.24,.22),(6.39,.09,.35)],
        'felt': [(1,.79,1),(1.53,.37,.8),(2.57,.1,.4)],
        'stone': [(1,.82,1),(1.41,.31,.5),(3.76,.38,.58),(6.85,.18,.33)],
    }[material]
    body = sum(a*np.sin(2*np.pi*freq*ratio*(t+.00055*(1-np.exp(-t/.004)))) *
               np.exp(-t/(decay*d)) for ratio,a,d in shape if ratio*freq < RATE*.4)
    texture = (air(t,4)*.26+air(t,17)*.24)*np.exp(-t/min(.009,decay/3))
    return (body+texture)*(1-np.exp(-t/.0008))


def effect(name, duration, hits, peak, swells=()):
    x = np.zeros(int(duration*RATE))
    for ms, freq, decay, gain, material in hits:
        offset = int(ms*.001*RATE)
        t = np.arange(len(x)-offset)/RATE
        x[offset:] += strike(t,freq,decay,material)*gain
    t = np.arange(len(x))/RATE
    for centre, width, gain, smooth in swells:
        envelope = np.exp(-.5*((t-centre)/width)**2)
        x += envelope*gain*(air(t,smooth)-.5*air(t,smooth*5))
    # Quiet short room reflections improve depth on mono phone speakers.
    dry = x.copy()
    for ms, gain in [(13,.086),(22,-.055),(39,.041),(55,.027)]:
        i = int(ms*.001*RATE)
        x[i:] += gain*dry[:-i]
    x *= np.minimum(t/.001,1)*np.minimum((duration-t)/.018,1)
    x = np.tanh(x*.8)
    x *= peak/np.max(np.abs(x))
    pcm = np.rint(x*32767).astype("<i2")
    assert np.max(np.abs(pcm))<28000 and np.isfinite(x).all()
    assert abs(int(pcm[0]))<=1 and abs(int(pcm[-1]))<100
    with wave.open(str(OUT/("sfx_"+name+".wav")), "wb") as stream:
        stream.setparams((1,2,RATE,len(x),"NONE","not compressed"))
        stream.writeframes(pcm.tobytes())
    print(name,len(x),round(20*np.log10(np.sqrt(np.mean(x*x))),1),"dBFS")


if __name__ == "__main__":
    effect("key_click",.086,[(0,670,.012,.72,"ash"),(7,317,.016,.5,"ash")],.60)
    effect("ui_tap",.119,[(0,458,.019,.58,"ash"),(11,1071,.026,.22,"steel")],.53)
    effect("word_accepted",.365,[(0,268,.051,.75,"ash"),(38,822,.095,.56,"steel"),(54,1633,.04,.16,"steel")],.71,[(.031,.022,.083,9)])
    effect("tile_land",.157,[(0,334,.029,.80,"ash"),(9,740,.017,.28,"stone"),(28,297,.016,.12,"ash")],.67)
    effect("forge",.491,[(0,882,.02,.45,"steel"),(54,285,.04,.5,"stone"),(111,176,.07,1,"felt"),(113,489,.046,.78,"steel"),(189,1286,.068,.31,"steel")],.78,[(.085,.03,.14,11),(.22,.042,.064,23)])
    effect("capture",.596,[(0,179,.074,.81,"felt"),(26,378,.042,.44,"stone"),(62,492,.026,.27,"stone"),(111,264,.049,.3,"ash"),(145,936,.126,.42,"steel")],.77,[(.059,.05,.17,19),(.2,.09,.055,8)])
    effect("rival_move",.235,[(39,359,.035,.61,"stone"),(58,182,.041,.48,"felt")],.61,[(.031,.02,.143,18)])
    effect("warning",.235,[(0,283,.037,.59,"felt"),(48,203,.033,.48,"ash")],.60,[(.055,.027,.105,14)])
    effect("heartbeat",.431,[(0,124,.037,.84,"felt"),(137,112,.053,.55,"felt"),(139,222,.039,.33,"ash")],.74)
    effect("streak",.512,[(18,278,.056,.75,"ash"),(73,672,.083,.5,"steel"),(85,1335,.09,.29,"steel")],.72,[(.063,.046,.15,12),(.195,.058,.029,10)])
    effect("victory",1.12,[(0,190,.108,.91,"felt"),(46,480,.097,.5,"steel"),(124,965,.26,.46,"steel"),(167,1917,.145,.17,"steel")],.78,[(.13,.065,.14,14),(.394,.19,.052,24),(.46,.158,.018,5)])
    effect("defeat",.762,[(0,286,.058,.67,"ash"),(79,172,.119,.66,"felt"),(118,339,.077,.23,"steel")],.63,[(.132,.092,.123,32)])
