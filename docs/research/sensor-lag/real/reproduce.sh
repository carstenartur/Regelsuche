#!/usr/bin/env bash
# Usage: bash reproduce.sh /path/to/compiled/Regelsuche /path/to/empty/output
set -euo pipefail
export LC_ALL=C
study=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
mkdir -p "$2/raw"
out=$(cd "$2" && pwd)
(cd "$study" && sha256sum --quiet -c frozen.sha256)
cd "$out/raw"
while read -r hash file; do
    if [[ ! -e "$file" ]]; then
        curl --fail --location --retry 3 --silent --show-error \
          "https://physionet.org/files/mitdb/1.0.0/$file" --output "$file.part"
        mv "$file.part" "$file"
    fi
    printf '%s  %s\n' "$hash" "$file" | sha256sum --quiet -c -
done < "$study/sensor-inputs.sha256"
cd "$out"
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$study/RealLagStudy.java" "$out/raw" > lag-results.tsv
python3 -B "$study/summarize.py" lag-results.tsv > summary.tsv
cat summary.tsv
if [[ -f "$study/summary.tsv" ]]; then cmp summary.tsv "$study/summary.tsv"; fi
