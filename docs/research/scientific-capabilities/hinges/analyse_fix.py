#!/usr/bin/env python3
"""Keep the frozen study untouched and summarize the separately named fix replay."""
import csv
import hashlib
import json
from pathlib import Path
import runpy
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]


def read(name):
    with (HERE / name).open(encoding="utf-8", newline="") as handle:
        return list(csv.DictReader(handle, delimiter="\t"))


def compare(first, second, omitted=()):
    if len(first) != len(second):
        raise ValueError("different row counts")
    if first[0].keys() != second[0].keys():
        raise ValueError("different column names")
    fields = [key for key in first[0] if key not in omitted]
    differences = [{"row": index, "field": field, "before": left[field], "after": right[field]}
                   for index, (left, right) in enumerate(zip(first, second))
                   for field in fields if left[field] != right[field]]
    return {"rows": len(first), "compared_cells": len(first) * len(fields),
            "equal": not differences, "differences": differences}


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: analyse_fix.py FROZEN_SOURCE_COMMIT")
    frozen_analysis = runpy.run_path(str(HERE / "analyse.py"))
    first = read("fix-round-1-confirmation.tsv")
    second = read("fix-round-1-replay.tsv")
    summary = frozen_analysis["summarize"](first, second)
    summary["frozen_source_commit"] = sys.argv[1]
    summary["historical_comparison"] = compare(read("confirmation-a.tsv"), first, ("wall_nanos",))
    summary["complexity_replay"] = compare(read("fix-round-1-confirmation.tsv.complexity.tsv"),
                                           read("fix-round-1-replay.tsv.complexity.tsv"))
    if not summary["complexity_replay"]["equal"]:
        raise ValueError("complexity companion replay differs")
    names = ("PROTOCOL.md", "development.tsv", "confirmation-a.tsv", "confirmation-b.tsv",
             "fix-round-1-confirmation.tsv", "fix-round-1-replay.tsv",
             "fix-round-1-confirmation.tsv.complexity.tsv", "fix-round-1-replay.tsv.complexity.tsv",
             "fix-round-1-probe.tsv")
    summary["sha256"] = {name: hashlib.sha256((HERE / name).read_bytes()).hexdigest() for name in names}
    sources = (
        "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidates.java",
        "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java",
        "regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotCandidatesTest.java",
        "regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/AdditiveKnotStudyTest.java")
    summary["source_sha256"] = {name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest() for name in sources}
    (HERE / "fix-round-1-summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
    print(json.dumps({key: value for key, value in summary.items() if key != "families"}, indent=2))
