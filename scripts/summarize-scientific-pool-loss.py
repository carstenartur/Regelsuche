#!/usr/bin/env python3
"""Summarize external minimax error of frozen scientific candidates on repeated training draws."""
import argparse
import csv
from collections import defaultdict
from pathlib import Path


def read_rows(file):
    with file.open(encoding="utf-8", newline="") as source:
        return list(csv.DictReader(source, delimiter="\t"))


def key(row):
    return row["draw"], row["task"], row["width"], row["outer"]


def write_rows(file, headings, rows):
    with file.open("w", encoding="utf-8", newline="") as out:
        writer = csv.writer(out, delimiter="\t", lineterminator="\n")
        writer.writerow(headings)
        writer.writerows(rows)


def groups(rows):
    by_domain = defaultdict(list)
    for row in rows:
        by_domain[row["subset"]].append(row)
    return {"all": rows, "synth": [r for r in rows if r["pool_ood"] != "NA"], **dict(sorted(by_domain.items()))}


def summary(rows):
    outer = [r for r in rows if r["pool_ood"] != "NA"]
    misses = [float(r["pool_joint"]) for r in rows if r["pool"] == "0"]
    return (len(rows), sum(int(r["standard"]) for r in rows), sum(int(r["relative"]) for r in rows),
            sum(float(r["pool_id"]) <= .1 for r in rows), len(outer),
            sum(float(r["pool_ood"]) <= .1 for r in outer) if outer else "NA",
            len(rows) - len(misses),
            sum(r["pool"] == "0" and max(float(r["pool_id"]), float(r["pool_ood"])) <= .1 for r in outer),
            sum(x <= .2 for x in misses), sum(.2 < x <= .5 for x in misses),
            sum(.5 < x <= 1 for x in misses), sum(x > 1 for x in misses))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run", type=Path, help="directory containing tasks.tsv and pool-loss.tsv")
    parser.add_argument("output", type=Path)
    parser.add_argument("--main-draw", default="41871", help="prepared directory name for case-level error")
    args = parser.parse_args()
    decisions = read_rows(args.run / "tasks.tsv")
    decision_map = {key(r): r for r in decisions}
    rows = read_rows(args.run / "pool-loss.tsv")
    diagnostic_keys = {key(r) for r in rows}
    if (not rows or len(diagnostic_keys) != len(rows) or len(decision_map) != len(decisions)
            or decision_map.keys() != diagnostic_keys):
        raise ValueError("duplicate or inconsistent task, draw and variant keys")
    draws = list(dict.fromkeys(r["draw"] for r in rows))
    by_trial = defaultdict(list)
    by_task = defaultdict(list)
    for row in rows:
        matched = decision_map[key(row)]
        if row["subset"] != matched["subset"] or row["candidates"] != matched["candidate_count"]:
            raise ValueError(f"mismatched candidate pool at {key(row)}")
        row.update({k: matched[k] for k in ("standard", "relative", "pool")})
        by_trial[row["draw"], row["width"], row["outer"]].append(row)
        by_task[row["task"], row["width"], row["outer"]].append(row)
    if args.main_draw not in draws or any(len(group) != len(draws) for group in by_task.values()):
        raise ValueError("inconsistent draws")
    args.output.mkdir(parents=True, exist_ok=True)
    summaries = [(*trial, name, *summary(domain))
                 for trial, batch in by_trial.items() for name, domain in groups(batch).items()]
    write_rows(args.output / "pool-loss-summary.tsv",
               ("draw", "width", "outer", "group", "tasks", "standard", "relative", "pool10_id", "ood_tasks",
                "pool10_ood", "pool10_joint", "pass_separately_only", "miss_upto20", "miss_20to50",
                "miss_50to100", "miss_above100"), summaries)
    cases = []
    for (task, width, outer), group in sorted(by_task.items()):
        main_row, = (r for r in group if r["draw"] == args.main_draw)
        cases.append((task, width, outer, len(group), sum(int(r["relative"]) for r in group),
                      sum(int(r["pool"]) for r in group), args.main_draw, main_row["relative"],
                      main_row["pool"], main_row["pool_joint"]))
    write_rows(args.output / "pool-loss-cases.tsv",
               ("task", "width", "outer", "draws", "relative_pass_draws", "pool_pass_draws", "main_draw",
                "main_relative", "main_pool", "main_min_max_relative_error"), cases)


if __name__ == "__main__":
    main()
