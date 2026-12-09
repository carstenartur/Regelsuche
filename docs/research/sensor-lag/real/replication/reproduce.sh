#!/usr/bin/env bash
# Usage: bash reproduce.sh /compiled/Regelsuche /output [/compiled/strict-snapshot]
set -euo pipefail
export LC_ALL=C
study=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
if [[ -n "${3:-}" ]]; then strict=$(cd "$3" && pwd); fi
mkdir -p "$2"/{raw,strict,current}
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
sed -e 's/for (int record = 100; record <= 105; record++) {/int[] records = {106, 107, 108, 109, 111, 112}; for (int k = 0; k < records.length; k++) { int record = records[k];/' \
    -e 's/record == 105 ? 100 : record + 1/records[(k+1)%records.length]/' \
    "$study/../RealLagStudy.java" > current/RealLagStudy.java
sed 's/var estimate = fit.map/var estimate = fit.filter(v -> Math.abs(v.correlation()) >= .55).map/' \
    current/RealLagStudy.java > strict/RealLagStudy.java
sed 's/in range(100, 106)/in (106, 107, 108, 109, 111, 112)/' "$study/../summarize.py" > summarize.py
run_study() {
    local classes
    classes=$(find "$1" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
    java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$2/RealLagStudy.java" raw > "$3.tsv"
}
for method in strict current; do
    run_study "$root" "$method" "$method"
    python3 -B summarize.py "$method.tsv" > "$method-summary.tsv"
done
if [[ -n "${strict:-}" ]]; then
    run_study "$strict" current original
    cmp original.tsv strict.tsv
fi
python3 -B "$study/compare.py" > comparison.tsv
cat comparison.tsv
if [[ -f "$study/comparison.tsv" ]]; then cmp comparison.tsv "$study/comparison.tsv"; fi
