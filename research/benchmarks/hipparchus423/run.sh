#!/bin/bash
set -eu
out=$(dirname "$0")/results
for b in "$@"; do
  cls=Reference
  cp=$b
  if [[ $b == series ]]; then cls=Candidate; cp=develop; fi
  for mode in ${MODES:-avgt ss}; do
    opts=(-wi 0 -i 1 -f 3 -p family=kepler)
    heap='-Xms512m -Xmx2g'
    if [[ $mode == avgt ]]; then
        opts=(-wi 3 -w 1s -i 5 -r 1s -f 3)
        heap='-Xms128m -Xmx512m'
    fi
    taskset -c "${CPU:-3}" java -cp "finalbench:$cp:lib/*" org.openjdk.jmh.Main "study.$cls.*" -bm "$mode" "${opts[@]}" -t 1 -tu us -prof gc -jvmArgs "$heap -XX:ActiveProcessorCount=1 -XX:+UseSerialGC" -foe true -rf json -rff "$out/$b-$mode.json" > "$out/$b-$mode.log" 2>&1
  done
done
