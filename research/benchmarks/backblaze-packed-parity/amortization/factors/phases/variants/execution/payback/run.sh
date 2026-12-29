#!/usr/bin/env bash
set -euo pipefail
base=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
raw=$(realpath -m "$4")
mkdir "$raw"
cd "$(dirname "$0")"
sizes=(4 64 1 256 16 1024)
for b in 0 1 2; do
  for i in {0..5}; do
    k=${sizes[$(((i+2*b)%6))]}
    p="$raw/$b-$k"
    echo "$b $k" >&2
    taskset -c "${CPUS:-7,8}" python3 cached.py "$base" "$dir" "$raw/cache-$b" >"$p.build"
    cache=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["folder"])' "$p.build")
    taskset -c "${CPUS:-7,8}" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$raw" -cp "$cache:$dir:$base/classes:$lib/*" org.openjdk.jmh.Main qualification.Life.chunk -foe true -p block="$b" -p kib="$k" -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Xlog:jit+compilation=debug:file=$p.jit" -rf json -rff "$p.json"
  done
done
