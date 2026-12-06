#!/usr/bin/env python3
"""Reduce the four frozen public-SDK score files to paired counts and casewise decision masks."""
import argparse
import csv
from pathlib import Path


DRAWS = ("41871", "121", "2025", "777")
POLICIES = ("standard", "relative")


def read(path):
    with path.open(encoding="utf-8", newline="") as file:
        return list(csv.DictReader(file, delimiter="\t"))


def write(path, header, rows):
    with path.open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t", lineterminator="\n")
        writer.writerow(header)
        writer.writerows(rows)


def decisions(manifest, scores):
    parts = {}
    for row in scores:
        key = row["task"], row["variant"], row["partition"]
        if key in parts or row["pass10"] not in ("0", "1"):
            raise ValueError(f"duplicate or invalid score at {key}")
        parts[key] = int(row["pass10"])
    results = {}
    for task in manifest:
        splits = ["id", "ood"] if task["ood"] == "1" else ["id"]
        for policy in POLICIES:
            key = task["task"], policy
            results[key] = min(parts.pop((*key, split)) for split in splits)
    if parts:
        raise ValueError("unexpected tasks or partitions in the benchmark")
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("previous", type=Path, help="published coupled/benchmark.tsv")
    parser.add_argument("out", type=Path)
    parser.add_argument("scores", nargs=4, type=Path, help="41871, 121, 2025, 777 in that order")
    args = parser.parse_args()
    tasks = read(args.manifest)
    if len({r["task"] for r in tasks}) != 240 or len(tasks) != 240:
        raise ValueError("expected the pinned 240-task release")
    old = {(r["draw"], r["subset"], r["policy"]): int(r["extended"]) for r in read(args.previous)}
    trials = {draw: decisions(tasks, read(path)) for draw, path in zip(DRAWS, args.scores, strict=True)}
    args.out.mkdir(parents=True, exist_ok=True)
    summary = []
    for draw, results in trials.items():
        for subset in ["all", *sorted({r["subset"] for r in tasks})]:
            group = [r["task"] for r in tasks if subset == "all" or r["subset"] == subset]
            for policy in POLICIES:
                new = sum(results[task, policy] for task in group)
                summary.append([draw, subset, policy, len(group), old[draw, subset, policy], new])
    write(args.out / "four-draws.tsv", ["draw", "subset", "selection", "tasks", "published", "joint"], summary)
    cases = [[r["task"], r["subset"],
              *("".join(str(trials[draw][r["task"], p]) for draw in DRAWS) for p in POLICIES)] for r in tasks]
    write(args.out / "decisions.tsv", ["task", "subset", "standard", "relative"], cases)


if __name__ == "__main__":
    main()
