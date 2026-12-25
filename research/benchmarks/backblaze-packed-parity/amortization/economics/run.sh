#!/usr/bin/env bash
set -euo pipefail
bb=$(realpath "$1")
out=$(realpath -m "$2")
test "$(git -C "$bb" rev-parse HEAD)" = d3c481dc69471e0c47ff6f67f33d53bde941675e
test -z "$(git -C "$bb" status --porcelain)"
cd "$(dirname "$0")"
root=$(realpath ../../../../..)
mkdir "$out"
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" chain.c -o "$out/libchain.so"
gcc probe.c -o "$out/probe"
"$out/probe" > "$out/events.txt" 2>&1
"$J25/bin/javac" --release 25 -d "$out" -sourcepath "$root/regelsuche-core/src/main/java:$root/regelsuche-math-algorithms/src/main/java:$root/regelsuche-optimization-sdk/src/main/java:$bb/src/main/java" ../../PackedCodingLoop.java Payback.java
grep -m1 'model name' /proc/cpuinfo > "$out/host.txt"
echo jdk,fork,mode,size,phase,trial,n,pool,arm,pos,ns,cpu,jit_ms,before_ns,after_ns > "$out/raw.csv"
echo jdk,fork,mode,size,wall_ns,cutoff,cost,rate > "$out/fit.csv"
jobs=(25-normal 27-normal 28-normal 25-batch 25-c1)
for fork in 0 1 2 3 4; do
  for i in 0 1 2 3 4; do
    job=${jobs[$(((fork+i)%5))]}
    mode=${job#*-}
    home=J${job%-*}
    java=${!home}/bin/java
    flags=()
    case $mode in
      c1) flags+=(-XX:TieredStopAtLevel=1);;
      batch) flags+=(-Xbatch);;
    esac
    "$java" -version 2>> "$out/host.txt"
    "$java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC "${flags[@]}" -Djava.library.path="$out" -cp "$out" qualification.Payback "$fork" "$mode" full >> "$out/raw.csv" 2>> "$out/fit.csv"
  done
done
