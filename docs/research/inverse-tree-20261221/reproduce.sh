#!/usr/bin/env bash
# Run from a fresh directory, optionally with pre-generated copies of the input folders.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
export OPENBLAS_NUM_THREADS=1
if [ ! -d independent ]; then
    export PYTHONPATH="$repo/scripts/erbench:$1/src:${PYTHONPATH:-}"
    python3 -B "$here/fresh.py" "$1"
    python3 -B "$here/laws.py"
    python3 -B "$here/confirm.py"
fi
mkdir classes baseline hold
CP="$PWD/classes"
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
export CP
javac -proc:none -cp "$CP" -d classes "$here"/*.java
folders="laws independent"
if [ -d history ]; then folders="$folders prior safety history"; fi
for dir in laws independent confirm; do ln -s "../$dir" "baseline/$dir"; done
ln -s ../confirm hold/confirm
(cd baseline && python3 -B "$here/run.py" full laws independent confirm)
python3 -B "$here/run.py" tree $folders
(cd hold && python3 -B "$here/run.py" tree confirm)
python3 -B "$here/probe.py" tight laws confirm
if [ -d history ]; then
    python3 -B "$here/probe.py" probes laws confirm independent prior safety history
    python3 -B "$here/run.py" full history prior safety
    cat full?.tsv > previous.tsv
    python3 -B "$here/analyze.py"
else
    python3 -B "$here/probe.py" probes laws confirm independent
fi
