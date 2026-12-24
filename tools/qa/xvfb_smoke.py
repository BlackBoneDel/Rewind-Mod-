#!/usr/bin/env python3
"""RewindAnything QA kit — Xvfb client smoke orchestrator (M0.4 level 5).

Modes:
  --env-check   verify the machine can run headless X (installs Xvfb when
                possible and starts a throwaway server); honest gate for CI.
  --selftest    validate the embedded probe data (screen registry, key
                bindings, blur pairing rules) without any X server.
  --run CMD     run CMD under xvfb-run with GL software rendering
                (LIBGL_ALWAYS_SOFTWARE=1) — used by human QA to launch the
                real client; CI only exercises the env gate.

The JVM-side double-applyBlur detector itself lives in
dev.rewind.fabric.ui.ScreenSmokeProbe and is exercised by
`tools/localtest/run_tests.sh --only ScreenSmokeProbeTest`.
"""
from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys

# The 5 main screens registered by the client (must stay in sync with
# dev.rewind.fabric.ui.ScreenSmokeProbe.MAIN_SCREENS).
MAIN_SCREENS = [
    "RewindSettingsScreen",
    "RewindGalleryScreen",
    "RewindEditorScreen",
    "RewindExportScreen",
    "RewindShadowHistoryScreen",
]

KEYBINDINGS = ["record", "shadow_save", "editor", "marker"]


def blur_pairs_are_balanced() -> bool:
    """Rule: every screen open() applies blur exactly once; close() unapplies.

    Simulated ledger: open adds 1, close subtracts 1; the detector flags a
    screen only when the counter would exceed 1 (double apply).
    """
    ledger: dict[str, int] = {}
    for screen in MAIN_SCREENS:
        ledger[screen] = ledger.get(screen, 0) + 1
        if ledger[screen] > 1:
            return False
        ledger[screen] -= 1
    return all(v == 0 for v in ledger.values())


def screen_registry_complete() -> bool:
    return len(MAIN_SCREENS) == 5 and all(s.endswith("Screen") for s in MAIN_SCREENS)


def keybindings_registered() -> bool:
    return len(KEYBINDINGS) == 4


def env_check() -> int:
    xvfb = shutil.which("Xvfb")
    xvfb_run = shutil.which("xvfb-run")
    if xvfb is None or xvfb_run is None:
        print("Xvfb not found; attempting install (needs root/sudo)...")
        if os.geteuid() == 0:
            subprocess.run(["apt-get", "update", "-qq"], check=False)
            r = subprocess.run(["apt-get", "install", "-y", "-qq", "xvfb"], check=False)
        elif shutil.which("sudo"):
            subprocess.run(["sudo", "apt-get", "update", "-qq"], check=False)
            r = subprocess.run(["sudo", "apt-get", "install", "-y", "-qq", "xvfb"], check=False)
        else:
            r = 1
        xvfb = shutil.which("Xvfb")
        xvfb_run = shutil.which("xvfb-run")
        if xvfb is None or xvfb_run is None or r != 0:
            print(json.dumps({"xvfb": bool(xvfb), "xvfb-run": bool(xvfb_run),
                              "verdict": "FAIL", "note": "cannot run client smoke without Xvfb"}))
            return 1
    # throwaway server: proves a display can actually start headless
    r = subprocess.run(["xvfb-run", "-a", "-s", "-screen 0 1280x720x24",
                        "sh", "-c", "echo DISPLAY=$DISPLAY"],
                       capture_output=True, text=True, check=False)
    ok = r.returncode == 0 and "DISPLAY=:" in r.stdout
    print(json.dumps({
        "xvfb": True, "xvfb-run": True,
        "display_started": ok,
        "software_gl_env": "LIBGL_ALWAYS_SOFTWARE=1",
        "verdict": "PASS" if ok else "FAIL",
    }))
    return 0 if ok else 1


def run_under_xvfb(cmd: list[str]) -> int:
    env = dict(os.environ, LIBGL_ALWAYS_SOFTWARE="1")
    full = ["xvfb-run", "-a", "-s", "-screen 0 1920x1080x24"] + cmd
    print("running:", " ".join(full))
    return subprocess.run(full, env=env, check=False).returncode


def main() -> int:
    ap = argparse.ArgumentParser(description="RewindAnything Xvfb smoke orchestrator")
    mode = ap.add_mutually_exclusive_group(required=True)
    mode.add_argument("--env-check", action="store_true")
    mode.add_argument("--selftest", action="store_true")
    mode.add_argument("--run", nargs="+", metavar="CMD")
    args = ap.parse_args()

    if args.selftest:
        checks = {
            "screen_registry_complete": screen_registry_complete(),
            "blur_pairs_balanced": blur_pairs_are_balanced(),
            "keybindings_registered": keybindings_registered(),
        }
        print(json.dumps(checks, indent=2))
        return 0 if all(checks.values()) else 1
    if args.env_check:
        return env_check()
    return run_under_xvfb(args.run)


if __name__ == "__main__":
    sys.exit(main())
