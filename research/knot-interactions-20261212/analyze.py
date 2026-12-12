#!/usr/bin/env python3
"""Summarize paired tables without changing their scoring rules or observations."""
import csv
import json
import sys
from collections import Counter, defaultdict
from pathlib import Path


def read(path):
    with Path(path).open(encoding="utf-8", newline="") as handle:
        rows = list(csv.DictReader(handle, delimiter="\t"))
    assert len(rows) == 96
    keys = [(row["family"], row["seed"], row["noise"], row["arm"]) for row in rows]
    assert len(set(keys)) == len(keys)
    return rows


def maximum(row):
    return max(float(row["selected_inner"]), float(row["selected_outer"]))


def summarize(rows):
    families = defaultdict(lambda: defaultdict(Counter))
    totals = defaultdict(Counter)
    pairs = defaultdict(dict)
    for row in rows:
        arm = row["arm"]
        stats = Counter(selected=int(maximum(row) <= 1e-3),
                        available=int(float(row["oracle"]) <= 1e-3), cases=1,
                        nonfinite=int(row["nonfinite"]), common_nodes=int(row["common_nodes"]),
                        additive_work=int(row["additive_work"]), interaction_work=int(row["interaction_work"]),
                        additive_qr=int(row["additive_qr"]), interaction_qr=int(row["interaction_qr"]),
                        screened_products=int(row["screened_products"]), wall_nanos=int(row["wall_nanos"]))
        totals[arm].update(stats)
        families[row["family"]][arm].update(stats)
        pairs[(row["family"], row["seed"], row["noise"])][arm] = row
        assert int(row["additive_work"]) + int(row["interaction_work"]) <= 2_000_000
    wins, losses, improved, worse = [], [], [], []
    for key, pair in pairs.items():
        old, new = maximum(pair["additive"]), maximum(pair["additive_and_interactions"])
        if old > 1e-3 >= new:
            wins.append(key)
        if old <= 1e-3 < new:
            losses.append(key)
        if old - new > max(1e-5, .05 * old):
            improved.append(key)
        if new - old > max(1e-5, .05 * old):
            worse.append(key)
    return {"totals": totals, "families": families, "threshold_wins": wins, "threshold_losses": losses,
            "material_improvements": improved, "material_deteriorations": worse}


def main():
    rows = read(sys.argv[1])
    result = summarize(rows)
    if len(sys.argv) > 2:
        replay = read(sys.argv[2])
        differences = []
        for index, (first, second) in enumerate(zip(rows, replay, strict=True)):
            for name in first:
                if name != "wall_nanos" and first[name] != second[name]:
                    differences.append([index, name, first[name], second[name]])
        result["replay_differences"] = differences
        assert not differences
        result["non_time_fields_reproduced"] = len(rows) * (len(rows[0]) - 1)
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
