#!/usr/bin/env python3
"""Frozen internal-only selection, followed by a separate external diagnostic join."""

import csv
import json
import math
import sys
import time
from collections import defaultdict
from pathlib import Path


def read(path):
    with path.open(newline="", encoding="utf-8") as source:
        return list(csv.DictReader(source, delimiter="\t"))


def write(path, rows):
    with path.open("w", newline="", encoding="utf-8") as target:
        writer = csv.DictWriter(target, fieldnames=list(rows[0]), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def worst(candidate):
    return max(float(candidate["interior_nmse"]), float(candidate["edge_nmse"]))


def tie(candidate):
    return int(candidate["complexity"]), candidate["expression"]


def internal_choices(directory):
    """This phase opens only internal candidate evidence, never external labels."""
    started = time.perf_counter()
    records = read(directory / "candidates.tsv")
    grouped = defaultdict(list)
    for candidate in records:
        grouped[candidate["set_id"]].append(candidate)
    choices = []
    for set_id, candidates in grouped.items():
        production = next(c for c in candidates if c["production"] == "true")
        raw = min(candidates, key=lambda c: (worst(c), *tie(c)))
        threshold = max(1e-15, 1.10 * worst(raw))
        selected = {
            "production": production,
            "parsimonious": next((c for c in candidates if c["parsimonious"] == "true"), production),
            "raw_worst": raw,
            "fold_mean": min(candidates, key=lambda c: (
                0.5 * (float(c["interior_nmse"]) + float(c["edge_nmse"])) * (1 + 0.01 * int(c["complexity"])), *tie(c))),
            "simple_10pct": min((c for c in candidates if worst(c) <= threshold), key=lambda c: (
                int(c["complexity"]), worst(c), c["expression"])),
        }
        for rule, candidate in selected.items():
            choices.append({"set_id": set_id, "rule": rule, "candidate_id": candidate["candidate_id"]})
    write(directory / "choices.tsv", choices)
    elapsed = (time.perf_counter() - started) * 1000
    return records, choices, elapsed


def external_worst(row):
    return max(float(row["interpolation_nmse"]), float(row["extrapolation_nmse"]))


def compare(a, b):
    if a == b or math.isfinite(a) and math.isfinite(b) and abs(a - b) <= 1e-12 + 1e-9 * max(abs(a), abs(b)):
        return "tie"
    return "win" if a < b else "loss"


def diagnose(directory, records, choices, elapsed):
    """All choices are already written before any external record is opened."""
    external = read(directory / "external.tsv")
    runs = {r["set_id"]: r for r in read(directory / "runs.tsv")}
    by_candidate = {(c["set_id"], c["candidate_id"]): c for c in records}
    scores = {(s["set_id"], s["candidate_id"]): s for s in external}
    oracle = defaultdict(lambda: math.inf)
    for score in external:
        oracle[score["set_id"]] = min(oracle[score["set_id"]], external_worst(score))
    results = []
    for choice in choices:
        key = choice["set_id"], choice["candidate_id"]
        score = scores[key]
        candidate = by_candidate[key]
        run = runs[choice["set_id"]]
        hit = external_worst(score) <= 1e-8
        results.append({**choice, "case": run["case"], "seed": run["seed"], "portfolio": run["portfolio"],
                        "allocation": run["allocation"], "selected_family": candidate["family"],
                        "selected_expression": candidate["expression"],
                        **{k: v for k, v in score.items() if k not in ("set_id", "candidate_id")},
                        "recovery": hit, "oracle_worst_nmse": oracle[choice["set_id"]],
                        "oracle_recovery": oracle[choice["set_id"]] <= 1e-8,
                        "selection_loss": not hit and oracle[choice["set_id"]] <= 1e-8})
    write(directory / "selection.tsv", results)
    production = {r["set_id"]: r for r in results if r["rule"] == "production"}
    selector_summary = {}
    for rule in sorted({r["rule"] for r in results}):
        subset = [r for r in results if r["rule"] == rule]
        counts = defaultdict(int)
        for row in subset:
            counts[compare(external_worst(row), external_worst(production[row["set_id"]]))] += 1
        selector_summary[rule] = {
            "recoveries": sum(r["recovery"] for r in subset),
            "selection_losses": sum(r["selection_loss"] for r in subset),
            "noise_false_recoveries": sum(r["case"] == "noise" and r["recovery"] for r in subset),
            "wins": counts["win"], "ties": counts["tie"], "losses": counts["loss"],
        }
    pairs = []
    by_arm = {(r["case"], r["seed"], r["portfolio"], r["allocation"]): r for r in production.values()}
    for row in production.values():
        if row["allocation"] != "FAIR":
            continue
        other = by_arm[row["case"], row["seed"], row["portfolio"], "SEQUENTIAL"]
        pairs.append({"case": row["case"], "seed": row["seed"], "portfolio": row["portfolio"],
                      "outcome": compare(external_worst(row), external_worst(other)),
                      "sequential_recovery": other["recovery"], "fair_recovery": row["recovery"],
                      "sequential_worst_nmse": external_worst(other), "fair_worst_nmse": external_worst(row)})
    write(directory / "pairs.tsv", pairs)
    with (directory / "summary.json").open("w", encoding="utf-8") as target:
        json.dump({"sets": len(runs), "candidate_records": len(records),
                   "selection_candidate_visits_upper_bound": 8 * len(records),
                   "selector_milliseconds": elapsed, "selector_summary": selector_summary,
                   "paired_outcomes": {portfolio: {outcome: sum(p["portfolio"] == portfolio and p["outcome"] == outcome for p in pairs)
                       for outcome in ("win", "tie", "loss")} for portfolio in sorted({p["portfolio"] for p in pairs})}},
                  target, indent=2, allow_nan=False)
        target.write("\n")


def main():
    if len(sys.argv) != 2:
        raise SystemExit("Usage: select.py OUTPUT_DIRECTORY")
    directory = Path(sys.argv[1])
    records, choices, elapsed = internal_choices(directory)
    diagnose(directory, records, choices, elapsed)


if __name__ == "__main__":
    main()
