#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
"$J25/bin/javac" --release 25 -cp "$out/bench:$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir/harness" SizeGrid.java
jdks=(25 27 28)
variants=(default old counts scratch cache cold all)
for ver in "${jdks[@]}"; do
  home=J$ver
  "${!home}/bin/java" -version 2>> "$dir/versions.txt"
done
for b in {0..6}; do
  for i in {0..6}; do
    v=${variants[$(((b+((b%2==0)?i:7-i))%7))]}
    classes=$v
    case $v in default) classes=old;; cold) classes=all;; esac
    for j in 0 1 2; do
      ver=${jdks[$(((b+i+j)%3))]}
      home=J$ver
      prefix="$dir/$ver-$b-$v"
      echo "$ver $b $v" >&2
      taskset -c "${CPUS:-7,8}" "${!home}/bin/java" -Djava.io.tmpdir="$dir" -cp "$out/$classes:$dir/harness:$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.SizeGrid.series -f 1 -p block="$b" -p variant="$v" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Dstudy.output=$prefix.csv" -rf json -rff "$prefix.json"
    done
  done
done
