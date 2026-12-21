#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
sha=$(realpath ../jars.sha256)
(cd "$lib" && sha256sum -c "$sha")
cpus=${CPUS:-7,8}
[[ $cpus =~ ^([0-9]+),([0-9]+)$ ]] || { echo "Choose two CPUs such as 7,8" >&2; exit 2; }
pattern="^cpu(${BASH_REMATCH[1]}|${BASH_REMATCH[2]}) "
lengths=(28 32 48 64)
arms=(default packed)
if [[ ${4:-primary} == midpoint ]]; then lengths=(40); fi
for block in {0..9}; do
  for i in "${!lengths[@]}"; do
    n=${lengths[$(((block+i)%${#lengths[@]}))]}
    for k in 0 1; do
      arm=${arms[$(((block+k)%2))]}
      echo "$block $n $arm" >&2
      grep -E "$pattern"  /proc/stat >> "$dir/stat.txt"
      taskset -c "$cpus" "$J25/bin/java" -Djava.io.tmpdir="$dir" -cp "$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Series.series -f 1 -wi 5 -i 6 -w 500ms -r 500ms -p arm="$arm" -p calls="$n" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dir/$block-$n-$arm.json"
    done
  done
done
grep -E "$pattern"  /proc/stat >> "$dir/stat.txt"
