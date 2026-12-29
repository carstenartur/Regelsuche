#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"
"$J25/bin/javac" --release 25 -cp "$out" -d "$out" Parallel.java
echo jdk,fork,workers,wall,process,negative,zero,cpu,user > "$out/parallel.csv"
jdks=("$J25" "$J27" "$J28")
for fork in 0 1 2; do
  for i in 0 1 2; do
    java=${jdks[$(((fork+i)%3))]}/bin/java
    for j in 0 1; do
      "$java" -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -cp "$out" qualification.Parallel "$((1+(fork+i+j)%2))" "$fork" >> "$out/parallel.csv"
    done
  done
done
