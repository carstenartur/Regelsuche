#!/bin/bash
set -eu
for seed in 8901 8902 8903;do
 pair=Packed,CompactPREFERRED
 order='27 28'
 if [[ $seed == 8902 ]];then pair=CompactPREFERRED,Packed; order='28 27';fi
 for v in $order;do
 echo $v $seed
 j$v/bin/java --add-modules jdk.incubator.vector -cp "lib/*:v78/$v/classes" org.openjdk.jmh.Main tuning.Study -t 1 -f 1 -wi 5 -w 400ms -i 6 -r 400ms -p name=$pair -p seed=$seed -p size=1024,4096,16384,65536 -foe true -prof gc -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' -rf json -rff life/w$v-$seed.json > life/w$v-$seed.log 2>&1
 done
done
