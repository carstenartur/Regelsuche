#!/usr/bin/env bash
# Run in a new directory with pinned data/ and absolute Java 25 CP.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
original="$q/../architecture-flow/transfer54"
(cd "$q" && sha256sum --quiet -c protocol.sha256)
sha256sum --quiet -c "$original/inputs.sha256"
mkdir classes train test truth
python3 "$original/split.py"
python3 "$q/experiment.py" generate
javac -Xlint:all,-path -Werror -cp "$CP" -d classes "$q/Probe.java"
for run in 1 2 3; do
    taskset -c "${FIRST_CPU:-0}" java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx710m \
      -cp "classes:$CP" Probe "$run"
done
python3 "$q/experiment.py" score
javac -Xlint:all,-path -Werror -cp "$CP" -d classes "$q/Branches.java"
echo run,block,recompute_ns,checkpoint_ns,manual_ns > branches.csv
for run in 1 2 3; do
    taskset -c "${FIRST_CPU:-0}" java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx710m \
      -cp "classes:$CP" Branches "$run" >> branches.csv
done
