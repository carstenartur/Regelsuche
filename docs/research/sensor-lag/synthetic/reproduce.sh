#!/usr/bin/env bash
# Run with Java 25, Python 3.9+ and an already compiled checkout.
set -euo pipefail
export LC_ALL=C
study=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
(cd "$study" && sha256sum --quiet -c frozen.sha256)
mkdir "$2"
classes=$(find "$root" -maxdepth 3 -type d -path '*/target/classes' | sort | paste -sd:)
cd "$2"
java -XX:ActiveProcessorCount=1 -Xmx768m -cp "$classes" "$study/LagStudy.java" > raw.tsv
python3 -B "$study/score.py"
sha256sum raw.tsv lags.tsv events.tsv > results.sha256
if [[ -f "$study/evidence.zip" ]]; then
    python3 - "$study/evidence.zip" <<'PY'
from pathlib import Path
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as archive:
    for name in ("raw.tsv","lags.tsv","events.tsv","results.sha256"):
        if Path(name).read_bytes() != archive.read(name):
            raise SystemExit(name+" differs from the original run")
        print(name+" matches the original run")
PY
fi
