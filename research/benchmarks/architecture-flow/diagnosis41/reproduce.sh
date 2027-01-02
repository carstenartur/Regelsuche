#!/usr/bin/env bash
# Fresh output directory. PRIOR points to measured transfer54 files, CP to current Java classes.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
p="$q/../transfer54"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
pin=(taskset -c "${FIRST_CPU:-0}")
mkdir -p witness classes rs cv/rs
ln -s "$PRIOR/train" data
ln -s data train
ln -s "$PRIOR/test" test
ln -s "$PRIOR/truth" truth
ln -s "$PRIOR/pred" prior
ln -s "$p"/{forecast.csv,diagnosis.csv,library.tsv} .
ln -s ../data ../test ../library.tsv cv/
export CP="$PWD/classes:$CP"
javac -Xlint:all,-path -Werror -cp "$CP" -d classes "$p/Train.java" "$q"/*.java
invoke() {
    "${pin[@]}" java -XX:ActiveProcessorCount=1 -Xmx1g -cp "$CP" de.regelsuche.math.algorithms.scientific."$1"
}
invoke DecisionProbe >decisions.tsv
"${pin[@]}" python3 "$q/../series59/run.py" 0 1 ArchiveProbe >w0
(cd cv && "${pin[@]}" python3 "$q/../series59/run.py" 0 1 ValidationProbe >w0)
"${pin[@]}" python3 "$q/export.py" >export.log
invoke WitnessProbe >replay.csv
python3 "$q/audit.py"
python3 "$q/validation.py"
