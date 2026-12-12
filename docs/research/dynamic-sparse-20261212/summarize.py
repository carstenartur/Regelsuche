"""Reproduce the frozen panel's descriptive summary without selecting a new policy."""

import csv
import json
from collections import defaultdict
from pathlib import Path


ROOT = Path(__file__).resolve().parent
with (ROOT / "results.tsv").open(encoding="utf-8", newline="") as source:
    rows = list(csv.DictReader(source, delimiter="\t"))
assert len(rows) == 252
arms = defaultdict(dict)
for row in rows:
    case = (row["family"], row["seed"], row["noise"])
    assert case not in arms[row["arm"]]
    arms[row["arm"]][case] = row
assert len(arms) == 7 and all(len(cases) == 36 for cases in arms.values())


def error(row):
    return max(float(row["interpolation_nmse"]), float(row["extrapolation_nmse"]))


summary = {"cases_per_arm": 36, "arms": {}, "comparisons": {}}
for name, cases in arms.items():
    values = list(cases.values())
    summary["arms"][name] = {
        "clean_numeric_recovery": sum(row["noise"] == "0.00" and error(row) <= 1e-10 for row in values),
        "noisy_1percent_nmse": sum(row["noise"] == "0.02" and error(row) <= .01 for row in values),
        "all_1percent_nmse": sum(error(row) <= .01 for row in values),
        "oracle_numeric_recovery": sum(float(row["oracle_nmse"]) <= 1e-10 for row in values),
        "oracle_1percent_nmse": sum(float(row["oracle_nmse"]) <= .01 for row in values),
        "fitting_nodes_sum": sum(int(row["fitting_nodes"]) for row in values),
        "generation_nodes_sum": sum(int(row["generation_nodes"]) for row in values),
        "linear_work_sum": sum(int(row["dictionary_linear_work"]) for row in values),
        "fitting_nodes_max": max(int(row["fitting_nodes"]) for row in values),
        "generation_nodes_max": max(int(row["generation_nodes"]) for row in values),
        "seconds_sum": sum(float(row["seconds"]) for row in values),
    }

for baseline, trial in [
    ("NATIVE", "DYNAMIC_DICTIONARY"),
    ("FIXED_DICTIONARY", "DYNAMIC_DICTIONARY"),
    ("BIDIRECTIONAL", "FAIR_BIDIRECTIONAL_DYNAMIC"),
    ("FAIR_BIDIRECTIONAL_DYNAMIC", "INTERACTIVE_BIDIRECTIONAL_DYNAMIC"),
    ("INTERACTIVE_BIDIRECTIONAL_DYNAMIC", "INTERACTIVE_DYNAMIC_BIDIRECTIONAL"),
]:
    outcomes = {"wins": [], "ties": [], "losses": []}
    for case, before in arms[baseline].items():
        after = arms[trial][case]
        old, new = max(1e-10, error(before)), max(1e-10, error(after))
        category = "wins" if new < .99 * old else "losses" if old < .99 * new else "ties"
        outcomes[category].append({"case": list(case), "baseline_nmse": error(before), "trial_nmse": error(after)})
    summary["comparisons"][baseline + " -> " + trial] = outcomes

(ROOT / "summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
print("arm\tclean_exact/18\tall_1percent/36\tnoisy_1percent/18\tfit_nodes\tgeneration_nodes\tlinear_work\tseconds")
for name, result in summary["arms"].items():
    print(name, result["clean_numeric_recovery"], result["all_1percent_nmse"], result["noisy_1percent_nmse"],
          result["fitting_nodes_sum"], result["generation_nodes_sum"], result["linear_work_sum"],
          f'{result["seconds_sum"]:.3f}', sep="\t")
for name, outcomes in summary["comparisons"].items():
    print(name, "/".join(str(len(outcomes[key])) for key in ("wins", "ties", "losses")))

with (ROOT / "diagnosis.tsv").open(encoding="utf-8", newline="") as source:
    diagnosis = list(csv.DictReader(source, delimiter="\t"))
assert len(diagnosis) == 72
diagnostic_summary = {}
for growth in ("0", "2"):
    cases = [row for row in diagnosis if row["growth_rounds"] == growth]
    arm = "FIXED_DICTIONARY" if growth == "0" else "DYNAMIC_DICTIONARY"
    for row in cases:
        reference = arms[arm][(row["family"], row["seed"], row["noise"])]
        assert row["selected_formula"] == reference["formula"]
        assert float(row["selected_nmse"]) == error(reference)
    result = {column + "_sum": sum(int(row[column]) for row in cases) for column in
              ("proposals", "common_fit_attempts", "common_fit_models", "retained_provider_models")}
    for column in ("raw_best_nmse", "fit_best_nmse", "retained_best_nmse", "all_retained_best_nmse", "selected_nmse"):
        result[column] = {"numeric_recovery": sum(float(row[column]) <= 1e-10 for row in cases),
                          "one_percent": sum(float(row[column]) <= .01 for row in cases)}
    diagnostic_summary[arm] = result
(ROOT / "diagnosis-summary.json").write_text(json.dumps(diagnostic_summary, indent=2) + "\n", encoding="utf-8")
print("Diagnosis exactly reproduced all 72 frozen selections and external errors.")
