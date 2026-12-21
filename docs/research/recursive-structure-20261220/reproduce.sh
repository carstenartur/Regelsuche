#!/usr/bin/env bash
# Run from the repository root with Java 25 and the dependencies of the previous experiment.
set -eu
source_dir=$(realpath "${1:?Supply the pinned public ERBench source directory}")
output=$(realpath -m "${2:?Supply a new output directory}")
project=$PWD
program=$project/docs/research/recursive-structure-20261220
mkdir "$output"
if [ "$#" -eq 3 ]; then cp "$3" "$output/cases.tsv"; fi
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
cd "$output"
export OPENBLAS_NUM_THREADS=1
export PYTHONPATH="$project/scripts/erbench:$source_dir/src"
python "$program/erbench_panel.py" "$source_dir" --development
python "$program/erbench_panel.py" "$source_dir"
python "$program/synthetic.py"
mkdir classes
cp=classes
for module in core extension-api measurement-core solver-ir validation egraph search math-algorithms
do
  cp="$cp:$project/regelsuche-$module/target/classes"
done
export cp
javac -proc:none -cp "$cp" -d classes "$program"/*.java
python "$program/run.py" StructureReconstructionCandidates
python "$program/run.py" extended
java -XX:-UsePerfData -Xmx512m -XX:ActiveProcessorCount=1 -cp "$cp" de.regelsuche.math.algorithms.scientific.Methods <tasks >methods.tsv
java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=1 -cp "$cp" de.regelsuche.math.algorithms.scientific.Energy <tasks >energy.tsv
python "$program/individual.py"
python "$program/evaluate.py"
