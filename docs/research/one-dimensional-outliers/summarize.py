#!/usr/bin/env python3
"""Validate complete paired results and summarize them without changing any fit."""

import argparse
import csv
import hashlib
import itertools
import json
import math
import statistics
from collections import defaultdict
from pathlib import Path

SCENARIOS = (
    "polynomial_exact", "polynomial_white", "polynomial_spikes", "boundary_spikes",
    "wave_spikes", "true_step", "true_peak", "unmodeled_peak", "constant_bias",
)
METHODS = (
    "least_squares", "huber_mad", "huber_auto", "hampel", "sobel_magnitude", "paired_sobel",
)


def summarize(source):
    with source.open(encoding="utf-8", newline="") as handle:
        rows = list(csv.DictReader(handle))
    expected = set(itertools.product(SCENARIOS, ("uniform", "jitter"), range(6101100, 6101112), METHODS))
    records = {}
    hashes = defaultdict(set)
    for row in rows:
        key = (row["scenario"], row["grid"], int(row["seed"]), row["method"])
        if key in records or key not in expected:
            raise ValueError(f"Unexpected or duplicate result: {key}")
        for field in ("rmse", "extended_rmse"):
            row[field] = float(row[field])
            if not math.isfinite(row[field]) or row[field] < 0:
                raise ValueError(f"Invalid error for {key}")
        for field in ("flagged", "detected_spikes", "false_flags", "total_spikes", "iterations"):
            row[field] = int(row[field])
            if row[field] < 0:
                raise ValueError(f"Negative count for {key}")
        if row["flagged"] != row["detected_spikes"] + row["false_flags"]:
            raise ValueError(f"Inconsistent detection counts for {key}")
        if row["detected_spikes"] > row["total_spikes"]:
            raise ValueError(f"More detections than supplied spikes for {key}")
        expected_spikes = 2 if key[0] == "boundary_spikes" else 6 if key[0] in ("polynomial_spikes", "wave_spikes") else 0
        if row["total_spikes"] != expected_spikes:
            raise ValueError(f"Unexpected supplied spike count for {key}")
        expected_status = "baseline" if key[3] == "least_squares" else (
            "unsupported_grid" if key[1] == "jitter" and key[3] in ("sobel_magnitude", "paired_sobel") else "applied")
        if row["status"] != expected_status:
            raise ValueError(f"Unexpected applicability status for {key}")
        hashes[key[:3]].add((row["input_sha256"], row["target_sha256"]))
        records[key] = row
    if set(records) != expected or any(len(values) != 1 for values in hashes.values()):
        raise ValueError("Missing results or nonpaired training data")
    for key, row in records.items():
        if row["status"] == "unsupported_grid":
            reference = records[(*key[:3], "least_squares")]
            if any(row[field] != reference[field] for field in ("rmse", "extended_rmse", "expression")):
                raise ValueError(f"An abstaining method changed the baseline result for {key}")
    aggregates = []
    comparisons = []
    for scenario, grid in itertools.product(SCENARIOS, ("uniform", "jitter")):
        for method in METHODS:
            selected = [records[(scenario, grid, seed, method)] for seed in range(6101100, 6101112)]
            aggregates.append({
                "scenario": scenario, "grid": grid, "method": method, "fits": len(selected),
                "median_rmse": statistics.median(row["rmse"] for row in selected),
                "median_extended_rmse": statistics.median(row["extended_rmse"] for row in selected),
                "flagged": sum(row["flagged"] for row in selected),
                "detected_spikes": sum(row["detected_spikes"] for row in selected),
                "false_flags": sum(row["false_flags"] for row in selected),
                "total_spikes": sum(row["total_spikes"] for row in selected),
                "status": sorted({row["status"] for row in selected}),
            })
            for baseline in ("least_squares", "huber_mad"):
                if method == baseline:
                    continue
                for metric in ("rmse", "extended_rmse"):
                    counts = dict(wins=0, ties=0, losses=0)
                    for seed in range(6101100, 6101112):
                        current = records[(scenario, grid, seed, method)][metric]
                        prior = records[(scenario, grid, seed, baseline)][metric]
                        tolerance = 1e-12 * max(1, abs(current), abs(prior))
                        category = "ties" if abs(current - prior) <= tolerance else "wins" if current < prior else "losses"
                        counts[category] += 1
                    comparisons.append(dict(scenario=scenario, grid=grid, method=method,
                                            baseline=baseline, metric=metric, **counts))
    return {
        "schema": "regelsuche-one-dimensional-outlier-study-v1",
        "results_sha256": hashlib.sha256(source.read_bytes()).hexdigest(),
        "datasets": len(hashes), "fits": len(records),
        "aggregation": "Scenario/grid medians over 12 seeded draws; no competition ranking",
        "aggregates": aggregates, "comparisons": comparisons,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("results", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    result = summarize(args.results)
    args.output.write_text(json.dumps(result, indent=2, allow_nan=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
