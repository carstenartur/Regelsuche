#!/usr/bin/env bash
# Run in a fresh directory. PRIOR points to the raw evidence of #1871 including prior/ and witness/.
# CP is an absolute classpath for this branch. FIRST_CPU is an available logical CPU.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
p="$q/../transfer54"
g="$q/../diagnosis41"
pin=(taskset -c "${FIRST_CPU:-0}")
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
mkdir -p classes rs cv/rs
ln -s "$PRIOR/prior/train" data
ln -s "$PRIOR/prior/test" test
ln -s "$PRIOR/prior/truth" truth
ln -s "$PRIOR/prior/pred" prior
ln -s "$PRIOR/witness" witness
ln -s "$p"/{forecast.csv,diagnosis.csv,library.tsv} .
ln -s ../data ../test ../library.tsv cv/
export CP="$PWD/classes:$CP"
javac -Xlint:all,-path -Werror -cp "$CP" -d classes "$p/Train.java" "$g/DecisionProbe.java" "$q"/*.java
invoke() {
    "${pin[@]}" java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx288m -cp "$CP" de.regelsuche.math.algorithms.scientific."$1"
}
invoke DecisionProbe >decisions.tsv
cmp decisions.tsv "$PRIOR/decisions.tsv"
invoke GraphProbe >replay.csv
"${pin[@]}" python3 "$q/../series59/run.py" 0 1 ArchiveProbe >w0
(cd cv && "${pin[@]}" python3 "$q/../series59/run.py" 0 1 ValidationProbe >w0)
python3 "$g/audit.py"
python3 "$g/validation.py"
python3 "$q/compare_limits.py" "$g"
python3 "$q/scan.py" "$q/../../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific"
