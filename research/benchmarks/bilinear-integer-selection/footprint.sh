#!/usr/bin/env bash
# Run after Maven compiled regelsuche-discovery and regelsuche-optimization-sdk with JDK 25.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
version=$(python3 -c 'from xml.etree.ElementTree import parse; import sys; print(parse(sys.argv[1]).findtext("{*}properties/{*}jackson.annotations.version"))' "$repo/pom.xml")
cache=${MAVEN_REPO_LOCAL:-"$HOME/.m2/repository"}
cp=$(find "$repo" -type d -path '*/target/classes' | paste -sd: -)
cp="$cp:$cache/com/fasterxml/jackson/core/jackson-annotations/$version/jackson-annotations-$version.jar"
javac -Xlint:all -Werror -cp "$cp" -d "$out" "$here/GenerateSelection.java" "$here/FootprintSelection.java"
java -cp "$out:$cp" transfer.GenerateSelection "$out/Selected.java" > "$out/selection.txt"
cmp "$out/Selected.java" "$here/selected-source.txt"
java -cp "$out:$cp" transfer.FootprintSelection | tee "$out/measured.tsv"
diff -u "$here/footprint.tsv" "$out/measured.tsv"
