#!/usr/bin/env python3
"""Summarize every row of the frozen development panel; no fitting or selection changes."""

import csv
import json
import statistics
import sys
from collections import Counter
from pathlib import Path


def summarize(path):
    with path.open(newline="", encoding="utf-8") as source:
        rows = list(csv.DictReader(source))
    selected = [row for row in rows if row["selected"] == "true"]
    summary = {
        "rows": len(rows),
        "cases": len({(r["family"], r["seed"], r["noise"]) for r in rows}),
        "candidate_statuses": dict(Counter(r["status"] for r in rows)),
        "selection": "Measured validation RMSE; clean output is analysis only.",
        "family_medians": [],
    }
    for family in dict.fromkeys(r["family"] for r in rows):
        for noise in ("0.0", "0.02"):
            data = [r for r in selected if r["family"] == family and r["noise"] == noise]
            item = {"family": family, "noise": float(noise), "cases": 4}
            for method in ("feedback", "stable_initial", "stable_best"):
                values = [float(r["validation_rmse"]) for r in data if r["method"] == method]
                item[method] = statistics.median(values) if values else None
            summary["family_medians"].append(item)
    summary["noisy_clean_error_ablations"] = {}
    for selected_only in (False, True):
        label = "selected_basis" if selected_only else "all_bases"
        summary["noisy_clean_error_ablations"][label] = {}
        for comparison in ("initial", "last2", "zero"):
            pairs = []
            for row in rows:
                if row["method"] != "stable_best" or row["initialization"] != "history" or row["noise"] != "0.02":
                    continue
                if selected_only and row["selected"] != "true":
                    continue
                other = next(r for r in rows
                             if all(row[k] == r[k] for k in ("family", "seed", "noise", "candidate"))
                             and r["method"] == ("stable_initial" if comparison == "initial" else "stable_best")
                             and r["initialization"] == ("history" if comparison == "initial" else comparison))
                pairs.append((float(row["clean_rmse"]), float(other["clean_rmse"])))
            summary["noisy_clean_error_ablations"][label][comparison] = {
                "pairs": len(pairs), "improved": sum(a < b for a, b in pairs),
                "worse": sum(a > b for a, b in pairs), "equal": sum(a == b for a, b in pairs),
                "median_ratio": statistics.median(a / b for a, b in pairs),
            }
    fits = [r for r in rows if r["method"] == "stable_best" and r["initialization"] == "history"]
    summary["new_fits"] = len(fits)
    summary["fit_statuses"] = dict(Counter(r["status"] for r in fits))
    summary["per_case_new_fit_work"] = {
        key: sorted({sum(int(r[key]) for r in fits if (r["family"], r["seed"], r["noise"]) == case)
                     for case in {(r["family"], r["seed"], r["noise"]) for r in fits}})
        for key in ("fit_denominator_evaluations", "fit_qr_solves", "fit_reserved_work")
    }
    return summary


if __name__ == "__main__":
    result = summarize(Path(sys.argv[1]))
    print(json.dumps(result, indent=2, allow_nan=False))
