#!/usr/bin/env bash
# Start in a fresh directory with raw/, absolute OLD_CP, NEW_CP, TRAIN_DATA and PROGRAMS.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
p="$q/../series59"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
export PYTHONPATH="$p:$p/..:${PYTHONPATH:-}"
pin=(taskset -c "${FIRST_CPU:-0}")
mkdir ref gp data base new pred menu classes
cp "$q"/{schema.json,split.py,inputs.sha256} .
# Restore the single original trailing space in the frozen protocol.
sed '2s/$/ /' "$q/protocol.txt" >protocol
sha256sum --quiet -c "$q/frozen"
python3 "$p/prep.py" >manifest
sha256sum --quiet -c inputs.sha256
python3 split.py
export CP=$PWD/classes:$NEW_CP
javac -cp "$CP" -d classes "$q"/*.java
invoke() {
    "${pin[@]}" java -XX:ActiveProcessorCount=1 -Xmx710m -cp "$CP" "de.regelsuche.math.algorithms.scientific.$1" "${@:2}"
}
invoke Train "$TRAIN_DATA" "$PROGRAMS"
sha256sum --quiet -c "$q/trained.sha256"
"${pin[@]}" python3 "$p/reference.py" 0 1 poly ridge extra forest hist rbf xgb cat lgb
"${pin[@]}" python3 "$p/sparse.py"
"${pin[@]}" python3 "$p/gp.py" 0 1
arm() (
    cd "$1"
    mkdir rs
    ln -s ../data data
    export CP=$2
    "${pin[@]}" python3 "$p/run.py" 0 1 "$3" >w0
)
mkdir base/classes
javac -cp "$OLD_CP" -d base/classes "$q/../parameters59/ParameterProbe.java"
arm base "$PWD/base/classes:$OLD_CP" ParameterProbe
arm new "$CP" TransferProbe
invoke TransferReplay >replayed.csv
"${pin[@]}" python3 "$q/forecast.py"
invoke ForecastProbe
python3 "$q/score.py"
invoke ForecastProbe menu
python3 "$q/diagnose.py"
