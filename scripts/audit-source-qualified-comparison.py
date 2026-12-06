#!/usr/bin/env python3
"""Audit frozen Java and PySR model tables from the common-selection protocol."""
import argparse
import csv
import subprocess
import sys
from pathlib import Path

AUDIT = Path(__file__).resolve().with_name("audit-scientific-comparison.py")


def audit(source, draw, models, output, *options):
    subprocess.run([sys.executable, str(AUDIT), "--source", str(source), "--draw", str(draw),
                    "--models", str(models), "--out", str(output), *map(str, options)], check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("source", "draw", "work", "out"):
        parser.add_argument("--" + name, required=True, type=Path)
    parser.add_argument("--arm", choices=["broad", "coordinate", "pysr", "pysr-sensitivity"], required=True)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    common_folds = args.work / "broad" / "folds.tsv"
    if args.arm.startswith("pysr"):
        variant = ["--sensitivity"] if args.arm == "pysr-sensitivity" else []
        audit(args.source, args.draw, args.work / (args.arm + ".tsv"), args.out / (args.arm + ".tsv"),
              "--folds", common_folds, *variant)
        return
    arm = args.work / args.arm
    if (arm / "folds.tsv").read_bytes() != common_folds.read_bytes():
        raise ValueError("Java profiles did not use identical training folds")
    with (arm / "scores.tsv").open() as source:
        rows = list(csv.DictReader(source, delimiter="\t"))
    for choice, filename in (("shared", "models.tsv"), ("regular", "regular.tsv"), ("law", "laws.tsv")):
        scores = arm / (choice + "-scores.tsv")
        with scores.open("w", newline="") as stream:
            writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
            writer.writerow(("task", "id_pass"))
            writer.writerows((r["task"], r["id_pass"]) for r in rows if r["choice"] == choice)
        audit(args.source, args.draw, arm / filename, args.out / (args.arm + "-" + choice + ".tsv"),
              "--native-scores", scores)


if __name__ == "__main__":
    main()
