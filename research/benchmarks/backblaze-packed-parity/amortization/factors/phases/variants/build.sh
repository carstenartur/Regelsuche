#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
cd "$(dirname "$0")"
python3 variants.py "$out"
for variant in old counts scratch cache all; do
  "$J25/bin/javac" --release 25 -proc:none -d "$out/$variant" "$out/$variant/"*.java
done
"$J25/bin/javac" --release 25 -cp "$out/bench:$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$out/grid" Grid.java Fixed.java Changing.java
