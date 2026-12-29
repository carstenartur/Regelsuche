#!/usr/bin/env bash
# Run only after search.py. Keep selection fixed even if the rankings change.
set -euo pipefail
lib=$(realpath "$1")
out=$(realpath "$2")
here=$(cd "$(dirname "$0")" && pwd)
name=$(cat "$out/winner")
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -cp "$out/classes" -d "$out/classes" "$here/Audit.java"
java --add-modules jdk.incubator.vector -cp "$out/classes" tuning.Audit "$name"
for seed in 5801 5802 5803 5804 5805; do
    pair="Packed,$name"
    if ((seed % 2 == 0)); then pair="$name,Packed"; fi
    java --add-modules jdk.incubator.vector -cp "$lib/*:$out/classes" org.openjdk.jmh.Main tuning.Study \
      -t 1 -f 1 -wi 5 -w 500ms -i 6 -r 500ms -p name="$pair" -p seed="$seed" -foe true \
      -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' \
      -rf json -rff "$out/confirm$seed.json" >"$out/confirm$seed.log" 2>&1
done
python3 - "$out" <<'PY'
from pathlib import Path
import csv, json, statistics, sys
out = Path(sys.argv[1])
winner = (out/'winner').read_text().strip()
ratios = []
with (out/'confirm.csv').open('w',newline='') as f:
    writer=csv.writer(f,lineterminator='\n')
    writer.writerow(['seed','name','iteration','microseconds'])
    for seed in range(5801,5806):
        scores={}
        for result in json.loads((out/f'confirm{seed}.json').read_text()):
            p=result['params']
            assert int(p['seed']) == seed and p['calls']=='0' and p['size']=='4096'
            raw=result['primaryMetric']['rawData'][0]
            assert len(raw)==6 and result['primaryMetric']['scoreUnit']=='us/op'
            scores[p['name']]=statistics.mean(raw)
            for i,v in enumerate(raw): writer.writerow([seed,p['name'],i+1,v])
        ratios.append(scores['Packed']/scores[winner])
        print(seed,scores,ratios[-1])
print('Median paired speedup',statistics.median(ratios))
PY
