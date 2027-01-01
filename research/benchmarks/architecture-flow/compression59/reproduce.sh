#!/usr/bin/env bash
# Run in a clean output directory. Set OLD_CP and NEW_CP to the two absolute classpaths.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
p="$q/../series59"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
export PYTHONPATH="$p:$p/..:${PYTHONPATH:-}"
mkdir ref gp data base new
cp "$p/schema.json" .
python3 "$p/prep.py" >manifest
sha256sum --quiet -c "$p/inputs.sha256"
python3 "$p/reference.py" 0 1 poly ridge extra forest hist rbf xgb cat lgb
python3 "$p/sparse.py"
python3 "$p/gp.py" 0 1
arm() (
    cd "$1"; mkdir rs classes
    ln -s ../data data
    export CP=$PWD/classes:$2
    javac -cp "$CP" -d classes "$3.java"
    taskset -c "${FIRST_CPU:-0}" python3 "$p/run.py" 0 1 "$4" >w0
)
arm base "$OLD_CP" "$q/../regions59/PartitionProbe" PartitionProbe
arm new "$NEW_CP" "$q/CompressProbe" CompressProbe
python3 "$p/witness.py" >reference.rpn
javac -cp "$NEW_CP" -d new/classes "$p/WitnessProbe.java"
java -Xss16m -cp "new/classes:$NEW_CP" de.regelsuche.math.algorithms.scientific.WitnessProbe >replay.csv
python3 "$q/audit.py"
export CP="$PWD/new/classes:$NEW_CP"
javac -cp "$CP" -d new/classes "$q/CompressionReplay.java" "$q/CompressionHoldout.java" "$q/../regions59/HoldoutProbe.java"
java -XX:ActiveProcessorCount=1 -Xmx710m -cp "$CP" de.regelsuche.math.algorithms.scientific.CompressionReplay >replayed.csv
python3 "$q/compression.py"
python3 "$q/gates.py"
taskset -c "${FIRST_CPU:-0}" python3 "$q/../regions59/holdout.py"
taskset -c "${FIRST_CPU:-0}" python3 "$q/holdout.py"
