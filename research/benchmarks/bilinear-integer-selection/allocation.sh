#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
out=$(realpath -m "${1:?pass an output directory}")
mkdir -p "$out"
cache=${MAVEN_REPO_LOCAL:-"$HOME/.m2/repository"}
cp=$(find "$repo" -type d -path '*/target/classes' | paste -sd: -)
jackson=$(python3 -c 'from xml.etree.ElementTree import parse; import sys; print(parse(sys.argv[1]).findtext("{*}properties/{*}jackson.annotations.version"))' "$repo/pom.xml")
cp="$cp:$cache/com/fasterxml/jackson/core/jackson-annotations/$jackson/jackson-annotations-$jackson.jar:$cache/org/bouncycastle/bcprov-jdk18on/1.85.2/bcprov-jdk18on-1.85.2.jar"
javac -Xlint:all -Werror -cp "$cp" -d "$out" "$here/GenerateSelection.java"
java -cp "$out:$cp" transfer.GenerateSelection "$out/Pairs.java" paired
javac -Xlint:all -Werror -cp "$out:$cp" -d "$out" "$out/Pairs.java" "$here/AllocationTransfer.java"
for fork in 1 2 3; do
    java -Xms128m -Xmx256m -cp "$out:$cp" transfer.AllocationTransfer > "$out/fork-$fork.tsv"
done
