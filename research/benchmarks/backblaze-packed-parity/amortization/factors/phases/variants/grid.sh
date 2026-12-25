#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
mkdir "$out/results"
variants=(default old counts scratch cache all cold)
for b in {0..9}; do
  for i in {0..6}; do
    v=${variants[$(((b+((b%2==0)?i:7-i))%7))]}
    classes=$v
    case $v in default) classes=old;; cold) classes=all;; esac
    echo "$b $v" >&2
    taskset -c "${CPUS:-7,8}" "$J25/bin/java" -Djava.io.tmpdir="$out/results" -cp "$out/$classes:$out/grid:$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Grid.series -f 1 -p block="$b" -p variant="$v" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$out/results/$b-$v.json"
  done
done
