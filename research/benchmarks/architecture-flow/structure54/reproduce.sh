#!/usr/bin/env bash
# Run in a fresh directory with absolute CP and EVIDENCE pointing to the unpacked inputs.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
mkdir classes rs
ln -s "$EVIDENCE"/{data,test,truth} .
ln -s "$q/../transfer54/library.tsv" .
export CP="$PWD/classes:$CP"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1
javac -Xlint:all,-path -Werror -cp "$CP" -d classes "$q/../transfer54/Train.java" \
      "$q/../graph54/ArchiveProbe.java" "$q/StableProbe.java"
taskset -c "${FIRST_CPU:-0}" python3 "$q/../series59/run.py" 0 1 StableProbe >w0
python3 "$q/score.py"
