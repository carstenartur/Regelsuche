#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
for v in 27 28; do
    d=construct/$v
    mkdir -p "$d"
    cp="lib/*:v78/$v/classes"
    j$v/bin/javac -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d "$d" "$here/Construct.java"
    for s in 9501 9502 9503;do
        names=Original,Packed,CompactPREFERRED
        if [[ $s == 9502 ]];then names=Packed,CompactPREFERRED,Original;fi
        if [[ $s == 9503 ]];then names=CompactPREFERRED,Original,Packed;fi
        echo "$v $s"
        j$v/bin/java --add-modules jdk.incubator.vector -cp "$d:$cp" org.openjdk.jmh.Main tuning.Construct \
            -t 1 -f 1 -foe true -p seed=$s -p name=$names -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' \
            -rf json -rff "$d/$s.json" >"$d/$s.log" 2>&1
    done
done
