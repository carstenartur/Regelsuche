#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
mode=${3:-fixed}
options=()
case $mode in
  fixed) blocks=10;;
  gc) blocks=3; options=(-prof gc -w 300ms -r 300ms);;
  *) exit 2;;
esac
mkdir "$out/$mode"
variants=(default old counts scratch cache all cold)
for ((b=0;b<blocks;b++)); do
  for i in {0..6}; do
    v=${variants[$(((b+((b%2==0)?i:7-i))%7))]}
    classes=$v
    case $v in default) classes=old;; cold) classes=all;; esac
    echo "$b $v" >&2
    taskset -c "${CPUS:-7,8}" "$J25/bin/java" -Djava.io.tmpdir="$out/$mode" -cp "$out/$classes:$out/grid:$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Fixed.series -f 1 -p variant="$v" -foe true "${options[@]}" -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$out/$mode/$b-$v.json"
  done
done
