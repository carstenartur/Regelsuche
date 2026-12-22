#!/usr/bin/env bash
set -euo pipefail
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 LC_ALL=C.UTF-8
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
src=$root/docs/research/dynamic-residual-20261221/replay
work=$(mktemp -d)
echo "Output $work"
cd "$work"
ln -s "$root" repo
mkdir -p author/src classes strict results
cp "$src"/{Matrix.java,Learn.java,Train.java,prior.tsv,rules.tsv} .
cp "$here"/{PairedTail.java,LimitControl.java,compare.py,history.py,report.py} .
cp "$src"/{labels.py,symbol.py} .
(cd "$root" && mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile -DskipTests)
CP=classes
for m in core measurement-core validation egraph search math-algorithms; do
 CP="$CP:repo/regelsuche-$m/target/classes"
done
export CP
javac -proc:none -cp "$CP" -d classes *.java
for i in train.csv src/{utils,benchmark,metrics}.py; do
 curl --fail --location --retry 3 "https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/resolve/95bf15c27de68c3f170ca6140d2e4a811c60344f/$i" -o "author/$i"
done
export PYTHONPATH=$PWD/author/src:$PWD/repo/scripts/erbench
for a in --development ''; do python repo/docs/research/structure-reconstruction-20261220/erbench_panel.py author $a; done
find development independent -name '*.train' |sort |sed 's/\.train$//'|awk '{print $0"\t"$0".train\t"$0".external"}' >jobs
split -n r/8 -d jobs strict/part
printf '%s\n' strict/part?? | xargs -P8 -n1 bash -c 'java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx420m -XX:+UseSerialGC -cp "$CP" PairedTail robust standard <"$1" >"$1.tsv"' _
python compare.py strict |tee strict/stats
python labels.py
python history.py strict
python report.py strict |tee strict/report.txt
java -cp "$CP" LimitControl |tee strict/limits.txt
