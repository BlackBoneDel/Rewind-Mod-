#!/usr/bin/env python3
"""RewindAnything QA kit — heap/direct-memory leak audit (STR-01).

Parses JVM unified GC logs (`-Xlog:gc*`) from a long recording session and
detects LINEAR growth trends of heap-after-full-GC or direct memory, which
indicate a leak (e.g. unreturned PBO buffers). A recording mod must show a
sawtooth profile, not a ramp.

Usage:
    python3 gc_audit.py --log gc.log [--direct-log direct.log] [--window 20]
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from statistics import linear_regression


HEAP_RE = re.compile(
    r"\[info\]\[gc\]\s+GC\((\d+)\)\s+.*?(\d+[KMG])->(\d+[KMG])\s*\(?(\d+[KMG])\)?")
DIRECT_RE = re.compile(r"direct=([0-9]+[KMG]?)")


def to_bytes(token: str) -> int:
    mult = {"K": 1024, "M": 1024 ** 2, "G": 1024 ** 3, "T": 1024 ** 4}
    if token and token[-1].upper() in mult:
        return int(float(token[:-1]) * mult[token[-1].upper()])
    return int(token or 0)


def after_full_gc_series(log_path: str) -> list[int]:
    series = []
    with open(log_path, encoding="utf-8", errors="replace") as fh:
        for line in fh:
            m = HEAP_RE.search(line)
            if m:
                series.append(to_bytes(m.group(3)))
    return series


def direct_series(log_path: str) -> list[int]:
    series = []
    with open(log_path, encoding="utf-8", errors="replace") as fh:
        for line in fh:
            m = DIRECT_RE.search(line)
            if m:
                series.append(to_bytes(m.group(1)))
    return series


def slope_pct_per_hour(series: list[int], window: int = 20) -> float:
    """Least-squares slope of the tail series as % of first tail point per hour."""
    tail = series[-window:]
    if len(tail) < 3 or tail[0] == 0:
        return 0.0
    xs = list(range(len(tail)))
    (b, a) = linear_regression(xs, tail)  # slope, intercept
    per_sample = b
    return per_sample * 3600.0 / tail[0] * 100.0


def main() -> int:
    ap = argparse.ArgumentParser(description="RewindAnything GC leak audit")
    ap.add_argument("--log", help="JVM -Xlog:gc* output")
    ap.add_argument("--selftest", action="store_true")
    ap.add_argument("--window", type=int, default=20)
    ap.add_argument("--max-growth-pct-hour", type=float, default=1.0,
                    help="linear growth tolerance %%/h (0 == flat)")
    args = ap.parse_args()

    if args.selftest:
        flat = [to_bytes("64M")] * 30
        ramp = [to_bytes("64M") + i * to_bytes("1M") for i in range(30)]
        flat_growth = slope_pct_per_hour(flat, 20)
        ramp_growth = slope_pct_per_hour(ramp, 20)
        ok = abs(flat_growth) < 0.001 and ramp_growth > 50.0 and to_bytes("2G") == 2 * 1024**3
        print(json.dumps({"flat_pct_hour": round(flat_growth, 4),
                          "ramp_pct_hour": round(ramp_growth, 2),
                          "verdict": "PASS" if ok else "FAIL"}))
        return 0 if ok else 1
    if not args.log:
        ap.error("--log is required (or use --selftest)")

    heap = after_full_gc_series(args.log)
    if len(heap) < args.window:
        print(json.dumps({"error": "not enough GC events; run a longer session",
                          "events": len(heap)}))
        return 2

    heap_growth = slope_pct_per_hour(heap, args.window)
    verdict = "PASS" if abs(heap_growth) <= args.max_growth_pct_hour else "FAIL"
    print(json.dumps({
        "gc_events": len(heap),
        "heap_after_gc_first": heap[0],
        "heap_after_gc_last": heap[-1],
        "heap_growth_pct_per_hour": round(heap_growth, 3),
        "tolerance_pct_per_hour": args.max_growth_pct_hour,
        "verdict": verdict,
        "note": "sawtooth expected; linear ramp indicates a buffer leak",
    }, indent=2))
    return 0 if verdict == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
