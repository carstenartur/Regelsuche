"""Measure the existing stability options on completed public fits, independently of selection."""
import argparse
import csv
import hashlib
import json
import signal
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts" / "erbench"))
from equations import predict, submission_expression
from external import matrix
from prepare import upstream
from score import score, timeout


def load(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def scaled_error(expression, x, y, scale):
    with np.errstate(all="ignore"):
        predicted = predict(expression, x)
        if not np.isrealobj(predicted) or not np.isfinite(predicted).all():
            return float("inf")
        residual = (predicted.astype(np.longdouble) - y) / np.longdouble(scale)
        return float(np.sqrt(np.mean(np.square(residual))))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("work", type=Path)
    parser.add_argument("--comparison", choices=("expanded", "projected", "nested", "inner", "shared"), default="expanded")
    args = parser.parse_args()
    upstream(args.source)
    from metrics import recovery

    signal.signal(signal.SIGALRM, timeout)
    work = args.work
    manifest = json.loads((work / "panel/scoring/manifest.json").read_text())
    audited = {"expanded": ("recombined", "expanded"), "projected": ("expanded", "projected"),
               "nested": ("projected", "decimal", "nested"), "inner": ("nested", "inner"),
               "shared": ("inner", "shared")}[args.comparison]
    arms = ("joint", *audited, "expanded-stable") if args.comparison == "expanded" else audited
    fits = {}
    for arm in arms:
        rows = load(work / f"{arm}.tsv")
        fits[arm] = {r["id"]: r for r in rows}
        if len(rows) != len(manifest) or fits[arm].keys() != manifest.keys():
            raise ValueError(f"{arm}: missing or duplicate fits")
    known = {(r["id"], r["solver"]): r for r in load(work / "scores.tsv")}
    with (work / "stress.tsv").open("x", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(["id", "solver", "scaled_rmse", "extreme", "strict", "recovery", "diagnostic"])
        for key, entry in sorted(manifest.items()):
            training = work / "panel/train" / (key + ".bin")
            digest = hashlib.sha256(training.read_bytes()).hexdigest()
            _, train_y = matrix(training)
            scale = max(1e-12, np.max(np.abs(train_y - np.median(train_y))))
            x, y = matrix(work / "panel/scoring" / (key + ".bin"))
            cache = {fits[arm][key]["expression"]: known[key, arm] for arm in audited}
            for arm in arms:
                row = fits[arm][key]
                if (row["status"] != "ok" or row["train_sha256"] != entry["train_sha256"]
                        or row["train_sha256"] != digest or row["solver"] != arm):
                    raise ValueError(f"{arm}/{key}: failed fit or mismatched training data")
                expression = row["expression"]
                if expression not in cache:
                    cache[expression] = score(row, entry, x, y, recovery)
                result = cache[expression]
                submitted = submission_expression(expression, x.shape[1])
                if result["expression"] != submitted or result["status"] != "ok":
                    raise ValueError(f"{arm}/{key}: score does not match the submitted model")
                error = scaled_error(submitted, x, y, scale)
                writer.writerow([key, arm, error, int(not np.isfinite(error) or error > 1e6),
                                 result["extrapolation"], result["recovery"], result["diagnostic"] or "-"])


if __name__ == "__main__":
    main()
