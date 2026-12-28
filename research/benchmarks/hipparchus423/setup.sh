#!/bin/bash
set -eu
out=$(dirname "$0")/results
for b in develop issue-423 series; do
  method=reference
  cp=$b
  if [[ $b == series ]]; then method=series; cp=develop; fi
  taskset -c "${SETUP_CPU:-7}" java -Djava.io.tmpdir="$PWD/tmp-setup" -cp "finalbench:$cp:lib/*" org.openjdk.jmh.Main "study.SetupCost.$method" -bm ss -wi 0 -i 1 -f 3 -t 1 -tu us -prof gc -jvmArgs '-Xms512m -Xmx2g -XX:ActiveProcessorCount=1 -XX:+UseSerialGC' -foe true -rf json -rff "$out/$b-setup.json" > "$out/$b-setup.log" 2>&1
done
