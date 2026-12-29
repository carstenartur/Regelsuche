#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
"$J28/bin/javac" --add-modules jdk.incubator.vector -cp "$out/classes:$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir" ../Discover.java HotKernel.java Life.java
