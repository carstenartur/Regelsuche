#!/bin/bash
set -eu
out=$(dirname "$0")/results
printf 'Premain-Class: study.Footprint\n' > agent.mf
jar cfm measure.jar agent.mf -C finalbench study/Footprint.class
for b in series issue-423 develop; do
  cp=$b
  if [[ $b == series ]]; then cp=develop; fi
  taskset -c "${SIZE_CPU:-5}" java -Xms512m -Xmx2g -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -javaagent:measure.jar -cp "finalbench:$cp:lib/*" study.Footprint "$b"
done > "$out/footprint.log"
