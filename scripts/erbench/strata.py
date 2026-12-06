"""Select anonymous matrices before fitting, then materialize the matching ERBench scoring subset."""
import argparse
import csv
import hashlib
import json
import shutil
from pathlib import Path

import numpy as np

from external import matrix


def dyadic(values):
    if not np.all(np.isfinite(values)) or not np.all(np.abs(values) <= 2**53):
        return False
    scaled = np.ldexp(values, 16)
    return np.all(scaled == np.rint(scaled))


def eligibility(x, y, multivariate=False):
    if not dyadic(y):
        return "inexact_target"
    if multivariate:
        count = sum(dyadic(col) and len(np.unique(col)) >= 2 for col in x[:, :16].T)
        return "eligible" if count >= 2 else "fewer_than_two_qualifying_coordinates"
    if not any(dyadic(col) and len(np.unique(col)) >= 3 for col in x[:, :16].T):
        return "no_qualifying_coordinate"
    return "eligible"


def select(train, output, multivariate=False):
    paths = sorted(train.glob("*.bin"))
    if not paths:
        raise ValueError("no anonymous matrices")
    output.mkdir(parents=True, exist_ok=False)
    chosen = output / "train"
    chosen.mkdir()
    with (output / "eligibility.tsv").open("x", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(["id", "train_sha256", "eligibility"])
        for path in paths:
            reason = eligibility(*matrix(path), multivariate)
            writer.writerow([path.stem, hashlib.sha256(path.read_bytes()).hexdigest(), reason])
            if reason == "eligible":
                shutil.copyfile(path, chosen / path.name)


def scoring(source, audit, output):
    manifest = json.loads((source / "manifest.json").read_text())
    with audit.open() as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    if len(rows) != len(manifest) or {r["id"] for r in rows} != manifest.keys():
        raise ValueError("eligibility audit must cover the entire prepared panel")
    selected = {}
    for row in rows:
        key = row["id"]
        if manifest[key]["train_sha256"] != row["train_sha256"]:
            raise ValueError("training digest mismatch")
        if row["eligibility"] == "eligible":
            selected[key] = manifest[key]
    output.mkdir(parents=True, exist_ok=False)
    for key in selected:
        shutil.copyfile(source / (key + ".bin"), output / (key + ".bin"))
    (output / "manifest.json").write_text(json.dumps(selected, sort_keys=True, indent=2) + "\n")
    with (output / "eligibility.tsv").open("x", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(["task","family","seed","id","train_sha256","eligibility"])
        for row in rows:
            meta = manifest[row["id"]]
            writer.writerow([meta["task"], meta["family"], meta["seed"], row["id"],
                             row["train_sha256"], row["eligibility"]])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    train_parser = commands.add_parser("train")
    train_parser.add_argument("train", type=Path)
    train_parser.add_argument("output", type=Path)
    train_parser.add_argument("--multivariate", action="store_true")
    score_parser = commands.add_parser("score")
    score_parser.add_argument("source_scoring", type=Path)
    score_parser.add_argument("audit", type=Path)
    score_parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.command == "train":
        select(args.train, args.output, args.multivariate)
    else:
        scoring(args.source_scoring, args.audit, args.output)
