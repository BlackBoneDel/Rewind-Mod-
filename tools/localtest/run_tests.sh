#!/usr/bin/env bash
# Dependency-free test harness runner.
#
#  - GitHub Actions: uses the real JDK (javac) when available.
#  - Restricted sandboxes: falls back to ECJ (tools/localtest/bin/ecj*.jar)
#    + the jdk4py JRE, which checks syntax/semantics and RUNS the tests.
#
# Usage: tools/localtest/run_tests.sh [--only SubstringOfTestName]
set -u
cd "$(dirname "$0")/../.." || exit 1
ROOT="$PWD"
OUT="tools/localtest/build"
BIN="tools/localtest/vendor"
rm -rf "$OUT"; mkdir -p "$OUT"

JAVA_BIN="java"
JAVAC_ARGS=""
if command -v javac >/dev/null 2>&1; then
  JAVAC_CMD="javac"
elif [ -f "$BIN/ecj-3.33.0.jar" ] && python3 -c "import jdk4py" 2>/dev/null; then
  JAVA_BIN="$(python3 -c 'from jdk4py import JAVA; print(JAVA)')"
  JAVAC_CMD="$JAVA_BIN -jar $BIN/ecj-3.33.0.jar"
  JAVAC_ARGS="-nowarn -proc:none"
else
  echo "FATAL: no javac and no local ECJ. Run tools/localtest/setup_local_tools.sh" >&2
  exit 2
fi

# Export ffmpeg path for integration tests when the local binary exists
if [ -f "$BIN/ffmpeg" ]; then
  export REWA_FFMPEG_BIN="$ROOT/$BIN/ffmpeg"
fi

echo "== compiling main sources =="
SRCS=$(find core/src/main/java api/src/main/java vulkan-bridge/src/main/java fabric-client/src/main/java -name '*.java')
# harness-only stubs of the fabric-loader API (never shipped; CI's real build
# resolves the actual loader through Loom)
SRCS="$SRCS $(find tools/localtest/src-fabric-stubs -name '*.java')"
SRCS="$SRCS tools/localtest/src/dev/rewind/test/*.java"
# shellcheck disable=SC2086
$JAVAC_CMD $JAVAC_ARGS -encoding UTF-8 -source 17 -target 17 -d "$OUT" $SRCS || exit 1

echo "== compiling tests =="
TSRCS=$(find core/src/test/java api/src/test/java tools/localtest/src -name '*.java' \
  | grep -v '/arch/ArchAntiCheatTest.java' \
  | grep -v 'ConfigPropertyFuzzTest.java')
# shellcheck disable=SC2086
$JAVAC_CMD $JAVAC_ARGS -encoding UTF-8 -source 17 -target 17 -cp "$OUT" -d "$OUT" $TSRCS || exit 1

echo "== running harness =="
set -o pipefail
"$JAVA_BIN" -cp "$OUT" dev.rewind.test.TestMain "$@" | tee /tmp/rewa_harness.log
STATUS=$?
# surface failures as check-run annotations (the only log channel some
# environments can read)
grep -E '^FAIL|^  \*' /tmp/rewa_harness.log | sed 's/^/::error::/' || true
exit $STATUS
