#!/usr/bin/env bash
# From an empty directory, supply the directory with the original 46 NPZ files.
set -euo pipefail
bench=$(cd "$(dirname "$0")" && pwd)
export REPO=$(realpath "$bench/../../..")
export PYTHONPATH=$REPO/research/benchmarks/grouped-formulas:${PYTHONPATH:-}
set +u
. "$REPO/research/benchmarks/grouped-formulas/env.sh"
set -u
cp "$1"/*.npz work/
cp "$bench"/references.csv .
python3 "$bench/independent.py"
test "$(find work -name '*.npz' | wc -l)" -eq 97
javac -cp "$CP" -d classes "$bench/Compare.java"
# Reconstruct the diagnostic without a reserved final refit window separately.
mkdir -p diagnostic
src=$REPO/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific
sed 's/var generation = deadline.limited()/var generation = false/' "$src/PredictivePortfolio.java" >diagnostic/PredictivePortfolio.java
javac -cp "$CP" -d diagnostic diagnostic/PredictivePortfolio.java
cpu=${2:-0}
CP="$PWD/diagnostic:$CP" taskset -c "$cpu" python3 "$bench/run.py" 0 1
taskset -c "$cpu" python3 "$bench/run.py" 0 1 reserve
taskset -c "$cpu" python3 "$bench/references.py"
python3 "$bench/analyse.py"
python3 "$bench/verify.py"
