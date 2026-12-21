#!/usr/bin/env bash
set -eu
here=$(cd "$1" && pwd)
repo=$(cd "$here/../../.." && pwd)
test -s rules.tsv
python3 "$here/fresh.py"
python3 "$here/supplement.py"
mkdir classes
CP=classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    CP="$CP:$repo/regelsuche-$m/target/classes"
done
javac -proc:none -cp "$CP" -d classes "$here"/*.java
set -- extra.list fresh.list
if test -d history; then
    for f in history/*.train; do
        k=${f%.train}
        printf '%s\t%s\t%s.external\n' "${k#*/}" "$f" "$k"
    done > history.list
    test "$(wc -l < history.list)" -eq 444
    set -- "$@" history.list
fi
java -XX:ActiveProcessorCount=1 -Xmx156m -cp "$CP" Isolated "$@" > isolated.tsv
java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx156m -cp "$CP" Pair "$@" > final.tsv
