#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
cd "$(dirname "$0")"
mkdir "$dir/mixed"
cp="$dir/mixed:$dir:$out/classes:$lib/*"
"$J25/bin/javac" --release 25 --add-modules jdk.incubator.vector -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir/mixed" Interleaved.java
jdks=(25 27 28)
for b in 0 1 2; do
  for i in 0 1 2; do
    ver=${jdks[$(((b+i)%3))]}
    home=J$ver
    p="$dir/mixed/$ver-$b"
    echo "$ver $b" >&2
    taskset -c "${CPUS:-7,8}" "${!home}/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dir" -cp "$cp" org.openjdk.jmh.Main qualification.Interleaved.encode -foe true -p block="$b" -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Xbatch -XX:-TieredCompilation -XX:CompileCommand=option,qualification.*::row*,double,CompileThresholdScaling,0.001 -XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation -XX:LogFile=$p.xml -Dledger=$p.csv" -rf json -rff "$p.json"
  done
done
