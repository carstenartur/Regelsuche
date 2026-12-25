#!/usr/bin/env bash
set -euo pipefail
bb=$(realpath "$1")
out=$(realpath -m "$2")
test "$(git -C "$bb" rev-parse HEAD)" = d3c481dc69471e0c47ff6f67f33d53bde941675e
test -z "$(git -C "$bb" status --porcelain)"
cd "$(dirname "$0")"
root=$(realpath ../../../../..)
mkdir "$out"
sed -e 's/qualification_Locality/qualification_Factors/' -e 's/qualification_Payback/qualification_Factors/' ../economics/{chain,evict}.c > "$out/helpers.c"
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" "$out/helpers.c" -o "$out/libfactors.so"
gcc -O2 -pthread load.c -o "$out/load"
gcc ../economics/probe.c -o "$out/probe"
{ "$out/probe"; "$J25/bin/java" -version; uname -smr; grep -m1 'model name' /proc/cpuinfo; } > "$out/host.txt" 2>&1
"$J25/bin/javac" --release 25 -d "$out" -sourcepath "$root/regelsuche-core/src/main/java:$root/regelsuche-math-algorithms/src/main/java:$root/regelsuche-optimization-sdk/src/main/java:$bb/src/main/java" ../../PackedCodingLoop.java Factors.java
echo fork,mode,condition,trial,n,pos,arm,ns,cpu,jit_ms,pre,post > "$out/raw.csv"
modes=(tiered batch c1)
for fork in {0..7}; do
  for i in 0 1 2; do
    mode=${modes[$(((fork+i)%3))]}
    flags=()
    case $mode in
      c1) flags+=(-XX:TieredStopAtLevel=1);;
      batch) flags+=(-Xbatch);;
    esac
    echo "$fork $mode" >&2
    taskset -c 1,2 "$J25/bin/java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC "${flags[@]}" -Djava.library.path="$out" -cp "$out" qualification.Factors "$fork" "$mode" "$out/load" ${3:+"$3"} >> "$out/raw.csv"
  done
done
gzip -n "$out/raw.csv"
