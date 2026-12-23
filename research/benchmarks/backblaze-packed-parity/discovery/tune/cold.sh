#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
out=$(realpath "$2")
here=$(cd "$(dirname "$0")" && pwd)
# Optional second grid to narrow the observed transition.
grid=1,256,4096,32768
prefix=cold
if [[ ${3:-} == refine ]]; then
    grid=8192,16384,24576,65536
    prefix=refine
fi
name=$(cat "$out/winner")
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
cp="$out/classes"
for jar in "$lib"/*.jar; do cp="$cp:$jar"; done
java --add-modules jdk.unsupported,java.management -m jdk.compiler/com.sun.tools.javac.Main \
    -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$classes" "$here/Cold.java"
for seed in 6801 6802 6803; do
    pair="Packed,$name"
    if ((seed % 2 == 0)); then pair="$name,Packed"; fi
    java --add-modules jdk.incubator.vector -cp "$classes:$cp" org.openjdk.jmh.Main tuning.Cold \
      -t 1 -f 1 -wi 0 -i 1 -p name="$pair" -p calls="$grid" -p seed="$seed" -foe true \
      -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' \
      -rf json -rff "$out/${prefix}$seed.json" >"$out/${prefix}$seed.log" 2>&1
done
python3 - "$out" "$prefix" "$grid" <<'PY'
import json,csv,statistics,sys
from pathlib import Path
out=Path(sys.argv[1])
winner=(out/'winner').read_text().strip()
scores={}
prefix=sys.argv[2]
with (out/f'{prefix}.csv').open('w',newline='') as f:
    writer=csv.writer(f,lineterminator='\n')
    writer.writerow(['seed','name','calls','microseconds'])
    for seed in range(6801,6804):
        for r in json.loads((out/f'{prefix}{seed}.json').read_text()):
            p=r['params']
            assert r['mode']=='ss' and r['warmupIterations']==0 and r['measurementIterations']==1
            assert int(p['seed']) == seed and r['primaryMetric']['scoreUnit']=='us/op'
            value=r['primaryMetric']['score']
            scores[seed,p['name'],int(p['calls'])]=value
            writer.writerow([seed,p['name'],p['calls'],value])
for n in map(int,sys.argv[3].split(',')):
    a,b=[[scores[s,k,n] for s in range(6801,6804)] for k in ('Packed',winner)]
    print(n,statistics.median(a),statistics.median(b),sum(y<x for x,y in zip(a,b)))
PY
