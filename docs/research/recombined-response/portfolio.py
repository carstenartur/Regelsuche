"""Audit ranked fitting-fold candidates only after both fit processes finish."""
import argparse
import csv
import gzip
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts" / "erbench"))
from external import matrix
from score import strict_extrapolation


def read_tsv(path):
    with path.open() as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def audit(scoring, work):
    manifest = json.loads((scoring / "manifest.json").read_text())
    with gzip.open(work / "candidates.tsv.gz", "xt") as full, (work / "availability.tsv").open("x") as summary:
        archive = csv.writer(full, delimiter="\t", lineterminator="\n")
        archive.writerow(["id", "train_sha256", "arm", "rank", "family", "selected", "strict", "expression"])
        short = csv.writer(summary, delimiter="\t", lineterminator="\n")
        short.writerow(["id", "arm", "fit_status", "candidates", "passing", "new_candidates",
                        "passing_new", "selected_new", "selected_pass", "unscorable"])
        for arm in ("joint", "recombined"):
            fits = read_tsv(work / (arm + ".tsv"))
            if len(fits) != len(manifest) or {row["id"] for row in fits} != manifest.keys():
                raise ValueError("incomplete or duplicate fits")
            for row in fits:
                key = row["id"]
                if row["train_sha256"] != manifest[key]["train_sha256"]:
                    raise ValueError("training hash mismatch")
                ranked = read_tsv(work / (arm + "-portfolio") / (key + ".bin.tsv")) if row["status"] == "ok" else []
                x, y = matrix(scoring / (key + ".bin"))
                cache = {}
                passing = new = passing_new = selected_new = selected_pass = unscorable = 0
                for rank, candidate in enumerate(ranked, 1):
                    expr = candidate["expression"]
                    if expr not in cache:
                        try:
                            cache[expr] = int(strict_extrapolation(expr, x, y))
                        except (ArithmeticError, KeyError, TypeError, ValueError, SyntaxError):
                            cache[expr] = "invalid"
                    result = cache[expr]
                    passed = result == 1
                    added = candidate["family"] == "recombined_response"
                    selected = expr == row["expression"]
                    passing += passed
                    new += added
                    passing_new += passed and added
                    selected_new |= selected and added
                    selected_pass |= selected and passed
                    unscorable += result == "invalid"
                    archive.writerow([key, row["train_sha256"], arm, rank, candidate["family"],
                                      int(selected), result, expr])
                short.writerow([key, arm, row["status"], len(ranked), passing, new, passing_new,
                                int(selected_new), int(selected_pass), unscorable])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scoring", type=Path)
    parser.add_argument("work", type=Path)
    args = parser.parse_args()
    audit(args.scoring, args.work)
