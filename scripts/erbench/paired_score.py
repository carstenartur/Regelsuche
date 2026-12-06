"""Score each distinct frozen predictor once per draw and retain per-solver fit data."""
import argparse
import csv
import json
import signal
from pathlib import Path

from external import matrix
from prepare import upstream
from score import score, timeout


def evaluate(scoring, models, output, recovery):
    manifest = json.loads((scoring / "manifest.json").read_text())
    arms = []
    for path in models:
        with path.open() as stream:
            rows = list(csv.DictReader(stream, delimiter="\t"))
        by_id = {row["id"]: row for row in rows}
        if len(rows) != len(by_id) or by_id.keys() != manifest.keys():
            raise ValueError(f"incomplete, duplicate or surplus predictions: {path}")
        arms.append(by_id)
    with output.open("x", newline="") as stream:
        writer = None
        for key, entry in sorted(manifest.items()):
            x, y = matrix(scoring / (key + ".bin"))
            common = {}
            for arm in arms:
                row = arm[key]
                if row["train_sha256"] != entry["train_sha256"]:
                    raise ValueError("input mismatch")
                model = row["status"], row["expression"]
                if model not in common:
                    common[model] = score(row, entry, x, y, recovery)
                result = common[model].copy()
                for field in ("solver", "fit_seconds", "startup_seconds"):
                    result[field] = row[field]
                result["diagnostic"] = result["diagnostic"] or "-"
                if writer is None:
                    writer = csv.DictWriter(stream, fieldnames=result, delimiter="\t", lineterminator="\n")
                    writer.writeheader()
                writer.writerow(result)
            stream.flush()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("scoring", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("models", nargs="+", type=Path)
    args = parser.parse_args()
    upstream(args.source)
    from metrics import recovery
    signal.signal(signal.SIGALRM, timeout)
    evaluate(args.scoring, args.models, args.output, recovery)
