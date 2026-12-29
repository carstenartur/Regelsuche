#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"
"$J25/bin/javac" --release 25 -d "$out" -cp "$out" Factors.java Pauses.java
test ! -e "$out/pauses.csv.gz"
gzip -dc "$out/raw.csv.gz" | sed -n 1p > "$out/pauses.csv"
for fork in {0..7}; do
  taskset -c 1,2 "$J25/bin/java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Djava.library.path="$out" -cp "$out" qualification.Pauses "$fork" >> "$out/pauses.csv"
done
gzip -n "$out/pauses.csv"
