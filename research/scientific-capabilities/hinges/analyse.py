#!/usr/bin/env python3
"""Summarize every paired row and verify replay; Python standard library only."""
import csv
import hashlib
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent


def read(name):
    with (HERE / name).open(encoding="utf-8", newline="") as handle:
        return list(csv.DictReader(handle, delimiter="\t"))


def error(row):
    return max(float(row["selected_inner"]), float(row["selected_outer"]))


def summarize(first, second):
    if len(first) != len(second):
        raise ValueError("different replay row counts")
    fields = [name for name in first[0] if name != "wall_nanos"]
    differences = [(index, key) for index, (left, right) in enumerate(zip(first, second))
                   for key in fields if left[key] != right[key]]
    if differences:
        raise ValueError(f"non-time replay differs: {differences[:10]}")
    result = {"rows": len(first), "non_time_cells": len(first) * len(fields),
              "replay_equal": True, "families": {}, "arms": {}}
    for family in dict.fromkeys(row["family"] for row in first):
        result["families"][family] = {}
        for arm in ("broad", "additive_knots"):
            rows = [r for r in first if r["family"] == family and r["arm"] == arm]
            result["families"][family][arm] = {
                "draws": len(rows), "selected": sum(error(r) <= .001 for r in rows),
                "available": sum(float(r["oracle"]) <= .001 for r in rows)}
    for arm in ("broad", "additive_knots"):
        rows = [r for r in first if r["arm"] == arm]
        result["arms"][arm] = {"selected": sum(error(r) <= .001 for r in rows),
            "available": sum(float(r["oracle"]) <= .001 for r in rows),
            "wall_seconds": sum(int(r["wall_nanos"]) for r in rows) / 1e9,
            "replay_wall_seconds": sum(int(r["wall_nanos"]) for r in second if r["arm"] == arm) / 1e9,
            "common_nodes": sum(int(r["common_nodes"]) for r in rows),
            "preprocessing_work": sum(int(r["preprocessing_work"]) for r in rows),
            "qr_fits": sum(int(r["qr_fits"]) for r in rows),
            "nonfinite_selected_predictions": sum(int(r["nonfinite"]) for r in rows)}
    pairs = {}
    for row in first:
        pairs.setdefault((row["family"], row["seed"], row["noise"]), {})[row["arm"]] = row
    wins = losses = material_wins = material_losses = 0
    for pair in pairs.values():
        before, after = error(pair["broad"]), error(pair["additive_knots"])
        wins += before > .001 >= after
        losses += after > .001 >= before
        material_wins += before - after > max(.05 * before, 1e-5)
        material_losses += after - before > max(.05 * after, 1e-5)
    result["pairs"] = {"recovery_wins": wins, "recovery_losses": losses,
                       "material_wins": material_wins, "material_losses": material_losses}
    return result


if __name__ == "__main__":
    summary = summarize(read("confirmation-a.tsv"), read("confirmation-b.tsv"))
    summary["sha256"] = {name: hashlib.sha256((HERE / name).read_bytes()).hexdigest()
                         for name in ("development.tsv", "confirmation-a.tsv", "confirmation-b.tsv")}
    (HERE / "summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
    print(json.dumps({key: value for key, value in summary.items() if key != "families"}, indent=2))
