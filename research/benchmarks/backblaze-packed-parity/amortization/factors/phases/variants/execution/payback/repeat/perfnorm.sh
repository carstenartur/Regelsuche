#!/usr/bin/env bash
# Use fixed work per operation. Do not divide Life.chunk by its variable batch count.
set -euo pipefail
base=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
dest=$(realpath -m "$4")
command -v perf >/dev/null || { echo "Linux perf executable unavailable" >&2; exit 1; }
export LC_ALL=C
mkdir "$dest"
events=${EVENTS:-cycles,instructions,cache-misses}
perf stat -e "$events" -- true 2>"$dest/preflight.txt"
if grep -Eiq 'not counted|not supported' "$dest/preflight.txt"; then
  cat "$dest/preflight.txt" >&2
  exit 1
fi
taskset -c "${CPUS:-7,8}" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dest" -cp "$dir:$base/classes:$lib/*" org.openjdk.jmh.Main qualification.Measure.encode -foe true -p variant=Packed,VectorShared -p size="${BYTES:-4096}" -f 3 -wi 20 -w 1s -i 6 -r 1s -prof "perfnorm:events=$events" -jvmArgs "--add-modules=jdk.incubator.vector -Xms256m -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dest/perfnorm.json" | tee "$dest/perfnorm.log"
python3 - "$dest/perfnorm.json" "$events" <<'PY'
import json,math,sys
data=json.load(open(sys.argv[1]))
if {r['params']['variant'] for r in data}!={'Packed','VectorShared'}:
    raise ValueError('incomplete JMH results')
for run in data:
    for event in sys.argv[2].split(','):
        score=run['secondaryMetrics'][event]
        if not math.isfinite(score['score']) or score['score']<0:
            raise ValueError(event)
        print(run['params'],event,score['score'],score['scoreUnit'])
PY
