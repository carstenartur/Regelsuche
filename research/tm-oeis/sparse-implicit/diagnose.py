#!/usr/bin/env python3
"""Choose the first 256 frozen TM abstentions in deterministic SHA-256 order."""
import csv
import hashlib
import sys
from pathlib import Path

source, output = map(Path, sys.argv[1:])
with (source/"product-predictions.tsv").open() as file:
    keys = [r["case"] for r in csv.DictReader(file, delimiter="\t")
            if r["case"].startswith("tm") and r["decision"] == "NO_FORECAST"]
keys.sort(key=lambda k: hashlib.sha256(("Regelsuche-implicit-diagnosis/"+k).encode()).digest())
selected = set(keys[:256])
# The separate, previously scored positive example is reported outside the diagnostic sample.
selected.add("tm7661-25")
with (source/"inputs.tsv").open() as file, output.open("x") as target:
    target.write(next(file))
    target.writelines(row for row in file if row.split("\t", 1)[0] in selected)
