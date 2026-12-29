#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
here=$(cd "$(dirname "$0")" && pwd)
out=$(realpath -m "$2")
mkdir "$out"
lib="$out/lib"
mkdir "$lib"
for item in org/openjdk/jmh/jmh-core/1.37/jmh-core-1.37 org/openjdk/jmh/jmh-generator-annprocess/1.37/jmh-generator-annprocess-1.37 org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1 net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4; do
  dest="$lib/${item##*/}.jar"
  curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/$item.jar" -o "$dest" ||
    curl -fsSL --retry 4 "https://maven-central.storage-download.googleapis.com/maven2/$item.jar" -o "$dest"
done
java -version
grep -m1 'model name' /proc/cpuinfo || uname -m
bash "$here/build.sh" "$1" "$lib" "$out"
python3 "$here/search.py" "$lib" "$out"
echo BEGIN_TUNING_CSV
cat "$out/raw.csv"
echo END_TUNING_CSV
cat "$out/selection.csv"
