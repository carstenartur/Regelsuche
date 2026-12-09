#!/usr/bin/env bash
# Usage: bash fit.sh /path/to/compiled/Regelsuche /path/to/panels [output_dir]
set -euo pipefail
export LC_ALL=C
build=$(realpath "$1")
data=$(realpath "$2")
out=$(realpath -m "${3:-decisions}")
mkdir "$out"
classes=$(find "$build" -maxdepth 3 -type d -path '*/target/classes' |sort|paste -sd:)
javac -proc:none -cp "$classes" -d "$out" DomainCheck.java
fit() {
    local tag=$1
    java -Xmx700m -XX:ActiveProcessorCount=1 -cp "$out:$classes" DomainCheck "$data/$tag/train/"*.bin > "$out/$tag.tsv"
    test "$(wc -l <"$out/$tag.tsv")" -eq "$(($(find -L "$data/$tag/train" -type f -name '*.bin'|wc -l)+1))"
}
fit transfer & a=$!
fit 532 & b=$!
fit 728 & c=$!
(fit 440 && fit 792) & d=$!
wait "$a"; wait "$b"; wait "$c"; wait "$d"
cd "$out"
sha256sum 532.tsv 728.tsv 440.tsv 792.tsv transfer.tsv > frozen.sha256
sha256sum -c frozen.sha256
python3 -m zipfile -c frozen.zip *.tsv frozen.sha256
