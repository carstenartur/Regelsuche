#!/usr/bin/env bash
# Usage: bash reproduce.sh /path/to/compiled/Regelsuche /path/to/new/output
set -euo pipefail
export LC_ALL=C
study=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
mkdir "$2"
out=$(cd "$2" && pwd)
(cd "$study" && sha256sum --quiet -c reproduction.sha256)
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
cd "$out"
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$study/EventStudy.java" > raw.tsv
python3 -B "$study/score.py"
sha256sum raw.tsv summary.tsv pairs.tsv > results.sha256
if [[ -f "$study/evidence.zip" ]]; then
    python3 - "$study/evidence.zip" <<'PY'
import sys, zipfile
from pathlib import Path
with zipfile.ZipFile(sys.argv[1]) as archive:
    for name in ("raw.tsv","summary.tsv","pairs.tsv","results.sha256"):
        if archive.read(name) != Path(name).read_bytes():
            raise SystemExit(name+" differs from the original experiment")
        print(name+" matches the original experiment")
PY
fi
