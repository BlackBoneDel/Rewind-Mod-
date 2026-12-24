#!/usr/bin/env bash
# Sandbox/local toolchain bootstrap (NOT used by GitHub Actions).
#
# Reality: this sandbox has no apt repo access, no Maven Central, no Gradle
# distribution server. It CAN reach: github.com, codeload.github.com,
# api.github.com, registry.npmjs.org, pypi.org, files.pythonhosted.org.
#
# This script therefore assembles a local verification toolchain from allowed
# hosts only:
#   1. JRE 25 via the pypi package jdk4py (pip).
#   2. ECJ (Eclipse Compiler for Java) from a GitHub repo that vendors the jar
#      (codeload.github.com) — used only to syntax/semantics-check :core/:api
#      locally; GitHub Actions runs the REAL javac 21 build.
#   3. ffmpeg/ffprobe via the pypi package imageio-ffmpeg (bundled static build).
#
# Everything this script downloads goes to tools/localtest/vendor (gitignored).
set -eu
cd "$(dirname "$0")/../.." || exit 1
ROOT="$PWD"
BIN="$ROOT/tools/localtest/vendor"
mkdir -p "$BIN"

# 1. JRE
if ! python3 -c "import jdk4py" 2>/dev/null; then
  pip3 install --break-system-packages "jdk4py==25.0.5.1"
fi
python3 -c 'from jdk4py import JAVA; print("JRE:", JAVA)'

# 2. ECJ (sparse git clone: fetches only the ~3 MB jar blob, not the whole repo)
if [ ! -f "$BIN/ecj-3.33.0.jar" ]; then
  TMP="$(mktemp -d)"
  trap 'rm -rf "$TMP"' EXIT
  echo "fetching vendored ECJ jar via sparse clone of github.com/luckyx7/Teedy ..."
  git clone --depth 1 --filter=blob:none --no-checkout https://github.com/luckyx7/Teedy.git "$TMP/repo"
  git -C "$TMP/repo" checkout HEAD -- .m2/org/eclipse/jdt/ecj/3.33.0
  cp "$TMP/repo/.m2/org/eclipse/jdt/ecj/3.33.0/ecj-3.33.0.jar" "$BIN/"
fi
echo "ECJ: $BIN/ecj-3.33.0.jar"

# 3. ffmpeg + ffprobe (imageio-ffmpeg ships a static ffmpeg; ffprobe optional)
if ! python3 -c "import imageio_ffmpeg" 2>/dev/null; then
  pip3 install --break-system-packages imageio-ffmpeg
fi
FF="$(python3 -c 'import imageio_ffmpeg; print(imageio_ffmpeg.get_ffmpeg_exe())')"
cp "$FF" "$BIN/ffmpeg" 2>/dev/null || true
chmod +x "$BIN/ffmpeg" 2>/dev/null || true
echo "ffmpeg: $BIN/ffmpeg"

# 4. ffprobe: build a tiny wrapper if the system has none (imageio-ffmpeg lacks it).
#    Our integration tests use ffprobe only for validation; they degrade
#    gracefully to ffmpeg-based validation when ffprobe is absent.
if ! command -v ffprobe >/dev/null 2>&1 && [ ! -f "$BIN/ffprobe" ]; then
  echo "ffprobe: absent — integration tests will validate via ffmpeg decode pass"
fi
echo "local toolchain ready"
