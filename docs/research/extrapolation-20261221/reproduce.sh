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
    python3 -B "$here/follow.py"
    python3 -B "$here/final_draw.py"
    python3 -B "$here/../adaptive-20261221/confirm.py"
    mv confirm prior
fi
mkdir classes matched
CP="$PWD/classes"
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
export CP
javac -proc:none -cp "$CP" -d classes "$here"/*.java
folders="laws independent prior"
if [ -d history ]; then folders="$folders history"; fi
for dir in $folders follow; do ln -s "../$dir" "matched/$dir"; done
(cd matched && python3 -B "$here/run.py" priority $folders follow)
python3 -B "$here/run.py" full $folders follow
python3 -B "$here/paired.py" last
python3 -B "$here/paired.py" retry
python3 -B "$here/analyze.py"
python3 -B "$here/probe.py"
