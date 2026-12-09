#!/usr/bin/env bash
# Usage: bash reproduce.sh /path/to/compiled/Regelsuche /path/to/new/output
set -euo pipefail
study=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
mkdir "$2"
out=$(cd "$2" && pwd)
(cd "$study" && sha256sum --quiet -c frozen.sha256)
(cd "$root" && sha256sum --quiet -c "$study/solver-sources.sha256") || echo "Solver sources differ from the measured snapshot." >&2
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
cd "$out"
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$study/NoiseStudy.java" > noise.tsv
python3 -B "$study/summarize.py" > summary.log
sha256sum -c "$study/outcomes.sha256"
