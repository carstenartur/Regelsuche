#!/usr/bin/env bash
# Run in a copy of the private evidence directory. Supply the compiled patched checkout.
set -euo pipefail
repo=$(cd "$1" && pwd)
cp=classes
mkdir -p classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    cp="$cp:$repo/regelsuche-$m/target/classes"
done
javac -sourcepath '' -proc:none -cp "$cp" -d classes Compare.java Train.java Learn.java LinkedRun.java FmRun.java
run_search() {
    java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx116m -XX:+UseSerialGC -cp "$cp" LinkedRun "$@"
}
python3 fresh.py
for i in 0 2; do
    awk -v k=$i '2*(NR%2)==k' full.list | run_search > "$i.tsv"
done
run_search base <chains.list >control.tsv
python3 evaluate.py
java -cp "$cp" FmRun >fm.tsv
java -cp "$cp" FmRun confirm >confirm-fm.tsv
java -cp "$cp" FmRun blind >blind-fm.tsv
python3 fm_eval.py
python3 fm_eval.py confirm
python3 fm_eval.py blind
