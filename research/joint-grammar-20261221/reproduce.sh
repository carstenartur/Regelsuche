#!/usr/bin/env bash
# Use a fresh directory, optionally containing history, prior, families and blind.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
export OPENBLAS_NUM_THREADS=1
python3 -B "$here/laws.py"
mkdir classes
CP="$PWD/classes"
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
export CP
javac -J-XX:ActiveProcessorCount=1 -proc:none -cp "$CP" -d classes "$here"/*.java
java -XX:ActiveProcessorCount=1 -Xmx320m -cp "$CP" Learn > rules.tsv
python3 -B "$here/final_draw.py"
if [ -d history ]; then
    python3 -B "$here/run.py" paths history prior control families blind
    python3 -B "$here/run.py" joint control history prior families blind
    python3 -B "$here/probe.py" probes control hold history prior families blind
else
    python3 -B "$here/run.py" paths control
    python3 -B "$here/run.py" joint control
    python3 -B "$here/probe.py" probes control hold
fi
python3 -B "$here/follow.py"
python3 -B "$here/retry.py"
python3 -B "$here/check.py"
python3 -B "$here/check_run.py"
python3 -B "$here/factorial.py"
if [ -d history ]; then
    python3 -B "$here/run.py" early history prior control hold families blind
else
    python3 -B "$here/run.py" early control hold
fi
python3 -B "$here/again.py"
python3 -B "$here/again.py" earlyLarge lateSmall
if [ -d history ]; then
    export PYTHONPATH="$repo/scripts/erbench:$1/src:${PYTHONPATH:-}"
    python3 -B "$here/diagnose.py" "$1"
    python3 -B "$here/priority.py"
    python3 -B "$here/factorial_results.py"
    python3 -B "$here/redraw.py" "$1"
    python3 -B "$here/redraw_run.py"
    python3 -B "$here/redraw_results.py"
fi
