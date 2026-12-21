#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"
grep -qw clflush /proc/cpuinfo
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" evict.c -o "$out/libevict.so"
"$J25/bin/javac" --release 25 -cp "$out" -d "$out" Locality.java
echo jdk,fork,pair,pos,cold,ns > "$out/tables.csv"
jdks=("$J25" "$J27" "$J28")
for fork in 0 1 2 3 4; do
  for i in 0 1 2; do
    java=${jdks[$(((fork+i)%3))]}/bin/java
    "$java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Djava.library.path="$out" -cp "$out" qualification.Locality "$fork" >> "$out/tables.csv"
  done
done
