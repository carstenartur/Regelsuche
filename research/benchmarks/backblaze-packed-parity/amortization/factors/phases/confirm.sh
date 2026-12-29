#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
mkdir "$out/check"
for block in {0..4}; do
  for i in 0 1; do
    n=$((28+4*((block+i)%2)))
    for k in 0 1; do
      arms=(packed default)
      arm=${arms[$(((block+k)%2))]}
      taskset -c 1,2 "$J25/bin/java" -cp "$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Series.series -f 1 -p arm="$arm" -p calls="$n" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$out/check/$block-$n-$arm.json"
    done
  done
done
