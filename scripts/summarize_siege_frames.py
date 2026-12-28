"""Summarize Android window frame metrics without claiming physical-device FPS."""
import csv
import math
import statistics
import sys

with open(sys.argv[1], newline="") as file:
    samples = sorted(int(row["total_duration_ns"]) / 1e6 for row in csv.DictReader(file))
if len(samples) < 15 or any(not math.isfinite(x) or x <= 0 for x in samples):
    raise SystemExit("Insufficient valid frame samples")
p95 = samples[math.ceil(len(samples) * .95) - 1]
print(f"Siege motion: {len(samples)} frames; min={samples[0]:.2f}ms "
      f"median={statistics.median(samples):.2f}ms p95={p95:.2f}ms "
      f"max={samples[-1]:.2f}ms within_60Hz_budget={sum(x <= 1000/60 for x in samples)}/{len(samples)}")
print("Software-rendered debug emulator: these window-latency metrics are not a physical-device FPS guarantee.")
