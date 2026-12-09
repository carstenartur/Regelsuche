"""Separate sensitivity checks. Never replace a failed primary run with a retry."""
import argparse
import json
import os
import platform
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import pandas as pd

from compare import (BASELINE, BLIND, BUDGET, CAVA, CAVA_REV, CONFIRM, DATA, FRESH, HERE, INPUTS, PMLB, PMLB_REV,
                     PRIMARY, REFERENCES, SEEDS, VINEYARD, run_worker, score, sha, source, split, version)

NAME = "192_vineyard_small"
CV = ("joint/cv", "robust/cv_symbolic", "robust/cv")
VINEYARD_CONTROLS = (BASELINE, "robust/parsimonious", PRIMARY, "robust/linear_guard", "sklearn_linear")
MATCHED = (BASELINE, PRIMARY, "sklearn_linear")
STABLE = "robust/cv_stable"
STABILITY_ARMS = (BASELINE, "robust/cv", STABLE)
STRESS = dict(sign_preserving=True, margin=0.5, target_spans=1, minimum_support=4, probes="observed_and_axis_extrema")
REGULARIZED = "robust/cv_regularized"
SURFACE_ARMS = (STABLE, REGULARIZED, "sklearn_linear")
SURFACE_CONFIG = dict(max_inputs=8, scale="population_sd", linear_penalty=1, higher_penalty="design_width")
PROTOCOLS = {
    "surface-vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), SURFACE_ARMS, BUDGET, 4),
    "surface-panel": (INPUTS | CONFIRM, SEEDS, SURFACE_ARMS, BUDGET, 4),
    "surface-unseen": (VINEYARD, (42,), SURFACE_ARMS + ("pysr",), 90, 1),
    "surface-blind": (BLIND, SEEDS, (STABLE, REGULARIZED) + REFERENCES[:-1], BUDGET, 4),
    "surface-pysr90": (BLIND, SEEDS, (REGULARIZED, "pysr"), 90, 3),
    "stable-confirm": (CONFIRM, SEEDS, STABILITY_ARMS + ("sklearn_linear",), BUDGET, 3),
    "stable-unseen": (VINEYARD, (42,), STABILITY_ARMS + ("sklearn_linear", "pysr"), 90, 1),
    "stable-panel": (DATA | FRESH, SEEDS, ("robust/cv", STABLE, "sklearn_linear"), BUDGET, 4),
    "stable-pairs90": (DATA | FRESH, SEEDS, (STABLE, "pysr"), 90, 3),
    "stable-vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), STABILITY_ARMS + ("sklearn_linear",), BUDGET, 4),
    "stable45": (DATA, SEEDS, STABILITY_ARMS + ("sklearn_linear", "pysr"), BUDGET, 3),
    "stable-fresh": (FRESH, SEEDS, STABILITY_ARMS + REFERENCES, BUDGET, 3),
    "vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), VINEYARD_CONTROLS, BUDGET, 2),
    "pmlb90": (PMLB, SEEDS, MATCHED + ("pysr",), 90, 3),
    "cv45": (DATA, SEEDS, MATCHED + CV, BUDGET, 3),
    "cv-vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), VINEYARD_CONTROLS + CV, BUDGET, 3),
    "cv-pmlb90": (PMLB, SEEDS, MATCHED + CV + ("pysr",), 90, 3),
}


def split_input(name, x, y, columns, seed, cache):
    """For the full Vineyard table, train in fixture order and exclude every previously seen feature pair."""
    if name not in VINEYARD:
        return split(x, y, seed)
    small_x, small_y, small_columns = source(NAME, cache)
    if columns != small_columns:
        raise ValueError("Vineyard columns differ")
    # Match the published fixture row-for-row, including multiplicity. Test membership
    # depends on features alone, even for duplicates with different outcomes.
    available = list(range(len(y)))
    train = []
    for row, value in zip(small_x, small_y, strict=True):
        match = next((i for i in available if (x[i] == row).all() and y[i] == value), None)
        if match is None:
            raise ValueError("Vineyard fixture is not contained in the full table")
        train.append(match)
        available.remove(match)
    seen = set(map(tuple, small_x))
    test = [i for i in available if tuple(x[i]) not in seen]
    excluded = [i for i in available if tuple(x[i]) in seen]
    payload = dict(x=small_x.tolist(), y=small_y.tolist(), test_x=x[test].tolist(), seed=seed)
    return payload, y[test], dict(train=train, test=test, excluded=excluded, fixture_sha256=CAVA[NAME])


