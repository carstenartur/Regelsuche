#!/usr/bin/env bash
# Run in a clean copy of the private evidence directory. Pass the patched, compiled repository.
set -euo pipefail
repo=$(cd "$1" && pwd)
cp=classes
mkdir -p classes plain
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    cp="$cp:$repo/regelsuche-$m/target/classes"
done
javac -sourcepath '' -proc:none -cp "$cp" -d classes Compare.java Train.java Learn.java NextRun.java
sed 's/if (best.error>1e-11) best=reweight(best);/\/\/ IRLS disabled for ablation./' ProfiledRatios.java >plain/ProfiledRatios.java
javac -sourcepath '' -proc:none -cp "$cp" -d plain plain/ProfiledRatios.java
run_search() {
    java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx150m -XX:+UseSerialGC -cp "$cp" NextRun "$@"
}
for i in 0 1 2; do
    awk -v k=$i 'NR%3==k' full.list | run_search > "$i.tsv"
done
python3 fresh.py
run_search base <trial.list >base.tsv
run_search <trial.list >full.tsv
python3 permute.py
python3 confirmatory.py
run_search base <confirmatory.list >confirmatory-base.tsv
run_search <confirmatory.list >confirmatory-full.tsv
run_search <permuted.list >permuted.tsv
cp="plain:$cp"
run_search <trial.list >plain.tsv
python3 motifs.py
python3 evaluate.py
