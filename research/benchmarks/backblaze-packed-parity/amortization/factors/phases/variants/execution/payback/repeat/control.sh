#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
dest=$(realpath -m "$2")
mkdir "$dest"
cd "$(dirname "$0")"
"$J28/bin/javac" -cp "$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dest" Control.java
taskset -c "${CPUS:-7,8}" "$J28/bin/java" -Djava.io.tmpdir="$dest" -cp "$dest:$lib/*" org.openjdk.jmh.Main 'qualification.Control.*' -foe true -jvmArgs "--add-modules=jdk.incubator.vector -Xms256m -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dest/control.json" >"$dest/control.log"
python3 - "$dest/control.json" "$dest/control.csv" <<'PY'
import csv,json,sys
data=json.load(open(sys.argv[1]))
assert len(data)==2
with open(sys.argv[2],'w',newline='') as f:
    out=csv.writer(f,lineterminator='\n')
    out.writerow(['method','fork','iteration','us'])
    for run in data:
        raw=run['primaryMetric']['rawData']
        assert len(raw)==3 and run['primaryMetric']['scoreUnit']=='us/op'
        for i,x in enumerate(raw):
            assert len(x)==322
            for j,y in enumerate(x):
                out.writerow([run['benchmark'].split('.')[-1],i,j,y])
PY
