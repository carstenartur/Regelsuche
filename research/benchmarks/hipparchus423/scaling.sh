#!/bin/bash
set -eu
out=$(dirname "$0")/results
for b in "${@:-develop}"; do
    cp="finalbench:$b:lib/*"
    java -cp "$cp" study.Scaling > "$out/$b-check.txt"
    taskset -c "${CPU:-3}" java -cp "$cp" org.openjdk.jmh.Main 'study.Scaling.*' -bm avgt -wi 2 -w 300ms -i 4 -r 300ms -f 2 -t 1 -tu us -prof gc -jvmArgs '-Xms128m -Xmx512m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC' -foe true -rf json -rff "$out/$b-grid.json" > "$out/$b-grid.log" 2>&1
done
