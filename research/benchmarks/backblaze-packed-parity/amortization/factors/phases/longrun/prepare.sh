#!/usr/bin/env bash
set -euo pipefail
bb=$(realpath "$1")
lib=$(realpath "$2")
out=$(realpath -m "$3")
cd "$(dirname "$0")"
sha=$(realpath ../jars.sha256)
(cd "$lib" && sha256sum -c "$sha")
test "$(git -C "$bb" rev-parse HEAD)" = d3c481dc69471e0c47ff6f67f33d53bde941675e
test -z "$(git -C "$bb" status --porcelain)"
mkdir "$out"
mkdir "$out/classes" "$out/bench"
root=$(realpath ../../../../../../..)
src="$root/regelsuche-core/src/main/java:$root/regelsuche-math-algorithms/src/main/java:$root/regelsuche-optimization-sdk/src/main/java:$bb/src/main/java"
"$J25/bin/javac" --release 25 -d "$out/classes" -sourcepath "$src" ../../../../PackedCodingLoop.java "$bb/src/main/java/com/backblaze/erasure/ReedSolomon.java"
"$J25/bin/javac" --release 25 -cp "$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$out/bench" ../Series.java
