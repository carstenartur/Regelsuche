#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
cd "$(dirname "$0")"
mkdir "$dir/confirm"
"$J25/bin/javac" --release 25 -cp "$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir/confirm" FreshBuild.java
jdks=(25 27 28)
variants=(direct xor basis)
for b in 0 1 2; do
  for i in 0 1 2; do
    v=${variants[$(((b+i)%3))]}
    for j in 0 1 2; do
      ver=${jdks[$(((b+i+j)%3))]}
      home=J$ver
      echo "$ver $b $v" >&2
      taskset -c "${CPUS:-7,8}" "${!home}/bin/java" -Djava.io.tmpdir="$dir" -cp "$dir/$v:$dir/confirm:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.FreshBuild.build -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dir/confirm/$ver-$b-$v.json"
    done
  done
done
