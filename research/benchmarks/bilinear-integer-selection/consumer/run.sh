#!/usr/bin/env bash
set -eu -o pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../../.." && pwd)
out=$(realpath -m "${1:?supply an output directory}")
mkdir -p "$out"
cache=${MAVEN_REPO_LOCAL:-"$HOME/.m2/repository"}
bc="$cache/org/bouncycastle/bcprov-jdk18on/1.85.2/bcprov-jdk18on-1.85.2"
jackson=$(python3 -c 'from xml.etree.ElementTree import parse;import sys;print(parse(sys.argv[1]).findtext("{*}properties/{*}jackson.annotations.version"))' "$repo/pom.xml")
cp=$(find "$repo" -type d -path '*/target/classes' | paste -sd: -)
cp="$cp:$bc.jar:$cache/com/fasterxml/jackson/core/jackson-annotations/$jackson/jackson-annotations-$jackson.jar"
javac -Xlint:all -Werror -cp "$cp" -d "$out" "$here/../GenerateSelection.java"
java -cp "$out:$cp" transfer.GenerateSelection "$out/Pairs.java" paired
python3 "$here/prepare.py" "$bc-sources.jar" "$out/Pairs.java" "$out/TrialField.java"
javac -Xlint:all -Werror -cp "$out:$cp" -d "$out" "$out/TrialField.java" "$here/ConsumerBench.java"
for fork in 1 2 3; do
    java -XX:ActiveProcessorCount=2 -Xms192m -Xmx192m -cp "$out:$cp" transfer.ConsumerBench > "$out/fork-$fork.tsv"
done
