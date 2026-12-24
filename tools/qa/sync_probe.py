#!/usr/bin/env python3
"""RewindAnything QA kit — A/V sync probe (STR-01 / TC-F1-M3-05).

Analyzes a test recording that contains a synchronized visual pulse (white
flash frame) and a 1 kHz audio tone burst, then reports the exact A/V offset
in milliseconds.

Usage:
    python3 sync_probe.py --video clip.mp4 [--tolerance-ms 15]

Pipeline (no external dependencies beyond ffmpeg/ffprobe on PATH):
  1. ffprobe the container for stream layout.
  2. ffmpeg signalstats + metadata print to find the first white frame PTS.
  3. ffmpeg astats/ silencedetect to find the first loud tone burst start.
  4. Report offset = audio_start - video_start in ms; PASS < 15 ms.
"""
from __future__ import annotations

import argparse
import json
import math
import re
import shutil
import subprocess
import sys

DEFAULT_TOLERANCE_MS = 15.0


def run(cmd: list[str]) -> str:
    proc = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if proc.returncode != 0:
        raise RuntimeError(f"command failed: {' '.join(cmd)}\n{proc.stderr[-2000:]}")
    return proc.stdout + proc.stderr


def probe_streams(path: str) -> dict:
    out = run(["ffprobe", "-v", "error", "-print_format", "json",
               "-show_streams", "-show_format", path])
    return json.loads(out)


def parse_first_pulse(lines: list[str]) -> int | None:
    """First metadata line pair where YAVG > 200 (white pulse), in microseconds."""
    pts: float | None = None
    for line in lines:
        m = re.search(r"pts_time:([0-9.]+)", line)
        yavg = re.search(r"YAVG=([0-9.]+)", line)
        if m:
            pts = float(m.group(1))
        if yavg and pts is not None and float(yavg.group(1)) > 200.0:
            return int(pts * 1_000_000)
    return None


def first_white_frame_us(path: str, video_stream: int) -> int | None:
    """Find the first frame whose average luma exceeds 200 (white pulse)."""
    out = run([
        "ffmpeg", "-hide_banner", "-i", path,
        "-vf", "select=gte(scene\\,0),signalstats,metadata=print:key=lavfi.signalstats.YAVG",
        "-f", "null", "-",
    ])
    return parse_first_pulse(out.splitlines())


def parse_first_tone(lines: list[str]) -> int | None:
    """First audio metadata line pair where RMS > -20 dBFS, in microseconds."""
    pts: float | None = None
    for line in lines:
        m = re.search(r"pts_time:([0-9.]+)", line)
        rms = re.search(r"RMS_level=(-?[0-9.]+|-inf)", line)
        if m:
            pts = float(m.group(1))
        if rms and pts is not None:
            val = rms.group(1)
            if val != "-inf" and float(val) > -20.0:
                return int(pts * 1_000_000)
    return None


def first_tone_start_us(path: str, audio_stream: int) -> int | None:
    """Find the first audio moment above -20 dBFS (tone burst start)."""
    out = run([
        "ffmpeg", "-hide_banner", "-i", path,
        "-af", "atrim=start_point=0,astats=metadata=1:reset=1,"
               "ametadata=print:key=lavfi.astats.Overall.RMS_level",
        "-f", "null", "-",
    ])
    return parse_first_tone(out.splitlines())


def main() -> int:
    ap = argparse.ArgumentParser(description="RewindAnything A/V sync probe")
    ap.add_argument("--video", help="test recording containing pulse+tone")
    ap.add_argument("--tolerance-ms", type=float, default=DEFAULT_TOLERANCE_MS)
    ap.add_argument("--selftest", action="store_true")
    args = ap.parse_args()
    if args.selftest:
        pulse = parse_first_pulse(
            ["frame:0 pts:0 pts_time:0.5", "lavfi.signalstats.YAVG=235.0"])
        tone = parse_first_tone(
            ["frame:0 pts:0 pts_time:0.512", "lavfi.astats.Overall.RMS_level=-3.2"])
        silent = parse_first_tone(
            ["frame:0 pts:0 pts_time:0.1", "lavfi.astats.Overall.RMS_level=-inf"])
        ok = pulse == 500_000 and tone == 512_000 and silent is None
        print(json.dumps({"pulse_us": pulse, "tone_us": tone,
                          "silent_ignored": silent is None,
                          "verdict": "PASS" if ok else "FAIL"}))
        return 0 if ok else 1
    if not args.video:
        ap.error("--video is required (or use --selftest)")

    if shutil.which("ffprobe") is None or shutil.which("ffmpeg") is None:
        print("FATAL: ffmpeg/ffprobe not on PATH (the mod never bundles them; install FFmpeg)")
        return 2

    streams = probe_streams(args.video)
    v_idx = next((i for i, s in enumerate(streams.get("streams", []))
                  if s.get("codec_type") == "video"), None)
    a_idx = next((i for i, s in enumerate(streams.get("streams", []))
                  if s.get("codec_type") == "audio"), None)
    if v_idx is None or a_idx is None:
        print("FATAL: recording must contain both video and audio")
        return 2

    video_us = first_white_frame_us(args.video, v_idx)
    audio_us = first_tone_start_us(args.video, a_idx)
    if video_us is None or audio_us is None:
        print("FATAL: pulse/tone not found — regenerate the test media")
        return 2

    offset_ms = (audio_us - video_us) / 1000.0
    ok = abs(offset_ms) < args.tolerance_ms
    print(json.dumps({
        "video_pulse_us": video_us,
        "audio_tone_us": audio_us,
        "offset_ms": round(offset_ms, 3),
        "tolerance_ms": args.tolerance_ms,
        "verdict": "PASS" if ok else "FAIL",
    }, indent=2))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
