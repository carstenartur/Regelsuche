#!/usr/bin/env python3
"""Train deterministic PySR on the exact training and holdout rows used by the Java solver.

This command never opens external targets, scientific descriptions or reference equations.
Only anonymous variables enter PySR. Completed trials are reusable with the same configuration,
input bytes and row indices. Fit all cases before running audit-scientific-comparison.py.
"""
import argparse
import csv
import hashlib
import json
import math
import os
import struct
import tempfile
from pathlib import Path
from time import perf_counter

import numpy as np


BUDGET = {
    "max_evals": 12_000, "niterations": 1_000, "populations": 4, "population_size": 32,
    "ncycles_per_iteration": 100, "parallelism": "serial", "deterministic": True,
    "random_state": 41871, "precision": 64, "maxsize": 30,
    "binary_operators": ["+", "-", "*", "/", "^"],
    "unary_operators": ["sqrt", "square", "sin", "cos", "exp", "log"],
    "constraints": {"^": (-1, 1)},
}


def matrix(path):
    content = path.read_bytes()
    n, d = struct.unpack_from(">II", content)
    data = np.frombuffer(content, dtype=">f8", offset=8).reshape(n, d + 1).astype(float)
    return data[:, :-1], data[:, -1]


def tail(prediction, target):
    prediction = np.broadcast_to(np.asarray(prediction, dtype=float), target.shape)
    if not np.isfinite(prediction).all():
        return math.inf
    scale = np.maximum(np.abs(prediction), np.abs(target))
    scale[scale == 0] = 1
    errors = np.abs(prediction / scale - target / scale)
    count = math.ceil(math.sqrt(len(errors)))
    return float(np.mean(np.partition(errors, -count)[-count:]))


def fit_one(x, y, f, i, e, work_dir, budget, shared_selection=False):
    from pysr import PySRRegressor
    estimator = PySRRegressor(**budget, progress=False, verbosity=0, update=False,
                              output_directory=str(work_dir), run_id="search")
    start = perf_counter()
    estimator.fit(x[f], y[f], variable_names=[f"x{j}" for j in range(x.shape[1])])
    winner = None
    winner_key = None
    for _, row in estimator.equations_.iterrows():
        with np.errstate(all="ignore"):
            score = max(tail(row.lambda_format(x[i]), y[i]), tail(row.lambda_format(x[e]), y[e]))
        if not np.isfinite(score):
            continue
        formula = str(row.sympy_format)
        rank = max(32 * np.spacing(1.), score), int(row.complexity), formula, str(row.equation)
        compact = "".join(formula.split())
        key = (rank[0], len(compact), compact) if shared_selection else rank
        if winner_key is None or key < winner_key:
            winner_key = key
            winner = rank
    if winner is None:
        raise RuntimeError("no finite validation candidate")
    return {"expression": winner[2], "native_expression": winner[3], "fit_seconds": perf_counter() - start,
            "complexity": winner[1], "relative_tail": winner[0],
            "candidates": len(estimator.equations_)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--train", type=Path, required=True, help="prepared train directory only")
    parser.add_argument("--folds", type=Path, required=True, help="all 111 row lists exported from Java")
    parser.add_argument("--work", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--sensitivity", action="store_true",
                        help="120,000 evaluations for every tenth task in lexicographic order")
    parser.add_argument("--shared-selection", action="store_true",
                        help="break validation ties by printed expression length and text, as in the paired Java run")
    args = parser.parse_args()
    budget = dict(BUDGET)
    if args.sensitivity:
        budget["max_evals"] = 120_000
    with args.folds.open() as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    if len({r["task"] for r in rows}) != 111 or len(rows) != 111:
        raise ValueError("expected 111 distinct Transform cases")
    import pysr
    if pysr.__version__ != "1.5.9":
        raise RuntimeError("comparison requires pysr 1.5.9")
    args.work.mkdir(parents=True, exist_ok=True)
    fitted = []
    ordered = sorted(rows, key=lambda r: r["task"])[::10 if args.sensitivity else 1]
    for row in ordered:
        name = row["task"]
        if Path(name).name != name or not name.startswith("lsr_transform_"):
            raise ValueError("invalid task identifier")
        path = args.train / (name + ".bin")
        configuration = [budget, row]
        if args.shared_selection:
            configuration.append("tail-print-length-v1")
        key = hashlib.sha256(path.read_bytes() + json.dumps(configuration, sort_keys=True).encode()).hexdigest()
        cache = args.work / (name + ".json")
        if cache.exists():
            cached = json.loads(cache.read_text())
            if cached["sha256"] != key:
                raise ValueError(f"stale configuration or input rows for {name}")
        else:
            x, y = matrix(path)
            partitions = [np.fromstring(row[col], sep=",", dtype=int)
                          for col in ("fit_rows", "interior_rows", "edge_rows")]
            if not np.array_equal(np.sort(np.concatenate(partitions)), np.arange(len(y))):
                raise ValueError(f"invalid training partition for {name}")
            with tempfile.TemporaryDirectory(dir=args.work) as work:
                cached = fit_one(x, y, *partitions, Path(work).absolute(), budget, args.shared_selection)
            cached.update(task=name, sha256=key)
            tmp = cache.with_suffix(".tmp")
            tmp.write_text(json.dumps(cached, allow_nan=False))
            os.replace(tmp, cache)
        fitted.append(cached)
        print(name, cached["fit_seconds"], flush=True)
    fields = ("task", "expression", "native_expression", "fit_seconds", "complexity", "relative_tail", "candidates", "sha256")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    with args.out.open("w", newline="") as stream:
        writer = csv.DictWriter(stream, delimiter="\t", fieldnames=fields, lineterminator="\n")
        writer.writeheader()
        writer.writerows(fitted)


if __name__ == "__main__":
    main()
