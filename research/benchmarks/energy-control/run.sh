#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
core=../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/dynamics
javac -encoding UTF-8 -Xlint:all -Werror -d "$out" "$core/FeedbackSearch.java" ./*.java
export CLASSPATH="$out"
java ExactMpcTest
java OptimizersTest
java PlantTest
case "${1:-}" in
    --test) exit 0 ;;
    --lp) python3 independent.py; exit 0 ;;
    --record|'') ;;
    *) echo "Use --test, --lp, --record or no arguments" >&2; exit 2 ;;
esac
echo '2196db35a8d6408b04606080ec40a6c83589082675248ca355d9fccc7eae3b86  data/konstanz.csv' | sha256sum -c -
mkdir "$out/data"
cp data/konstanz.csv "$out/data/"
cp report.py "$out/"
(
    cd "$out"
    java -XX:ActiveProcessorCount=1 -Xmx512m EnergyStudy
    java -XX:ActiveProcessorCount=1 -Xmx512m EnergyStudy --ties
    python3 report.py
)
if [ "${1:-}" = "--record" ]; then
    cp "$out"/*.csv .
else
    cmp results.csv "$out/results.csv"
    cmp summary.csv "$out/summary.csv"
    cmp ties.csv "$out/ties.csv"
    cmp ties-summary.csv "$out/ties-summary.csv"
    echo "All paired results and summaries match."
fi
