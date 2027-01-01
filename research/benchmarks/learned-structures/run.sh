#!/usr/bin/env bash
# Use an empty working directory with data/*.csv as described in README.md.
set -eo pipefail
bench=$(cd "$(dirname "$0")" && pwd)
export REPO=$(realpath "$bench/../../..")
export PYTHONPATH=$REPO/research/benchmarks/grouped-formulas:${PYTHONPATH:-}
. "$REPO/research/benchmarks/grouped-formulas/env.sh"
cpu=${1:-0}
sha256sum -c "$bench/sources.sha256"
(cd "$bench"; sha256sum -c frozen.sha256; sha256sum -c protocol.sha256)
(cd "$REPO/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific"; sha256sum -c "$bench/impl.sha256")
javac -cp "$CP" -d classes "$bench/Probe.java" "$bench/../predictive-portfolio/Compare.java"
python3 "$bench/prepare.py"
taskset -c "$cpu" python3 "$bench/references.py" trees cars faithful pressure rock stackloss airquality
taskset -c "$cpu" python3 "$bench/baseline.py" 0 1
taskset -c "$cpu" python3 "$bench/experiment.py" 0 1
taskset -c "$cpu" python3 "$bench/pressure_check.py"
python3 "$bench/score.py"
python3 "$bench/verify.py"
