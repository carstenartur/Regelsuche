"""Summarize every prospective beam row, preserving intermediate losses and selected-model ties."""

import csv
import json
import math
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent
with (ROOT / "results.tsv").open(encoding="utf-8", newline="") as source:
    rows = list(csv.DictReader(source, delimiter="\t"))
assert len(rows) == 192
arms = defaultdict(dict)
for row in rows:
    key = tuple(row[name] for name in ("family", "seed", "noise", "growth_rounds"))
    assert key not in arms[row["arm"]]
    arms[row["arm"]][key] = row
assert len(arms) == 4 and all(len(cases) == 48 for cases in arms.values())
metrics = ("raw_best_nmse", "fit_best_nmse", "provider_best_nmse", "all_best_nmse", "selected_nmse")
summary = {"cases_per_arm": 48, "arms": {}, "comparisons": {}}
for arm, cases in arms.items():
    values = list(cases.values())
    result = {}
    for metric in metrics:
        result[metric] = {
            "numeric_recovery": sum(float(row[metric]) <= 1e-10 for row in values),
            "one_percent": sum(float(row[metric]) <= .01 for row in values),
        }
    for growth in ("0", "2"):
        subset = [row for row in values if row["growth_rounds"] == growth]
        result["growth_" + growth] = {metric: {
            "numeric_recovery": sum(float(row[metric]) <= 1e-10 for row in subset),
            "one_percent": sum(float(row[metric]) <= .01 for row in subset),
        } for metric in metrics}
    for field in ("fitting_nodes", "generation_nodes", "linear_work", "qr_fits"):
        result[field + "_sum"] = sum(int(row[field]) for row in values)
        result[field + "_max"] = max(int(row[field]) for row in values)
    result["seconds_sum"] = sum(float(row["seconds"]) for row in values)
    summary["arms"][arm] = result

for baseline, trial in (("GREEDY", "MARGINAL_QR"), ("GREEDY", "BEAM"), ("MARGINAL_QR", "BEAM")):
    comparison = {}
    for metric in ("raw_best_nmse", "provider_best_nmse", "selected_nmse"):
        outcomes = {"wins": [], "ties": [], "losses": []}
        for key, before in arms[baseline].items():
            after = arms[trial][key]
            old, new = float(before[metric]), float(after[metric])
            a, b = max(1e-10, old), max(1e-10, new)
            category = "wins" if b < .99 * a else "losses" if a < .99 * b else "ties"
            outcomes[category].append({"case": list(key),
                                       "before": old if math.isfinite(old) else "Infinity",
                                       "after": new if math.isfinite(new) else "Infinity"})
        comparison[metric] = outcomes
    summary["comparisons"][baseline + " -> " + trial] = comparison
(ROOT / "summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
for arm, result in summary["arms"].items():
    print(arm, *[result[metric] for metric in metrics])
for name, comparison in summary["comparisons"].items():
    for metric, outcomes in comparison.items():
        print(name, metric, "/".join(str(len(outcomes[key])) for key in ("wins", "ties", "losses")))
