#!/usr/bin/env bash
# Execute from a fresh extraction. Requires Java 25, Maven, Python, GNU tools.
set -euo pipefail
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1
ROOT=$(cd "$(dirname "$0")/../../../.." && pwd)
WORK=$(mktemp -d)
echo "Results directory $WORK/results"
find "$ROOT/docs/research/dynamic-residual-20261221/replay" -maxdepth 1 -type f -exec cp {} "$WORK/" \;
cd "$WORK"
ln -s "$ROOT" repo
mkdir -p submitted classes old frozen results data author/src sr
fetch() { curl --fail --location --retry 3 "$1" --output "$2"; }
fetch https://codeload.github.com/carstenartur/Regelsuche/tar.gz/b5b450ace959abe4892fc4694d846d8ddae694df submitted.tgz
tar -xzf submitted.tgz --strip-components=1 -C submitted
(cd "$ROOT" && mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile -DskipTests)
for m in core measurement-core validation egraph search math-algorithms; do
 cp -a "repo/regelsuche-$m/target/classes/." frozen/
done
javac -proc:none -cp frozen -d classes Matrix.java Learn.java Train.java AffineRun.java Dynamics.java
sp=$(find submitted/regelsuche-*/src/main/java -type d -path '*/src/main/java' |paste -sd:)
javac -J-Xmx900m -proc:none -cp "$(find ~/.m2/repository/com/fasterxml/jackson -name '*.jar' |paste -sd:)" -d old -sourcepath "$sp" Replay.java Matrix.java
for i in train.csv src/{utils,benchmark,metrics}.py; do
 fetch "https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/resolve/95bf15c27de68c3f170ca6140d2e4a811c60344f/$i" "author/$i"
done
export PYTHONPATH=$PWD/py:$PWD/author/src:$PWD/repo/scripts/erbench
for a in --development ''; do python repo/docs/research/structure-reconstruction-20261220/erbench_panel.py author $a || exit 1; done

bash oldrun development independent
bash run.sh development independent
python export.py
python labels.py
python symbol.py >results/symbol.tsv
python sr.py >sr2.log
test "$(find sr -name '*.train'|wc -l)" = 133
python srnoise.py
bash oldrun sr noise
bash run.sh sr noise
fetch 'https://drive.usercontent.google.com/download?id=17iS-6oBUUgrmiAcrZoG9S5sOaljZnDSy&export=download&confirm=t' data/sb.zip
unzip -jo data/sb.zip '*SNLS80mV.mat' -d data
python repo/docs/research/silverbox/prepare.py data/SNLS80mV.mat data/sb.bin
fetch 'https://www.ee.kth.se/~hjalmars/ifac_tc11_benchmarks/2009_wienerhammerstein/WienerHammerBenchMark.mat' data/wh.mat
fetch 'https://data.4tu.nl/file/5edca002-b132-4985-b8b9-2353c6e85292/2aaf0790-9ade-43d5-a718-39062524fc93' data/pwh.zip
unzip -jo data/pwh.zip '*ParWHData.mat' -d data
sha256sum -c inputs.sha256
python prepare.py
set -eu
CP=:frozen
for k in silver wh par; do
 date
 java -XX:-UsePerfData -Xmx2200m -XX:ActiveProcessorCount=1 -cp "classes$CP" Dynamics "$k" >results/$k.txt
 grep TEST results/$k.txt
done
python fm.py
bash oldrun fm &
oldpid=$!
bash run.sh fm
wait "$oldpid"
date

for k in silver wh par; do cp "results/$k.txt" "results/$k-control.txt"; done
python silvercheck.py
python audit.py development independent sr noise fm
python details.py
python cases.py
