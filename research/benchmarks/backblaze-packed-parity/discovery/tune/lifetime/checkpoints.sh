#!/usr/bin/env bash
# Independent first batches with no intermediate timestamps, using the existing Cold benchmark.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
for v in 27 28;do
    dir=life/$v
    cp="lib/*:v78/$v/classes"
    mkdir -p "$dir/check"
    j$v/bin/javac -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$dir/check" "$here/Cold.java"
    for seed in 9301 9302 9303;do
        pair=Packed,CompactPREFERRED
        if [[ $seed == 9302 ]];then pair=CompactPREFERRED,Packed;fi
        j$v/bin/java --add-modules jdk.incubator.vector -cp "$dir/check:$cp" org.openjdk.jmh.Main tuning.Cold \
            -t 1 -f 1 -wi 0 -i 1 -p name=$pair -p calls=12288,16384,20480 -p seed=$seed -foe true \
            -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' \
            -rf json -rff "$dir/check$seed.json" > "$dir/check$seed.log" 2>&1
    done
done
