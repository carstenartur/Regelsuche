#!/usr/bin/env bash
# Run in a new directory. No source data or results are written to the checkout.
set -euo pipefail
cd "$(dirname "$0")"
export REPO="$(git rev-parse --show-toplevel)"
dest=${1:?Pass the path of a new output directory}
mkdir "$dest"
cp *.py env.sh "$dest/"
cp -r src "$dest/"
cd "$dest"
. ./env.sh
cpu=$(python3 -c 'import os; print(min(os.sched_getaffinity(0)))')
(cd "$REPO" && mvn -B -pl regelsuche-math-algorithms -am compile)
javac -encoding UTF-8 -cp "$CP" -d classes src/*.java
for script in fetch prepare more road heldout; do python3 "$script.py"; done
python3 -m unittest -q test_sweden
taskset -c "$cpu" python3 evaluate.py 0 1
for arm in Grouped Adaptive; do taskset -c "$cpu" python3 panel.py "$arm" 0 1; done
taskset -c "$cpu" python3 baselines.py 0 1
for d in cnc concrete airfoil; do taskset -c "$cpu" python3 papers.py "$d"; done
for y in 2013 2014 2015; do taskset -c "$cpu" python3 turbine.py "$y"; done
python3 compare.py
python3 verify.py
