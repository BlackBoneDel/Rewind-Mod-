#!/usr/bin/env python3
"""RewindAnything QA kit — frametime comparison (STR-01 / INV-06).

Compares frametimes of a baseline session vs a session recorded with
RewindAnything active (1080p60, F11/F3+T/resize stress) and reports
p50/p95/p99 deltas plus the mean FPS drop. Target: mean drop <= 5% and
p95 overhead <= 1.5 ms.

Frametime source (either):
  * --frames-csv baseline.csv,recorded.csv  (frame_index,frametime_ms)
  * --video baseline.mp4,recorded.mp4       (ffprobe packet timestamps)
"""
from __future__ import annotations

import argparse
import csv
import json
import subprocess
import sys


def frametimes_from_video(path: str) -> list[float]:
    out = subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "v:0",
         "-show_entries", "packet=pts_time", "-of", "csv=p=0", path],
        capture_output=True, text=True, check=True).stdout
    pts = sorted(float(x) for x in out.splitlines() if x.strip())
    if len(pts) < 3:
        raise RuntimeError(f"not enough frames in {path}")
    deltas = [(b - a) * 1000.0 for a, b in zip(pts, pts[1:])]
    # filter VFR outliers caused by container rounding
    return [d for d in deltas if 0.5 < d < 500.0]


def frametimes_from_csv(path: str) -> list[float]:
    with open(path, newline="") as fh:
        rows = list(csv.reader(fh))
    return [float(r[1]) for r in rows[1:] if len(r) >= 2]


def pct(values: list[float], p: float) -> float:
    """Nearest-rank percentile (deterministic, no statistics dependency)."""
    if not values:
        raise ValueError("empty series")
    ordered = sorted(values)
    idx = max(0, min(len(ordered) - 1, -(-p * len(ordered) // 100) - 1))
    return ordered[idx]


def main() -> int:
    ap = argparse.ArgumentParser(description="RewindAnything frametime comparator")
    ap.add_argument("--video", help="baseline.mp4,recorded.mp4")
    ap.add_argument("--frames-csv", help="baseline.csv,recorded.csv")
    ap.add_argument("--selftest", action="store_true")
    args = ap.parse_args()
    if args.selftest:
        base = [16.67] * 100
        rec = [17.00] * 90 + [20.00] * 10
        drop = (sum(rec) / len(rec) - sum(base) / len(base)) / (sum(base) / len(base)) * 100
        overhead = pct(rec, 95) - pct(base, 95)
        ok = abs(drop - 3.779) < 0.01 and abs(overhead - 3.33) < 0.01 and pct(base, 50) == 16.67
        print(json.dumps({"drop_pct": round(drop, 3), "p95_overhead_ms": round(overhead, 3),
                          "verdict": "PASS" if ok else "FAIL"}))
        return 0 if ok else 1
    if not args.video and not args.frames_csv:
        ap.error("provide --video or --frames-csv (or use --selftest)")

    if args.video:
        base, rec = (frametimes_from_video(p) for p in args.video.split(","))
    elif args.frames_csv:
        base, rec = (frametimes_from_csv(p) for p in args.frames_csv.split(","))
    else:
        ap.error("provide --video or --frames-csv")

    base_mean = sum(base) / len(base)
    rec_mean = sum(rec) / len(rec)
    drop_pct = (rec_mean - base_mean) / base_mean * 100.0
    overhead_p95 = pct(rec, 95) - pct(base, 95)

    report = {
        "baseline_frames": len(base),
        "recorded_frames": len(rec),
        "baseline_p50_ms": round(pct(base, 50), 3),
        "baseline_p95_ms": round(pct(base, 95), 3),
        "baseline_p99_ms": round(pct(base, 99), 3),
        "recorded_p50_ms": round(pct(rec, 50), 3),
        "recorded_p95_ms": round(pct(rec, 95), 3),
        "recorded_p99_ms": round(pct(rec, 99), 3),
        "mean_fps_drop_pct": round(drop_pct, 2),
        "p95_overhead_ms": round(overhead_p95, 3),
        "criteria": {"mean_drop_le_pct": 5.0, "p95_overhead_le_ms": 1.5},
        "verdict": "PASS" if drop_pct <= 5.0 and overhead_p95 <= 1.5 else "FAIL",
    }
    print(json.dumps(report, indent=2))
    return 0 if report["verdict"] == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
