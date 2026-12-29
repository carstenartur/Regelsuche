#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
mkdir "$dir/extended"
variants=(VectorShared Packed VectorPlain)
for b in 0 1; do
  for i in 0 1 2; do
    v=${variants[$((b==0?i:2-i))]}
    p="$dir/extended/28-$b-$v"
    echo "$b $v" >&2
    taskset -c "${CPUS:-7,8}" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dir" -cp "$dir:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Measure.encode -foe true -p block="$b" -p variant="$v" -wi 20 -w 1s -i 6 -r 500ms -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation -XX:LogFile=$p.xml" -rf json -rff "$p.json" | tee "$p.log"
  done
done
