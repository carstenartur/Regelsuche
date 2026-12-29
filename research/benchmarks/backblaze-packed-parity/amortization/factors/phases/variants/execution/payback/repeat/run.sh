#!/usr/bin/env bash
# Each shard size appears once per round, three times in each starting order.
set -euo pipefail
base=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
raw=$(realpath -m "$4")
mkdir "$raw"
cd "$(dirname "$0")/.."
lanes=("${LANE0:-1,2}" "${LANE1:-3,4}" "${LANE2:-5,6}" "${LANE3:-7,8}")
sizes=(4 64 1 256 16 1024)
limits=(5 8 4 8 7 7)
lane() {
  local l=$1 cpus=${lanes[$1]} i r j k p cache
  for ((i=l;i<36;i+=4)); do
    r=$((i/6))
    j=$(((i+3*r)%6))
    k=${sizes[j]}
    p=$raw/$((10+r))-$k
    echo "$cpus $p" >&2
    mkdir "$p.tmp"
    for state in build hit; do
      taskset -c "$cpus" python3 cached.py "$base" "$dir" "$p.cache" > "$p.$state"
    done
    cache=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["folder"])' "$p.hit")
    taskset -c "$cpus" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$p.tmp" -cp "$cache:$dir:$base/classes:$lib/*" org.openjdk.jmh.Main qualification.Life.chunk -foe true -i "$((64*limits[j]+2))" -p block="$((10+r))" -p kib="$k" -jvmArgs "--add-modules=jdk.incubator.vector -Xms256m -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Xlog:jit+compilation=debug:file=$p.jit" -rf json -rff "$p.json" >"$p.log"
  done
}
pids=()
for l in 0 1 2 3; do lane "$l" & pids+=("$!"); done
status=0
for pid in "${pids[@]}"; do wait "$pid" || status=1; done
exit "$status"
