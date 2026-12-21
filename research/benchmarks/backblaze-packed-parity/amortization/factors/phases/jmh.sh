#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
cd "$(dirname "$0")"
sha=$(realpath jars.sha256)
(cd "$lib" && sha256sum -c "$sha")
cp="$out/classes:$lib/*"
mkdir "$out/bench"
"$J25/bin/javac" --release 25 -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$out/bench" Series.java
taskset -c 1,2 "$J25/bin/java" -cp "$out/bench:$cp" org.openjdk.jmh.Main qualification.Series.series -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$out/jmh.json"
