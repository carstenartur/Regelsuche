#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
"$J25/bin/javac" --release 25 -cp "$out/classes" -d "$dir" Discover.java
"$J25/bin/java" -cp "$dir:$out/classes" de.regelsuche.math.algorithms.iteration.Discover > "$dir/circuit.txt"
python3 emit.py "$dir"
"$J25/bin/javac" --release 25 --add-modules jdk.incubator.vector -cp "$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir" "$dir/"*.java Kernel.java Measure.java
