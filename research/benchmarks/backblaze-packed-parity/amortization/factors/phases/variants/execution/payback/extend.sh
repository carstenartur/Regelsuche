#!/usr/bin/env bash
# Separate validation campaign on three disjoint CPU pairs, one JMH worker per pair.
set -euo pipefail
base=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
raw=$(realpath "$4")
cd "$(dirname "$0")"
lanes=("${LANE0:-1,2}" "${LANE1:-3,4}" "${LANE2:-7,8}")
run_pair() {
  local cpus=$1 b=$2 k=$3 gib=$4 p cache
  p="$raw/$b-$k"
  echo "$cpus $b $k $gib" >&2
  taskset -c "$cpus" python3 cached.py "$base" "$dir" "$raw/confirm-$k" >"$p.build"
  cache=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["folder"])' "$p.build")
  # Each process has its own JMH lock directory.
  mkdir "$p.tmp"
  taskset -c "$cpus" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$p.tmp" -cp "$cache:$dir:$base/classes:$lib/*" org.openjdk.jmh.Main qualification.Life.chunk -foe true -i "$((64*gib+2))" -p block="$b" -p kib="$k" -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Xlog:jit+compilation=debug:file=$p.jit" -rf json -rff "$p.json" >"$p.log"
}
lane() {
  local cpus=$1
  shift
  while (( $# )); do
    run_pair "$cpus" "$1" "$2" "$3"
    shift 3
  done
}
# New class on the first pass. Synchronize before rotating sizes for cache hits.
for b in 3 4; do
  lane "${lanes[$(((b-3)%3))]}" "$b" 4 5 "$b" 64 8 &
  a=$!
  lane "${lanes[$(((b-2)%3))]}" "$b" 1 4 "$b" 256 8 &
  c=$!
  lane "${lanes[$(((b-1)%3))]}" "$b" 16 7 "$b" 1024 7 &
  d=$!
  wait "$a"
  wait "$c"
  wait "$d"
done
