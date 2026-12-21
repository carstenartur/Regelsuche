#!/usr/bin/env bash
# Run in a new directory. Optionally supply the prepared data folders instead.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
src=$repo/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific
export OPENBLAS_NUM_THREADS=1
if [ ! -d independent ]; then
    export PYTHONPATH="$repo/scripts/erbench:$1/src:${PYTHONPATH:-}"
    python3 -B "$here/fresh.py" "$1"
    python3 -B "$here/laws.py"
    python3 -B "$here/confirm.py"
fi
mkdir classes pilot
CP=classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
export CP
javac -proc:none -cp "$CP" -d classes "$here"/*.java
python3 -B "$here/pilot.py" "$src/AdaptiveBranchCandidates.java"
javac -proc:none -cp "$CP" -d pilot pilot/*.java
export PILOT="pilot:$CP"
folders="laws independent"
if [ -d control ]; then folders="$folders control"; fi
if [ -d history ]; then folders="$folders history"; fi
python3 -B "$here/run.py" adaptive $folders
CP="$PILOT" python3 -B "$here/run.py" balance $folders
python3 -B "$here/run.py" priority $folders
python3 -B "$here/extra.py" extra
python3 -B "$here/extra.py" retry
python3 -B "$here/analyze.py"
python3 -B "$here/probe.py"
python3 -B "$here/support.py"
python3 -B "$here/route.py"
