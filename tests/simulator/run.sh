#!/usr/bin/env bash
# Compile the production USB worker/controller against minimal test doubles.
# They live only in a temporary directory, never in the app source set.
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 tests/simulator/fixtures.py "$work/mock"
if command -v javac >/dev/null; then
    compiler=(javac)
else
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
src=app/src/main/java/com/bosdrive/gt
mapfile -t mock < <(find "$work/mock" -name '*.java')
"${compiler[@]}" -source 17 -target 17 -Xlint:-options -encoding UTF-8 -d "$work/bin" \
    "${mock[@]}" tests/simulator/UsbLifecycle.java \
    "$src"/{UsbChoice,UsbObd,UsbElmWorker,Elm327,Pids}.java
java -cp "$work/bin" com.bosdrive.gt.UsbLifecycle
