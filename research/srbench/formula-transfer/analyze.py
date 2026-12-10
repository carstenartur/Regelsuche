"""Summarize every historical-transfer fit, keeping failures and reused evidence explicit."""
import argparse
import csv
import json
from collections import Counter
from pathlib import Path
from statistics import median

TOLERANCE = 1e-9


def read(path):
    return [json.loads(line) for line in path.read_text().splitlines()]


def paired(rows, candidate, baseline):
    candidates = {(r["dataset"], r["seed"]): r for r in rows if r["method"] == candidate}
    references = {(r["dataset"], r["seed"]): r for r in rows if r["method"] == baseline}
    if candidates.keys() != references.keys() or len(candidates) != 12:
        raise ValueError("unpaired comparison")
    outcomes = Counter()
    for key in candidates:
        a, b = candidates[key], references[key]
        if a["status"] != "ok" or b["status"] != "ok":
            outcomes["invalid_pair"] += 1
            continue
        delta = a["r2"] - b["r2"]
        outcomes["win" if delta > TOLERANCE else "loss" if delta < -TOLERANCE else "tie"] += 1
    return dict(outcomes)


def selected_identity(rows):
    groups = {}
    for row in rows:
        groups.setdefault((row["dataset"], row["seed"]), {})[row["method"]] = row
    arms = [profile + "/cv_regularized" for profile in ("shared", "translated", "recovered")]
    return {field: sum(len({json.dumps(group[arm][field], sort_keys=True) for arm in arms}) == 1
                       for group in groups.values()) for field in ("formula", "prediction", "cv_mse")}


def main(args):
    manifest = json.loads((args.results / "manifest.json").read_text())
    runs = read(args.results / "runs.jsonl")
    expected = {(name, seed, method) for name in manifest["sha256"] for seed in manifest["seeds"] for method in manifest["methods"]}
    keys = [(r["dataset"], r["seed"], r["method"]) for r in runs]
    if len(keys) != 48 or len(set(keys)) != 48 or set(keys) != expected:
        raise ValueError("incomplete or duplicated primary runs")
    reused = read(args.results / "reused-pysr.jsonl")
    old = read(args.archive / "runs.jsonl")
    old_control = {(r["dataset"], r["seed"]): r for r in old if r["method"] == "robust/cv_regularized"}
    reproduction = []
    for row in runs:
        if row["method"] != "robust/cv_regularized":
            continue
        reference = old_control[row["dataset"], row["seed"]]
        same = row["status"] == reference["status"]
        result = dict(dataset=row["dataset"], seed=row["seed"], status_reproduced=same)
        if same and row["status"] == "ok":
            result.update(r2_delta=row["r2"] - reference["r2"], mae_delta=row["mae"] - reference["mae"],
                          winner_reproduced=row["cv_winner"] == reference["cv_winner"],
                          max_prediction_delta=max(abs(a - b) for a, b in zip(row["prediction"], reference["prediction"], strict=True)))
        reproduction.append(result)
    summaries = {}
    for method in [*manifest["methods"], "pysr"]:
        rows = [r for r in runs + reused if r["method"] == method]
        valid = [r for r in rows if r["status"] == "ok"]
        summary = dict(statuses=dict(Counter(r["status"] for r in rows)),
                       median_r2=median(r["r2"] for r in valid) if valid else None,
                       median_mae=median(r["mae"] for r in valid) if valid else None)
        if method != "pysr":
            summary.update(total_wall_seconds=sum(r["wall_s"] for r in rows),
                           median_wall_seconds=median(r["wall_s"] for r in rows),
                           selection_counts=dict(Counter(r["cv_winner"] for r in valid)))
        else:
            summary["reused_historical_predictions"] = True
        summary["datasets"] = {name: dict(valid=sum(r["dataset"] == name for r in valid),
                                         median_r2=median(r["r2"] for r in valid if r["dataset"] == name),
                                         median_mae=median(r["mae"] for r in valid if r["dataset"] == name))
                               for name in manifest["sha256"] if any(r["dataset"] == name for r in valid)}
        summaries[method] = summary
    comparisons = [("translated/cv_regularized", "shared/cv_regularized"),
                   ("recovered/cv_regularized", "translated/cv_regularized"),
                   ("recovered/cv_regularized", "shared/cv_regularized"),
                   ("shared/cv_regularized", "robust/cv_regularized"),
                   ("recovered/cv_regularized", "robust/cv_regularized"),
                   ("recovered/cv_regularized", "pysr")]
    valid_pysr = {(row["dataset"], row["seed"]): row for row in reused if row["status"] == "ok"}
    matched = [row for row in runs if row["method"] == "recovered/cv_regularized"
               and row["status"] == "ok" and (row["dataset"], row["seed"]) in valid_pysr]
    summary = dict(methods=summaries, comparisons={a + " versus " + b: paired(runs + reused, a, b) for a, b in comparisons},
                   historical_control_reproduction=reproduction,
                   shared_translated_recovered_identical_splits=selected_identity(runs),
                   budget=dict(primary_fits=len(runs), per_fit_cap_seconds=manifest["budget_s"],
                               summed_wall_seconds=sum(row["wall_s"] for row in runs),
                               maximum_wall_seconds=max(row["wall_s"] for row in runs)),
                   paired_valid_pysr=dict(count=len(matched),
                       recovered_median_r2=median(row["r2"] for row in matched),
                       reused_pysr_median_r2=median(valid_pysr[row["dataset"], row["seed"]]["r2"] for row in matched),
                       recovered_median_mae=median(row["mae"] for row in matched),
                       reused_pysr_median_mae=median(valid_pysr[row["dataset"], row["seed"]]["mae"] for row in matched)))
    (args.results / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    columns = ["dataset", "seed", "method", "status", "r2", "mae", "cv_winner", "family", "rank", "candidates", "fit_s", "wall_s"]
    with (args.results / "decisions.csv").open("w", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=columns, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(runs)
    print(json.dumps({"comparisons": summary["comparisons"], "methods": {key: {k: v for k, v in value.items() if k != "datasets"}
                      for key, value in summaries.items()}}, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("results", type=Path)
    parser.add_argument("archive", type=Path)
    main(parser.parse_args())
