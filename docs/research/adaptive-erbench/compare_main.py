"""Check that observational diagnostics preserve actual-main fixed-profile decisions."""
import argparse
import csv
import gzip
import json
from pathlib import Path

from study import read_table, sha, verify, write_json


def compare(baseline, work):
    frozen = json.loads((baseline / "frozen.json").read_text())
    if frozen["revision"] != "60b093012bc27fbe1589c55eb1501ed5a52a4bd1":
        raise ValueError("unexpected actual-main baseline")
    for name, digest in frozen["files"].items():
        if sha(baseline / name) != digest:
            raise ValueError("actual-main baseline evidence changed")
    plan, ids, fitted = verify(work)
    if plan["panel"] != "regression" or ids != frozen["ids"]:
        raise ValueError("expected the same complete 448-draw regression panel")
    results = {}
    for arm in ("joint", "shared"):
        original = {r["id"]: r for r in read_table(baseline / (arm + ".tsv"))}
        changed_choices, changed_portfolios, missing = [], [], []
        compared_entries = 0
        for key in ids:
            before, after = original[key], fitted[arm][key]
            if before["train_sha256"] != after["train_sha256"]:
                raise ValueError("wrong training association")
            if (before["status"], before["expression"]) != (after["status"], after["expression"]):
                changed_choices.append(key)
            if before["status"] != "ok" or after["status"] != "ok":
                missing.append(key)
                continue
            old = read_table(baseline / (arm + "-portfolio") / (key + ".bin.tsv"))
            with gzip.open(work / arm / "portfolio" / (key + ".tsv.gz"), "rt", newline="") as stream:
                new = list(csv.DictReader(stream, delimiter="\t"))
            signature = lambda rows: [(r["family"], r["expression"]) for r in rows]
            if signature(old) != signature(new):
                changed_portfolios.append(key)
            compared_entries += len(old)
        results[arm] = dict(draws=len(ids), original_ranked_entries=compared_entries,
                            changed_choices=changed_choices, changed_ordered_portfolios=changed_portfolios,
                            incomplete_fits=missing)
    fit_freeze = json.loads((work / "frozen.json").read_text())
    report = dict(arms=results, baseline_revision=frozen["revision"],
                  baseline_freeze_sha256=sha(baseline / "frozen.json"),
                  fit_freeze_sha256=sha(work / "frozen.json"),
                  source_freeze_sha256=fit_freeze["source_freeze_sha256"])
    write_json(work / "main-equivalence.json", report)
    print(json.dumps(report, indent=2))
    if any(v[k] for v in results.values() for k in ("changed_choices", "changed_ordered_portfolios", "incomplete_fits")):
        raise ValueError("actual-main equivalence failed; investigate before final holdout")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("work", type=Path)
    args = parser.parse_args()
    compare(args.baseline, args.work)
