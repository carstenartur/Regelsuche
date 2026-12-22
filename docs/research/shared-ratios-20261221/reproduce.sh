#!/usr/bin/env bash
# From an unpacked private evidence directory with compiled Java 25 Maven modules.
set -eu
here=$(cd "$1" && pwd)
repo=$(cd "$here/../../.." && pwd)
prior="$here/../adaptive-portfolio-20261221"
shared="$here/../joint-grammar-20261221"
mkdir -p ratio-classes
cp=ratio-classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    cp="$cp:$repo/regelsuche-$m/target/classes"
done
javac -sourcepath '' -proc:none -cp "$cp" -d ratio-classes "$prior/Compare.java" "$prior/Train.java" "$shared/Learn.java" "$here/RatioRun.java"
run_ratio() {
    java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx190m -XX:+UseSerialGC -cp "$cp" RatioRun "$@"
}
for i in 0 1 2; do
    awk -v k=$i 'NR%3==k' full.list | run_ratio > "$i.tsv"
done
python3 "$here/fresh.py"
run_ratio base <bonus.list >control.tsv
run_ratio <bonus.list >candidate.tsv
python3 "$here/evaluate.py"
