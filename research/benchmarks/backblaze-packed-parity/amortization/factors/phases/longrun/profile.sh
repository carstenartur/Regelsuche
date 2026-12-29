#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
cp="$out/bench:$out/classes:$lib/*"
flags="-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC"
"$J25/bin/javac" --release 25 -proc:none -cp "$cp" -d "$dir" Allocations.java
echo block,arm,n,trial,bytes > "$dir/thread.csv"
echo block,weight,type,stack > "$dir/samples.csv"
for block in 0 1 2; do
  for n in 28 64; do
    for arm in default packed; do
      taskset -c "${CPUS:-7,8}" "$J25/bin/java" -Djava.io.tmpdir="$dir" -cp "$cp" org.openjdk.jmh.Main qualification.Series.series -f 1 -prof gc -p arm="$arm" -p calls="$n" -foe true -jvmArgs "$flags" -rf json -rff "$dir/$block-$n-$arm.json"
    done
  done
  taskset -c "${CPUS:-7,8}" "$J25/bin/java" $flags -cp "$dir:$cp" qualification.Allocations "$block" "$dir/$block.jfr" >> "$dir/thread.csv" 2> "$dir/$block.err" || { cat "$dir/$block.err" >&2; exit 1; }
  grep -E '^[0-9]+,[0-9]+,' "$dir/$block.err" >> "$dir/samples.csv"
done
