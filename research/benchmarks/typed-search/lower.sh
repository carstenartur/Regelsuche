#!/usr/bin/env bash
# Run after reproduce.sh in the same folder. Keep the original plans and all measured arrays.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
(cd "$q" && sha256sum --quiet -c protocol.sha256)
mkdir lowered
cd lowered
ln -s ../{train,test,truth} .
sed '/return new Method(id, program::fit);/i\        if (id.startsWith("dsl_")) {\n            var flow = program.asFlow().orElseThrow();\n            return new Method(id, (x, y) -> flow.fit(x, y).bestKnown().orElseThrow().formula());\n        }' "$q/Probe.java" > Probe.java
javac -Xlint:all,-path -Werror -cp "$CP" Probe.java
for run in 1 2 3; do
    taskset -c "${FIRST_CPU:-0}" java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx710m \
      -cp ".:$CP" Probe "$run"
    diff -q <(cut -d, -f1,2,4- "../predictions$run.csv") <(cut -d, -f1,2,4- "predictions$run.csv")
done
python3 "$q/experiment.py" score
