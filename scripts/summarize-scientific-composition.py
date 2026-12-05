#!/usr/bin/env python3
"""Summarize the four predeclared model choices and the reserved Transform families."""
import argparse
import csv
import hashlib
from collections import defaultdict
from pathlib import Path

VARIANTS = ("bisher", "zerlegt", "relativ", "kombiniert")
SEEDS = (41871, 121, 2025, 777)
TRANSFORM = "lsr_transform_"


def family(task):
    return task.removeprefix(TRANSFORM).rsplit("_", 2)[0]


def read_draw(directory):
    scores = defaultdict(lambda: defaultdict(dict))
    with (directory / "scores.tsv").open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            task, variant, split = row["task"], row["variant"], row["split"]
            passed = row["pass10"]
            if variant not in VARIANTS or split in scores[task][variant] or passed not in ("0", "1"):
                raise ValueError(f"Invalid or duplicate score for {task}/{variant}/{split}")
            scores[task][variant][split] = passed == "1"
    decisions = {}
    for task, choices in scores.items():
        expected = {"ID"} if task.startswith(TRANSFORM) else {"ID", "OOD"}
        if any(set(splits) != expected for splits in choices.values()):
            raise ValueError(f"Unexpected splits for {task}")
        decisions[task] = {variant: all(parts.values()) for variant, parts in choices.items()}
    if len(decisions) != 240 or any(set(v) != set(VARIANTS) for v in decisions.values()):
        raise ValueError(f"Incomplete draw in {directory}")
    return decisions


def groups(tasks):
    transform = {t for t in tasks if t.startswith(TRANSFORM)}
    families = {family(t) for t in transform}
    ordered = sorted(families, key=lambda name: hashlib.sha256(name.encode("utf-8")).digest())
    reserved = set(ordered[::4])
    panel = {t for t in transform if family(t) in reserved}
    if (len(transform), len(families), len(reserved), len(panel)) != (111, 56, 14, 33):
        raise ValueError("Unexpected Transform release/family grouping")
    return {"gesamt": set(tasks), "Transform": transform, "Synth": set(tasks) - transform, "Transform-14": panel}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="Directory for summary.tsv and changes.tsv")
    parser.add_argument("draws", nargs=4, type=Path, help="SDK output directories for seeds 41871, 121, 2025, 777")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output / "summary.tsv").open("w", newline="", encoding="utf-8") as summary, \
            (args.output / "changes.tsv").open("w", newline="", encoding="utf-8") as changes:
        write_summary = csv.writer(summary, delimiter="\t", lineterminator="\n").writerow
        write_change = csv.writer(changes, delimiter="\t", lineterminator="\n").writerow
        write_summary(("seed", "group", "tasks", "variant", "solved", "gains", "losses"))
        write_change(("seed", "task", "reserved_transform_family", *VARIANTS))
        for seed, directory in zip(SEEDS, args.draws):
            decisions = read_draw(directory)
            partitions = groups(decisions)
            for group, tasks in partitions.items():
                previous = {t for t in tasks if decisions[t]["bisher"]}
                for variant in VARIANTS:
                    current = {t for t in tasks if decisions[t][variant]}
                    write_summary((seed, group, len(tasks), variant, len(current),
                                   len(current - previous), len(previous - current)))
            for task in sorted(decisions):
                outcomes = [int(decisions[task][v]) for v in VARIANTS]
                if min(outcomes) != max(outcomes):
                    write_change((seed, task, int(task in partitions["Transform-14"]), *outcomes))


if __name__ == "__main__":
    main()
