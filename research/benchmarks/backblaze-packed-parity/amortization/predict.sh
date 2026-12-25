#!/usr/bin/env bash
set -euo pipefail
bb=$(realpath "$1")
out=$(realpath -m "$2")
test "$(git -C "$bb" rev-parse HEAD)" = d3c481dc69471e0c47ff6f67f33d53bde941675e
test -z "$(git -C "$bb" status --porcelain)"
cd "$(dirname "$0")"
root=$(realpath ../../../..)
mkdir "$out"
mkdir "$out/classes"
"$J25/bin/javac" --release 25 -d "$out/classes" -sourcepath "$root/regelsuche-core/src/main/java:$root/regelsuche-math-algorithms/src/main/java:$root/regelsuche-optimization-sdk/src/main/java:$bb/src/main/java" ../PackedCodingLoop.java Prediction.java
git rev-parse HEAD > "$out/host.txt"
echo "seed=${3:-93177}" >> "$out/host.txt"
grep -m1 'model name' /proc/cpuinfo >> "$out/host.txt"
echo jdk,fork,size,phase,trial,n,arm,position,ns,cpu,gc > "$out/raw.csv"
jdks=("$J25" "$J27" "$J28")
for fork in 0 1 2 3 4 5; do
  for i in 0 1 2; do
    java=${jdks[$(((fork+i)%3))]}/bin/java
    "$java" -version 2>> "$out/host.txt"
    "$java" -Dstudy.seed="${3:-93177}" -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -cp "$out/classes" qualification.Prediction "$fork" >> "$out/raw.csv"
  done
done
