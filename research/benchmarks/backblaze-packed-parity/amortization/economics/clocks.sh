#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"

gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" clocks.c -o "$out/libclocks.so"
"$J25/bin/javac" --release 25 -cp "$out" -d "$out" Clocks.java
echo jdk,fork,trial,arm,nano,lower,upper > "$out/windows.csv"
echo jdk,fork,clock,same,back,longest_ns,median,p99,max > "$out/clocks.csv"
jdks=("$J25" "$J27" "$J28")
for fork in 0 1 2; do
  for i in 0 1 2; do
    java=${jdks[$(((fork+i)%3))]}/bin/java
    "$java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Djava.library.path="$out" -cp "$out" qualification.Clocks "$fork" >> "$out/windows.csv" 2>> "$out/clocks.csv"
  done
done
