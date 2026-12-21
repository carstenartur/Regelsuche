#!/usr/bin/env bash
# Run in a new directory. For the entire comparison supply the six earlier input directories.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
export OPENBLAS_NUM_THREADS=1
for d in families blind; do
    if [ ! -d "$d" ]; then python3 -B "$here/$d.py"; fi
done
mkdir classes fresh
ln -s ../blind fresh/blind
CP="$PWD/classes"
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
export CP
javac -proc:none -cp "$CP" -d classes "$here"/*.java
prior=""
if [ -d history ]; then
    prior="history prior independent safety laws confirm"
    python3 -B "$here/run.py" tree $prior
    cat tree?.tsv > previous.tsv
    mkdir reference
    mv tree?.tsv tree?.log reference/
fi
python3 -B "$here/run.py" tree families
python3 -B "$here/run.py" paths families $prior
(cd fresh && python3 -B "$here/run.py" tree blind && python3 -B "$here/run.py" paths blind)
python3 -B "$here/probe.py" probes families blind $prior
if [ -d history ]; then python3 -B "$here/analyze.py"; fi
