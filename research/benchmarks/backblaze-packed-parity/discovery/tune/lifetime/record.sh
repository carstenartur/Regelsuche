#!/bin/bash
set -euo pipefail
flags='-Xms384m -Xmx384m -XX:ActiveProcessorCount=2'
for v in 27 28; do
    mkdir -p life/$v/classes
    cp="lib/*:v78/$v/classes"
    j$v/bin/javac --add-modules jdk.incubator.vector -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d life/$v/classes life/*.java
done
run() {
    j$v/bin/java --add-modules jdk.incubator.vector -cp "life/$v/classes:lib/*:v78/$v/classes" org.openjdk.jmh.Main "$@" -t 1 -foe true -rf json -rff "$out.json" > "$out.log" 2>&1
}
for seed in 9001 9002 9003 9004 9005;do
    pair=Packed,CompactPREFERRED
    order='27 28'
    if ((seed%2==0));then pair=CompactPREFERRED,Packed; order='28 27';fi
    for v in $order;do
        echo "trajectory $v $seed"
        out=life/$v/t$seed
        run tuning.Lifetime -p seed=$seed -p name=$pair -jvmArgsAppend "$flags -Dtrace.dir=life/$v"
    done
done
for v in 27 28;do
    out=life/$v/setup
    run tuning.SetupCost -prof gc -f 3 -wi 5 -i 6 -r 400ms -w 400ms -jvmArgsAppend "$flags"
    for seed in 9101 9102 9103;do
        out=life/$v/jfr$seed
        echo "JFR $v $seed"
        run tuning.Lifetime -p seed=$seed -p name=CompactPREFERRED -p size=4096 -jvmArgsAppend "$flags -Dtrace.dir=life/$v -Dtrace.events=true -XX:StartFlightRecording=filename=$out.jfr,settings=profile,jdk.Compilation#threshold=0ms,jdk.Deoptimization#enabled=true -XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation -XX:LogFile=$out.xml"
    done
done
for v in 27 28;do
    echo name,first_bytes,warm_8192_bytes > life/$v/alloc.csv
    for seed in 9101 9102 9103;do
        out=life/$v/jfr$seed
        j$v/bin/java -cp life/$v/classes tuning.Events "$out.jfr" > "$out.csv"
        for name in Packed CompactPREFERRED;do
            j$v/bin/java --add-modules jdk.incubator.vector $flags -cp "life/$v/classes:v78/$v/classes:lib/*" tuning.Allocations "$name" >> life/$v/alloc.csv
        done
    done
done
