#!/usr/bin/env bash
# Run from a clean output directory with Java 25 and compiled Maven classes.
set -eu
here=$(cd "$1" && pwd)
repo=$(cd "$here/../../.." && pwd)
shared="$here/../joint-grammar-20261221"
mkdir classes
CP=classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
javac -proc:none -cp "$CP" -d classes "$here/Train.java" "$here/Compare.java" "$shared/Learn.java" "$shared/Batch.java"
run_java() {
    java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx190m -cp "$CP" "$@"
}
if ! test -s rules.tsv; then
    python3 "$shared/laws.py"
    run_java Learn > rules.tsv
fi
test "$(wc -l < rules.tsv)" -eq 24
run_java Train > prior.tsv
test "$(wc -l < prior.tsv)" -eq 9
python3 "$here/panel.py"
if test -d history; then
    for f in history/*.train; do
        k=${f%.train}
        printf '%s\t%s\t%s.external\n' "${k#*/}" "$f" "$k"
    done > history.list
    test "$(wc -l < history.list)" -eq 444
else
    : > history.list
fi
cat history.list panel.list > all.list
for arm in base new carry raw; do
    run_java Batch "$arm" < all.list > "$arm.tsv"
done
python3 "$here/holdout.py"
for arm in base raw; do
    run_java Batch "$arm" < holdout.list > "$arm-independent.tsv"
done
for arm in new carry raw raw-independent; do python3 "$here/evaluate.py" "$arm"; done
