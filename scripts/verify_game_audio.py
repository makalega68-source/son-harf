#!/usr/bin/env python3
"""Technical check of the shipped (not the older 44.1 kHz generators') game cues.

This measures files, not listener perception: it cannot certify wooden timbre or preference.
No third-party dependencies. Run before signing any APK.
"""
import argparse
import hashlib
import math
import struct
import wave
from pathlib import Path

CUES = ("bonus", "capture", "countdown", "defeat", "forge", "heartbeat", "key_click",
        "rival_move", "round_lost", "round_win", "soft_notify", "streak", "tile_land",
        "turn_start", "ui_tap", "victory", "warning", "word_accepted", "cipher_reveal", "puzzle_solved")

def verify(path):
    with wave.open(str(path), "rb") as handle:
        assert (handle.getnchannels(), handle.getsampwidth(), handle.getframerate(),
                handle.getcomptype()) == (1, 2, 24000, "NONE"), path
        rate = handle.getframerate()
        samples = struct.unpack("<%dh" % handle.getnframes(), handle.readframes(handle.getnframes()))
    seconds = len(samples) / rate
    peak = max(abs(v) for v in samples) / 32768
    rms = math.sqrt(sum(v*v for v in samples) / len(samples)) / 32768
    assert .035 <= seconds <= .65, (path, seconds)
    assert .10 <= peak <= .85 and rms >= .002, (path, peak, rms)
    # Quiet boundaries prevent an audible splice click. Keep 5 ms of near silence at the end.
    assert abs(samples[0]) <= 327 and max(map(abs, samples[-int(rate*.005):])) <= 327, path
    # First-difference energy rises with harsh high frequencies (a regression guard,
    # not a psychoacoustic model). Short wooden contacts retain room for a transient.
    ratio = sum((b-a)**2 for a,b in zip(samples,samples[1:])) / sum(v*v for v in samples)
    assert ratio < .50, (path, "excess treble/transient energy", ratio)
    print(f"{path.name} {seconds:.3f}s peak={peak:.3f} rms={rms:.3f} delta={ratio:.3f} sha256={hashlib.sha256(path.read_bytes()).hexdigest()}")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dir", type=Path, default=Path(__file__).resolve().parents[1] / "app/src/main/res/raw")
    args = parser.parse_args()
    expected = {f"sfx_{name}.wav" for name in CUES}
    actual = {p.name for p in args.dir.glob("sfx_*.wav")}
    assert expected == actual, (sorted(expected - actual), sorted(actual - expected))
    for name in sorted(expected):
        verify(args.dir / name)
    print(f"PASS: {len(expected)} game cues, PCM/headroom/quiet-tail checks.")
    battlefield = Path(__file__).resolve().parents[1] / "kale/game"
    if battlefield.is_dir():
        fingerprints = set()
        for idx in range(8):
            path = battlefield / f"{idx}.wav"
            with wave.open(str(path), "rb") as handle:
                assert (handle.getnchannels(),handle.getframerate(),handle.getsampwidth()) == (1,44100,2)
                frames = handle.getnframes()
                assert 3500 < frames < 66000
                signal = struct.unpack("<%dh" % frames,handle.readframes(frames))
            assert max(map(abs,signal[-220:])) == 0 and signal[0] == 0
            assert 0.24 < max(map(abs,signal))/32768.0 < 0.80
            fingerprints.add(hashlib.sha256(path.read_bytes()).digest())
        assert len(fingerprints)==8
        print("PASS: 8 distinct battle cues, mono PCM, headroom, fades.")

if __name__ == "__main__":
    main()
