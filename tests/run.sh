#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/com/bosdrive/gt
if command -v javac >/dev/null; then
    compiler=(javac)
else
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
"${compiler[@]}" -source 17 -target 17 -Xlint:-options -encoding UTF-8 -d "$out" \
    "$src"/{Pids,Trip,NavParser,ThermalAlert,Elm327,UsbChoice}.java tests/*.java
for suite in PidTest LogicTest ThermalTest UsbTest; do
    java -cp "$out" com.bosdrive.gt."$suite"
done
