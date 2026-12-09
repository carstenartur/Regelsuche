"""Recompute every score and paired comparison from the saved predictions and pinned inputs."""
import argparse
import collections
import itertools
import json
import math
import os
from pathlib import Path
from statistics import median

import pandas as pd

from compare import BASELINE, BUDGET, CAVA, CONFIRM, DATA, FRESH, METHODS, PRIMARY, SEEDS, SOURCES, VINEYARD, score, source
from repeats import CV, PROTOCOLS, STABLE, STRESS, split_input

EPS = 1e-9


def check(condition, message):
    if not condition:
        raise ValueError(message)


def check_cv(row, train_y):
    """Check the fold coverage and selection decision independently of the test scores."""
    scores, chosen = row["cv_mse"], row["cv_winner"]
    order = ("linear", "bounded", "parsimonious", "best", "relative")
    if row["method"].endswith("/cv_symbolic"):
        order = order[1:]
    check(row["cv_predictions"] == 2 * len(train_y), "Incomplete CV predictions")
    check(chosen in scores and scores.keys() <= set(order)
          and all(math.isfinite(e) and e >= 0 for e in scores.values()), "Invalid CV scores")
    rejected = row.get("cv_rejected", [])
    if row["method"] == STABLE:
        check("cv_rejected" in row and isinstance(rejected, list) and rejected == sorted(set(rejected))
              and set(rejected) <= scores.keys() and chosen not in rejected, "Invalid stability rejections")
    else:
        check("cv_rejected" not in row, "Unexpected stability rejections")
    floor = 32 * math.ulp(max(abs(value) for value in train_y))
    winner = min((m for m in order if m in scores and m not in rejected), key=lambda m: max(floor, math.sqrt(scores[m])))
    check(chosen == winner, "Winner inconsistent with CV losses")
    if chosen == "linear":
        check(row["rank"] == row["candidates"] == 0 and row["family"] == "linear", "Invalid OLS rank")
    else:
        check(1 <= row["rank"] <= row["candidates"], "Invalid symbolic rank")


def validate(output, cache):
    spec = json.loads((output / "manifest.json").read_text(encoding="utf-8"))
    rows = [json.loads(line) for line in (output / "runs.jsonl").read_text(encoding="utf-8").splitlines()]
    names, seeds, methods, budget = {
        "full": (DATA, SEEDS, METHODS, BUDGET),
        "smoke": (CAVA, SEEDS[:1], (BASELINE, PRIMARY, "sklearn_linear"), BUDGET),
        **{name: protocol[:4] for name, protocol in PROTOCOLS.items()},
    }[spec["suite"]]
    check(spec["budget_s"] == budget and spec["sha256"] == names, "Changed budget or inputs")
    check(spec["methods"] == list(methods) and spec["seeds"] == list(seeds), "Changed protocol")
    if spec["suite"].startswith("stable"):
        check(spec.get("stability") == STRESS, "Changed stability settings")
    if spec["suite"].startswith(("cv", "stable")):
        check(spec["inner"] == dict(folds=3, repeats=2, seed=41871, loss="pooled_mse"), "Changed CV settings")
    expected = set(itertools.product(names, seeds, methods))
    truth, training = {}, {}
    for name in names:
        x, y, columns = source(name, cache)
        for seed in seeds:
            _, target, indices = split_input(name, x, y, columns, seed, cache)
            check(dict(indices, columns=columns) == spec["splits"][f"{name}/{seed}"], "Changed split")
            truth[name, seed] = target
            training[name, seed] = y[indices["train"]]
    for row in rows:
        key = row["dataset"], row["seed"], row["method"]
        check(key in expected, f"Duplicate or unexpected result {key}")
        expected.remove(key)
        check(row["cpu"] in spec["cpus"], "Unregistered CPU")
        if row["status"] == "ok":
            check(0 < row["wall_s"] <= budget, f"Over budget {key}")
            if key[2] in (*CV, STABLE):
                check_cv(row, training[key[:2]])
            computed = score(dict(status="ok", prediction=row["prediction"]), truth[key[:2]])
            for metric in ("r2", "mae"):
                check(math.isclose(computed[metric], row[metric], rel_tol=1e-12, abs_tol=1e-12),
                      f"Wrong {metric} for {key}")
        else:
            check(row["status"] in {"abstain", "error", "not_run", "timeout", "invalid_predict", "invalid_score"},
                  f"Unknown status {key}")
            check("r2" not in row and "mae" not in row, f"Scored failure {key}")
    check(not expected, f"{len(expected)} missing runs")
    if STABLE in methods and "robust/cv" in methods:
        index = {(r["dataset"], r["seed"], r["method"]): r for r in rows}
        for name, seed in itertools.product(names, seeds):
            control = index[name, seed, "robust/cv"]
            stable = index[name, seed, STABLE]
            if control["status"] == stable["status"] == "ok":
                check(control["cv_mse"] == stable["cv_mse"], "Stability changed fold scores")
                if control["cv_winner"] not in stable["cv_rejected"]:
                    check(stable["cv_winner"] == control["cv_winner"]
                          and stable["prediction"] == control["prediction"], "Unexpected change to accepted refit")
    return rows


def summarize(rows, output):
    values = {(r["dataset"], r["seed"], r["method"]): r for r in rows}
    pairs = []
    groups = {"CAVA": CAVA, "PMLB": DATA.keys() - CAVA.keys(), "fresh": FRESH,
              "confirm": CONFIRM, "unseen": VINEYARD, "all": SOURCES}
    for scope, names in groups.items():
        subset = [r for r in rows if r["dataset"] in names]
        methods = {r["method"] for r in subset}
        references = [m for m in (BASELINE, PRIMARY, *CV, STABLE) if m in methods]
        for method in sorted(methods):
            runs = [r for r in subset if r["method"] == method]
            for other in references:
                delta = []
                for r in runs:
                    ref = values[r["dataset"], r["seed"], other]
                    if r["status"] == ref["status"] == "ok":
                        delta.append(r["r2"] - ref["r2"])
                valid = [r for r in runs if r["status"] == "ok"]
                pairs.append(dict(scope=scope, method=method, reference=other, planned=len(runs), ok=len(valid),
                                  paired=len(delta), wins=sum(d > EPS for d in delta),
                                  ties=sum(abs(d) <= EPS for d in delta), losses=sum(d < -EPS for d in delta),
                                  median_delta_r2=median(delta) if delta else None,
                                  median_r2=median(r["r2"] for r in valid) if valid else None,
                                  median_wall_s=median(r["wall_s"] for r in valid) if valid else None))
    pd.DataFrame(pairs).to_csv(output / "paired.csv", index=False)
    print(dict(collections.Counter(r["status"] for r in rows)))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    folder = parser.parse_args().output.resolve()
    data_dir = Path(os.getenv("SRBENCH_CACHE", folder.parent / "srbench-inputs"))
    data_dir.mkdir(parents=True, exist_ok=True)
    summarize(validate(folder, data_dir), folder)
