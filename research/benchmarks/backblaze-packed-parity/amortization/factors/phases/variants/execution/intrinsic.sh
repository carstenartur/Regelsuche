#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
mkdir "$dir/intrinsic"
jdks=(25 27 28)
arms=(normal disabled)
for b in 0 1; do
  for i in 0 1 2; do
    ver=${jdks[$(((i+b)%3))]}
    home=J$ver
    for j in 0 1; do
      arm=${arms[$(((j+b+i)%2))]}
      extra=""
      if [[ $arm == disabled ]]; then extra="-XX:DisableIntrinsic=_compress_l,_expand_l"; fi
      p="$dir/intrinsic/$ver-$b-$arm"
      echo "$ver $b $arm" >&2
      taskset -c "${CPUS:-7,8}" "${!home}/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dir" -cp "$dir:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Measure.encode -foe true -p block="$b" -p variant=SliceShared -jvmArgs "--add-modules=jdk.incubator.vector -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation -XX:LogFile=$p.xml $extra" -rf json -rff "$p.json"
    done
  done
done
