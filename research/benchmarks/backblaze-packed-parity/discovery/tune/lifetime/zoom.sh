#!/bin/bash
set -euo pipefail
for v in 27 28;do
    cp="life/$v/classes:lib/*:v78/$v/classes"
    mkdir -p life/$v/zoom
    j$v/bin/javac --add-modules jdk.incubator.vector -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -d life/$v/zoom life/Zoom.java life/Events.java
    for seed in 9201 9202 9203;do
        out=life/$v/zoom$seed
        j$v/bin/java --add-modules jdk.incubator.vector -cp "life/$v/zoom:$cp" org.openjdk.jmh.Main tuning.Zoom -t 1 -foe true -p seed=$seed \
            -jvmArgsAppend "-Xms384m -Xmx384m -XX:ActiveProcessorCount=2 -XX:StartFlightRecording=filename=$out.jfr,settings=profile,jdk.Compilation#threshold=0ms,jdk.Deoptimization#enabled=true -XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation -XX:LogFile=$out.xml" \
            -rf json -rff "$out.json" > "$out.log" 2>&1
        j$v/bin/java -cp life/$v/zoom tuning.Events "$out.jfr" 512 > "$out.csv"
    done
done
