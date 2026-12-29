#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
mkdir "$out/changing"
variants=(default old all)
for b in {0..9}; do
  for i in {0..2}; do
    v=${variants[$(((b+((b%2==0)?i:3-i))%3))]}
    classes=$v
    if [[ $v == default ]]; then classes=old; fi
    echo "$b $v" >&2
    taskset -c "${CPUS:-7,8}" "$J25/bin/java" -Djava.io.tmpdir="$out/changing" -cp "$out/$classes:$out/grid:$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Changing.series -f 1 -p block="$b" -p variant="$v" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$out/changing/$b-$v.json"
  done
done
