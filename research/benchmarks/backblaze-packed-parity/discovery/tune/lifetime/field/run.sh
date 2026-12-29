#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
for v in 27 28; do
    d=field/$v
    mkdir -p "$d"
    cp="lib/*:v78/$v/classes"
    j$v/bin/javac -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$d" "$here/Field.java"
    for s in 9401 9402 9403 9404 9405; do
        names=Original,Packed,CompactPREFERRED
        if ((s%2==0)); then names=CompactPREFERRED,Packed,Original; fi
        run() {
            j$v/bin/java --add-modules jdk.incubator.vector -cp "$d:$cp" org.openjdk.jmh.Main "tuning.Field.$1" \
              -t 1 -f 1 -foe true -p seed=$s -p name=$names -jvmArgsAppend "-Xms384m -Xmx384m -XX:ActiveProcessorCount=2 -Dseries=$d" \
              -rf json -rff "$d/$2$s.json" "${@:3}" >"$d/$2$s.log" 2>&1
        }
        echo "$v $s fresh"
        run fresh cold
        if ((s<=9403)); then
            echo "$v $s warm"
            run warm ring -p batch=0 -p slots=1,64,1024
            names=Packed,CompactPREFERRED
            if ((s%2==0)); then names=CompactPREFERRED,Packed; fi
            run warm new -p batch=1,16
        fi
    done
done
