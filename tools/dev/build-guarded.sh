#!/usr/bin/env bash
# Runs Gradle with a disk guard, for the dev laptop whose C: drive is nearly full.
# Gradle, the Kotlin daemon and a growing Windows pagefile can fill C: mid-build and crash
# the machine's other apps; this stops the build first.
#
# Usage (Git Bash, from the repo root):
#   bash tools/dev/build-guarded.sh build.log assembleDebug test lint
#
# Env: JAVA_HOME (default: Android Studio's JBR at E:/Android/jbr), GUARD_MB (default 200),
#      GUARD_DRIVE (default /c).
export JAVA_HOME="${JAVA_HOME:-E:/Android/jbr}"
LOG="$1"; shift
DRIVE="${GUARD_DRIVE:-/c}"
./gradlew "$@" --console=plain > "$LOG" 2>&1 &
pid=$!
low=999999
while kill -0 $pid 2>/dev/null; do
  free=$(df -m "$DRIVE" | awk 'NR==2{print $4}')
  [ "$free" -lt "$low" ] && low=$free
  if [ "$free" -lt "${GUARD_MB:-200}" ]; then
    echo "GUARD: $DRIVE down to ${free} MB, stopping the build" >> "$LOG"
    ./gradlew --stop >/dev/null 2>&1
    break
  fi
  sleep 5
done
wait $pid; code=$?
echo "exit=$code lowest-free-MB=$low" >> "$LOG"
tail -3 "$LOG"
echo "--- errors"
grep -E '^e: |What went wrong' -A3 "$LOG" | head -80