def worker_cpus(suite, lanes):
    if suite.startswith(("stable", "surface-")):
        requested = int(os.getenv("SRBENCH_JOBS", "1"))
        if requested <= 0:
            raise ValueError("SRBENCH_JOBS must be positive")
        lanes = min(lanes, requested)
    return sorted(os.sched_getaffinity(0))[:lanes]


def main(output, suite):
    names, seeds, methods, budget, lanes = PROTOCOLS[suite]
    output.mkdir(parents=True, exist_ok=True)
    cache = Path(os.getenv("SRBENCH_CACHE", output.parent / "srbench-inputs"))
    cache.mkdir(parents=True, exist_ok=True)
    cpus = worker_cpus(suite, lanes)
    inputs, splits = [], {}
    for name in names:
        x, y, columns = source(name, cache)
        for seed in seeds:
            job, target, indices = split_input(name, x, y, columns, seed, cache)
            splits[f"{name}/{seed}"] = dict(indices, columns=columns)
            inputs.append((name, seed, job, target))

    def lane(i):
        rows = []
        for name, seed, payload, target in inputs[i::len(cpus)]:
            for method in methods:
                if method == "pysr" and version("pysr") is None:
                    result = dict(status="not_run", reason="PySR is not installed")
                else:
                    result = score(run_worker(payload, method, cpus[i], budget), target)
                    if "alternatives" in result:
                        result["alternatives"] = {k: score(v, target) for k, v in result["alternatives"].items()}
                print(name, seed, method, result["status"], result.get("r2", ""), flush=True)
                rows.append(dict(dataset=name, seed=seed, method=method, cpu=cpus[i],
                                 train_n=len(payload["y"]), test_n=len(target), **result))
        return rows

    spec = dict(suite=suite, seeds=seeds, methods=methods, cpus=cpus, budget_s=budget, sha256=names, splits=splits)
    if suite.startswith(("cv", "stable", "surface-")):
        root = HERE.parents[1]
        sources = [HERE / "compare.py", HERE / "repeats.py", HERE / "benchmark_worker.py",
                   HERE / "experiment/methods/regelsuche/regressor.py", HERE / "julia/Manifest.toml",
                   root / "scripts/erbench/equations.py",
                   root / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java",
                   root / "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java"]
        if suite.startswith(("stable", "surface-")):
            core = root / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific"
            sources += [core / "RefitStability.java", core / "ScientificEquationSearch.java"]
            if suite.startswith("surface-"):
                sources += [core / "RegularizedResponseSurfaces.java", core / "CenteredLeastSquares.java"]
                spec.update(surfaces=SURFACE_CONFIG)
            spec.update(stability=STRESS, cava=CAVA_REV, pmlb=PMLB_REV)
        spec.update(inner=dict(folds=3, repeats=2, seed=41871, loss="pooled_mse"),
                    python=platform.python_version(), packages={name: version(name) for name in
                    ("scikit-learn", "numpy", "pandas", "sympy", "scipy", "pysr", "juliacall")},
                    sources={p.name: sha(p.read_bytes()) for p in sources})
    (output / "manifest.json").write_text(json.dumps(spec, indent=2) + "\n", encoding="utf-8")
    with ThreadPoolExecutor(max_workers=len(cpus)) as pool:
        rows = [r for result in pool.map(lane, range(len(cpus))) for r in result]
    (output / "runs.jsonl").write_text("".join(json.dumps(r, allow_nan=False) + "\n" for r in rows),
                                      encoding="utf-8")
    pd.DataFrame(rows).drop(columns=["prediction", "alternatives"], errors="ignore").to_csv(
        output / "scores.csv", index=False)
    if suite.startswith("surface-"):
        candidates = [dict(dataset=r["dataset"], seed=r["seed"], family=k, selected=k == r["cv_winner"],
                           cv_mse=r["cv_mse"].get(k), rejected=k in r["cv_rejected"], status=v["status"],
                           r2=v.get("r2"), mae=v.get("mae"), formula=v["formula"])
                      for r in rows for k, v in r.get("alternatives", {}).items()]
        pd.DataFrame(candidates).to_csv(output / "candidates.csv", index=False)
    if any(r["status"] == "error" for r in rows):
        raise RuntimeError("Worker error. Inspect runs.jsonl.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--suite", choices=PROTOCOLS, required=True)
    args = parser.parse_args()
    main(args.output.resolve(), args.suite)
