#!/usr/bin/env bash
set -euo pipefail
bb=$(realpath "$1")
out=$(realpath -m "$2")
test "$(git -C "$bb" rev-parse HEAD)" = d3c481dc69471e0c47ff6f67f33d53bde941675e
test -z "$(git -C "$bb" status --porcelain)"
cd "$(dirname "$0")"
root=$(realpath ../../../../..)
mkdir "$out"
gcc -shared -fPIC -O2 -I"$J25/include" -I"$J25/include/linux" window.c -o "$out/libwindow.so"
src="$root/regelsuche-core/src/main/java:$root/regelsuche-math-algorithms/src/main/java"
src="$src:$root/regelsuche-optimization-sdk/src/main/java:$root/regelsuche-benchmarks/src/main/java"
"$J25/bin/javac" --release 25 -d "$out" -sourcepath "$src:$bb/src/main/java" ../../PackedCodingLoop.java Windows.java
for j in "$J25" "$J27" "$J28"; do
    tag=$("$j/bin/java" -version 2>&1 | head -1 | cut -d'"' -f2)
    "$j/bin/java" --enable-native-access=ALL-UNNAMED -Djava.library.path="$out" -cp "$out" \
      "-XX:StartFlightRecording=filename=$out/$tag.jfr,settings=profile" qualification.Windows > "$out/$tag.txt"
    "$j/bin/jfr" print --events de.regelsuche.BenchmarkWindow "$out/$tag.jfr" > "$out/$tag.events"
    test "$(grep -c '^de.regelsuche.BenchmarkWindow {' "$out/$tag.events")" = 2
done
