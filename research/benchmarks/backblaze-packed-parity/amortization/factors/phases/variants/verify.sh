#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"
"$J25/bin/javac" --release 25 -d "$out/check" -cp "$out/classes" ../../../../AdapterChecks.java
for v in old counts scratch cache all; do
    "$J25/bin/java" -cp "$out/$v:$out/classes:$out/check" qualification.AdapterChecks
    echo "$v passed"
done
