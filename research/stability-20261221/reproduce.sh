#!/usr/bin/env bash
# Run in a fresh directory populated from the private evidence archive.
set -eu
here=$(cd "$1" && pwd)
repo=$(cd "$here/../../.." && pwd)
prior="$here/../adaptive-portfolio-20261221"
shared="$here/../joint-grammar-20261221"
mkdir -p guard-classes
cp=guard-classes
for m in core extension-api measurement-core solver-ir validation egraph search math-algorithms; do
    cp="$cp:$repo/regelsuche-$m/target/classes"
done
javac -sourcepath '' -proc:none -cp "$cp" -d guard-classes "$prior/Compare.java" "$prior/Train.java" "$shared/Learn.java" "$here/GuardRun.java"
java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx190m -XX:+UseSerialGC -cp "$cp" GuardRun <full.list >rerun.tsv
awk -F '\t' 'NR==FNR{if($10>0)bad[$1]=1;next} $1 in bad' rerun.tsv full.list > recheck.list
java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx190m -XX:+UseSerialGC -cp "$cp" GuardRun finite <recheck.list >recheck.tsv
python3 "$here/audit.py" rerun.tsv recheck.tsv
python3 "$here/classify.py"
