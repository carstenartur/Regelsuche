#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
out=$(realpath -m "$1")
mkdir -p "$out"
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
lib=$work/lib
mkdir "$lib" "$work/classes"
for item in org/openjdk/jmh/jmh-core/1.37/jmh-core-1.37 org/openjdk/jmh/jmh-generator-annprocess/1.37/jmh-generator-annprocess-1.37 org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1 net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4; do
  dest="$lib/${item##*/}.jar"
  curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/$item.jar" -o "$dest" ||
    curl -fsSL --retry 4 "https://maven-central.storage-download.googleapis.com/maven2/$item.jar" -o "$dest"
done
digest=$(realpath ../backblaze-packed-parity/amortization/factors/phases/jars.sha256)
(cd "$lib" && sha256sum -c "$digest")
javac -cp "$lib/*" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$work/classes" PatternCost.java Check.java
cp="$lib/*:$work/classes"
java -cp "$cp" benchmark.Check
lscpu | grep 'Model name'
java -cp "$cp" org.openjdk.jmh.Main 'benchmark.PatternCost.*' -bm avgt -tu ns -f 3 -t 1 -wi 4 -w 1s -i 6 -r 1s -foe true -jvmArgs '-Xms512m -Xmx512m -XX:+UseG1GC' -rf json -rff "$out/result.json"
python3 - "$out/result.json" <<'PY'
import json,sys,math
data=json.load(open(sys.argv[1]))
assert len(data)==6
for r in data:
    m=r['primaryMetric']
    assert m['scoreUnit']=='ns/op' and len(m['rawData'])==3
    assert all(len(f)==6 and all(math.isfinite(x) and x>0 for x in f) for f in m['rawData'])
    print("REGEX_DATA",r['benchmark'].split('.')[-1],r['params']['calls'],m['score'],m['scoreError'],json.dumps(m['rawData'],separators=(',',':')))
PY
