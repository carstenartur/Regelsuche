#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
python3 generate.py "$dir"
for v in xor basis direct; do
  "$J25/bin/javac" --release 25 -proc:none -cp "$out/classes" -d "$dir/$v" "$dir/$v/PackedParityPlan.java"
done
"$J25/bin/javac" --release 25 -cp "$out/bench:$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir/harness" TableStudy.java
jdks=(25 27 28)
variants=(xor direct basis default)
for b in {0..6}; do
  for i in {0..3}; do
    v=${variants[$(((b+((b%2==0)?i:4-i))%4))]}
    for j in 0 1 2; do
      ver=${jdks[$(((b+i+j)%3))]}
      home=J$ver
      prefix="$dir/$ver-$b-$v"
      echo "$ver $b $v" >&2
      taskset -c "${CPUS:-7,8}" "${!home}/bin/java" -Djava.io.tmpdir="$dir" -cp "$dir/$v:$dir/harness:$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.TableStudy.operation -f 1 -p block="$b" -p variant="$v" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Dstudy.output=$prefix.csv" -rf json -rff "$prefix.json"
    done
  done
done
