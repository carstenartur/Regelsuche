"""Separate sensitivity checks. Never replace a failed primary run with a retry."""
import argparse
import json
import os
import platform
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import pandas as pd

from compare import BASELINE, BUDGET, CAVA, DATA, HERE, PMLB, PRIMARY, SEEDS, run_worker, score, sha, source, split, version

NAME = "192_vineyard_small"
CV = ("joint/cv", "robust/cv_symbolic", "robust/cv")
VINEYARD_CONTROLS = (BASELINE, "robust/parsimonious", PRIMARY, "robust/linear_guard", "sklearn_linear")
MATCHED = (BASELINE, PRIMARY, "sklearn_linear")
PROTOCOLS = {
    "vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), VINEYARD_CONTROLS, BUDGET, 2),
    "pmlb90": (PMLB, SEEDS, MATCHED + ("pysr",), 90, 3),
    "cv45": (DATA, SEEDS, MATCHED + CV, BUDGET, 3),
    "cv-vineyard": ({NAME: CAVA[NAME]}, tuple(range(20)), VINEYARD_CONTROLS + CV, BUDGET, 3),
    "cv-pmlb90": (PMLB, SEEDS, MATCHED + CV + ("pysr",), 90, 3),
}


def main(output, suite):
    names, seeds, methods, budget, lanes = PROTOCOLS[suite]
    output.mkdir(parents=True, exist_ok=True)
    cache = Path(os.getenv("SRBENCH_CACHE", output.parent / "srbench-inputs"))
    cache.mkdir(parents=True, exist_ok=True)
    cpus = sorted(os.sched_getaffinity(0))[:lanes]
    inputs, splits = [], {}
    for name in names:
        x, y, columns = source(name, cache)
        for seed in seeds:
            job, target, indices = split(x, y, seed)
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
                print(name, seed, method, result["status"], result.get("r2", ""), flush=True)
                rows.append(dict(dataset=name, seed=seed, method=method, cpu=cpus[i],
                                 train_n=len(payload["y"]), test_n=len(target), **result))
        return rows

    spec = dict(suite=suite, seeds=seeds, methods=methods, cpus=cpus, budget_s=budget, sha256=names, splits=splits)
    if suite.startswith("cv"):
        root = HERE.parents[1]
        sources = [HERE / "compare.py", HERE / "repeats.py", HERE / "benchmark_worker.py",
                   HERE / "experiment/methods/regelsuche/regressor.py", HERE / "julia/Manifest.toml",
                   root / "scripts/erbench/equations.py",
                   root / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java",
                   root / "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java"]
        spec.update(inner=dict(folds=3, repeats=2, seed=41871, loss="pooled_mse"),
                    python=platform.python_version(), packages={name: version(name) for name in
                    ("scikit-learn", "numpy", "pandas", "sympy", "scipy", "pysr", "juliacall")},
                    sources={p.name: sha(p.read_bytes()) for p in sources})
    (output / "manifest.json").write_text(json.dumps(spec, indent=2) + "\n", encoding="utf-8")
    with ThreadPoolExecutor(max_workers=len(cpus)) as pool:
        rows = [r for result in pool.map(lane, range(len(cpus))) for r in result]
    (output / "runs.jsonl").write_text("".join(json.dumps(r, allow_nan=False) + "\n" for r in rows),
                                      encoding="utf-8")
    pd.DataFrame(rows).drop(columns=["prediction"], errors="ignore").to_csv(output / "scores.csv", index=False)
    if any(r["status"] == "error" for r in rows):
        raise RuntimeError("Worker error. Inspect runs.jsonl.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--suite", choices=PROTOCOLS, required=True)
    args = parser.parse_args()
    main(args.output.resolve(), args.suite)
