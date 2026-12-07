#!/usr/bin/env bash
set -eu -o pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../../../.." && pwd)
out=$(realpath -m "${1:?supply an output directory}")
mkdir -p "$out"
cache=${MAVEN_REPO_LOCAL:-"$HOME/.m2/repository"}
bc="$cache/org/bouncycastle/bcprov-jdk18on/1.85.2/bcprov-jdk18on-1.85.2"
classes="$repo/regelsuche-optimization-sdk/target/classes:$repo/regelsuche-math-algorithms/target/classes"
python3 "$here/prepare.py" "$bc-sources.jar" "$out/PowerField.java"
javac -J-Xmx80m -Xlint:all -Werror -cp "$classes:$bc.jar" -d "$out" "$out/PowerField.java" "$here/PowerTrial.java"
cpu=${POWER_BENCH_CPU_ID:-$(awk -F': ' '/^model name/ {print $2; exit}' /proc/cpuinfo)}
test -n "$cpu"
backend=$(sha256sum "$bc.jar" | cut -d' ' -f1)
for fork in 1 2 3; do
    for mode in train replay; do
        java -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -Xms48m -Xmx48m -cp "$out:$classes:$bc.jar" transfer.PowerTrial \
            "$mode" "$out/profile-$fork" "$cpu/$backend" "$((193643 + 7919 * fork))" > "$out/$mode-$fork.tsv"
    done
done
