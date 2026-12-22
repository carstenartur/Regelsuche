#!/usr/bin/env bash
# Run from a fresh work directory with a compiled Regelsuche checkout.
set -eu
root=$(realpath "$1")
here="$root/docs/research/qualification-20261222"
replay="$root/docs/research/dynamic-residual-20261221/replay"
mkdir -p classes
cp "$replay"/{Learn.java,Train.java,Matrix.java,prior.tsv,rules.tsv,Dynamics.java} .
cp "$here"/{Fit.java,Impulse.java,qualified.py,submit22.py,check_submission.py,verify_candidate.py} .
cp "$root/docs/research/feature-discovery-20261222/SparseRun.java" .
export CP=classes
for m in core measurement-core validation egraph search math-algorithms; do
    CP="$CP:$root/regelsuche-$m/target/classes"
done
export PYTHONPATH="$root/scripts/erbench"
javac -proc:none -cp "$CP" -d classes *.java
python -m unittest -v test_export_selection
python verify_candidate.py
python check_submission.py
java -XX:ActiveProcessorCount=1 -Xmx340m -cp "$CP" Impulse >impulse.txt
