"""Frozen historical transfer; reuse only hash- and split-matched PySR predictions."""
import argparse
import hashlib
import json
import os
import platform
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from audit import check_alternatives, check_cv, check_metrics
from compare import BLIND, SEEDS, run_worker, score, source, split, version

METHODS = tuple(profile + "/cv_regularized" for profile in ("robust", "shared", "translated", "recovered"))


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main(args):
    old = json.loads((args.archive / "manifest.json").read_text())
    if old["sha256"] != BLIND or old["seeds"] != list(SEEDS) or old["budget_s"] != 90:
        raise ValueError("historical resource or dataset mismatch")
    archived = [json.loads(line) for line in (args.archive / "runs.jsonl").read_text().splitlines()]
    keys = [(row["dataset"], row["seed"], row["method"]) for row in archived]
    expected = {(name, seed, method) for name in BLIND for seed in SEEDS for method in (METHODS[0], "pysr")}
    if len(keys) != 24 or set(keys) != expected:
        raise ValueError("incomplete or duplicated archived runs")
    jobs, splits, reused = [], {}, []
    for name in BLIND:
        x, y, columns = source(name, args.cache)
        for seed in SEEDS:
            payload, target, indices = split(x, y, seed)
            key = f"{name}/{seed}"
            splits[key] = dict(indices, columns=columns)
            if old["splits"][key] != splits[key]:
                raise ValueError("historical split or feature-order mismatch")
            jobs.append((name, seed, payload, target))
            for row in archived:
                if (row["dataset"], row["seed"]) != (name, seed):
                    continue
                if row["status"] == "ok":
                    check_metrics(row, target, (name, seed, row["method"]))
                if row["method"] == "pysr":
                    if (row["julia"], row["pysr"], row["symbolic_regression"]) != ("1.10.10", "1.5.9", "1.11.3"):
                        raise ValueError("unexpected archived solver version")
                    reused.append(dict(row, reused=True))
    cpus = args.cpus
    if not set(cpus) <= os.sched_getaffinity(0) or len(set(cpus)) != len(cpus):
        raise ValueError("unavailable or duplicate CPUs")
    args.output.mkdir(parents=True, exist_ok=False)
    root = HERE.parents[2]
    tracked = [HERE / "run.py", HERE.parent / "benchmark_worker.py", HERE.parent / "audit.py",
               HERE.parent / "experiment/methods/regelsuche/regressor.py", root / "scripts/erbench/equations.py"]
    manifest = dict(methods=METHODS, seeds=SEEDS, budget_s=90, cpus=cpus, sha256=BLIND, splits=splits,
                    algorithm_commit="c3867cc", inner=dict(folds=3, repeats=2, seed=41871, loss="pooled_mse"),
                    historical_archive={name: digest(args.archive / name) for name in ("manifest.json", "runs.jsonl")},
                    python=platform.python_version(), packages={name: version(name) for name in
                    ("scikit-learn", "numpy", "pandas", "sympy", "scipy", "pysr", "juliacall")},
                    sources={str(path.relative_to(root)): digest(path) for path in tracked})
    (args.output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    (args.output / "reused-pysr.jsonl").write_text("".join(json.dumps(row) + "\n" for row in reused))

    def lane(index):
        rows = []
        with (args.output / f"lane-{index}.jsonl").open("w") as stream:
            for name, seed, payload, target in jobs[index::len(cpus)]:
                for method in METHODS:
                    result = score(run_worker(payload, method, cpus[index], 90), target)
                    if "alternatives" in result:
                        result["alternatives"] = {key: score(value, target) for key, value in result["alternatives"].items()}
                    row = dict(dataset=name, seed=seed, method=method, cpu=cpus[index],
                               train_n=len(payload["y"]), test_n=len(target), **result)
                    if row["status"] == "ok":
                        check_metrics(row, target, (name, seed, method))
                        check_cv(row, payload["y"])
                        check_alternatives(row, target, (name, seed, method))
                    stream.write(json.dumps(row, allow_nan=False) + "\n")
                    stream.flush()
                    rows.append(row)
                    print(name, seed, method, row["status"], row.get("r2", ""), flush=True)
        return rows

    with ThreadPoolExecutor(max_workers=len(cpus)) as pool:
        rows = [row for batch in pool.map(lane, range(len(cpus))) for row in batch]
    (args.output / "runs.jsonl").write_text("".join(json.dumps(row, allow_nan=False) + "\n" for row in rows))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("cache", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--cpus", type=int, nargs="+", default=[5, 6, 7])
    main(parser.parse_args())
