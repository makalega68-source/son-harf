"""Original, deterministic, dry wooden tile foley. No metallic resonances or music."""
from pathlib import Path
import wave
import numpy as np

RATE = 24000
OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
RNG = np.random.default_rng(2684)

def smooth_noise(n, width):
    return np.convolve(RNG.normal(0, 1, n), np.ones(width) / np.sqrt(width), "same")

def wood(t, hz, decay):
    # A damped hardwood block hitting a felt-backed oak board. Broad, inharmonic
    # body modes decay quickly; the high transient is only a tiny wood-fibre click.
    pitch = t + .0007 * (1 - np.exp(-t / .003))
    body = sum(g * np.sin(2*np.pi*hz*r*pitch + phase) * np.exp(-t/(decay*d))
               for r,g,d,phase in [(1,.78,1,0),(1.79,.29,.53,.4),(2.91,.13,.28,1.3),(4.37,.045,.16,.7)])
    click = (.23*smooth_noise(len(t), 9) + .08*smooth_noise(len(t), 3))*np.exp(-t/.004)
    return (body + click)*(1-np.exp(-t/.0011))

def effect(name, duration, hits, peak):
    x = np.zeros(int(duration*RATE))
    for ms, hz, decay, gain in hits:
        start = int(ms*.001*RATE)
        t = np.arange(len(x)-start)/RATE
        x[start:] += gain*wood(t, hz, decay)
    dry=x.copy()
    # Barely audible local board reflections, no long tail or ringing.
    for ms, gain in [(9,.07),(17,-.04),(26,.018)]:
        j=int(ms*.001*RATE)
        x[j:] += gain*dry[:-j]
    x -= x.mean()
    x[-int(.015*RATE):] *= np.linspace(1,0,int(.015*RATE))
    x *= peak/max(np.max(np.abs(x)),.001)
    with wave.open(str(OUT / f"sfx_{name}.wav"),"wb") as stream:
        stream.setparams((1,2,RATE,len(x),"NONE","not compressed"))
        stream.writeframes((x*32767).astype("<i2").tobytes())
    print(name, len(x), round(float(np.max(np.abs(x))),2))

if __name__ == "__main__":
    effect("key_click", .072, [(0,460,.013,1)], .43)
    effect("ui_tap", .095, [(0,370,.016,1)], .39)
    effect("tile_land", .118, [(0,292,.024,1),(14,445,.012,.23)], .62)
    effect("word_accepted", .244, [(0,270,.026,.76),(77,385,.025,1)], .59)
    effect("forge", .295, [(0,310,.017,.38),(47,220,.036,1),(116,350,.019,.49)], .64)
    effect("capture", .365, [(0,205,.04,1),(65,274,.027,.53),(148,365,.028,.78)], .67)
    effect("rival_move", .143, [(0,265,.025,.85),(21,370,.015,.22)], .48)
    effect("warning", .237, [(0,252,.021,.67),(90,226,.024,.9)], .49)
    effect("heartbeat", .302, [(0,168,.03,1),(120,170,.025,.58)], .45)
    effect("countdown", .13, [(0,326,.019,1)], .47)
    effect("bonus", .259, [(0,309,.021,.75),(61,429,.02,1)], .6)
    effect("turn_start", .198, [(0,290,.024,.65),(60,390,.018,1)], .53)
    effect("streak", .345, [(0,277,.025,.7),(67,347,.024,.8),(138,414,.026,1)], .64)
    effect("round_win", .365, [(0,236,.028,.78),(76,318,.026,.89),(153,397,.028,1)], .63)
    effect("round_lost", .258, [(0,333,.024,.7),(90,223,.031,1)], .48)
    effect("soft_notify", .142, [(0,355,.021,1)], .36)
    effect("victory", .47, [(0,218,.03,.67),(70,282,.025,.75),(150,346,.025,.82),(233,414,.031,1)], .68)
    effect("defeat", .338, [(0,300,.024,.64),(105,204,.038,.92)], .49)
