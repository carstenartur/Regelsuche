#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
cp="$dir:$out/classes:$lib/*"
mkdir "$dir/raw"
jdks=(25 27 28)
variants=(Backblaze Packed ScalarPlain ScalarShared SlicePlain SliceShared VectorPlain VectorShared)
for ver in "${jdks[@]}"; do
  home=J$ver
  "${!home}/bin/java" --add-modules jdk.incubator.vector -Xmx768m -cp "$cp" qualification.Measure >"$dir/raw/check-$ver.txt"
done
for b in 0 1 2; do
  for i in {0..7}; do
    v=${variants[$(((6+3*b+(b==1?7-i:i))%8))]}
    for j in 0 1 2; do
      ver=${jdks[$(((b+i+j)%3))]}
      home=J$ver
      echo "$ver $b $v" >&2
      taskset -c "${CPUS:-7,8}" "${!home}/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dir" -cp "$cp" org.openjdk.jmh.Main qualification.Measure.encode -foe true -p block="$b" -p variant="$v" -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dir/raw/$ver-$b-$v.json"
    done
  done
done
