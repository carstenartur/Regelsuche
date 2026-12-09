"""Fixed, paired local comparison. The CAVA evaluator is exercised separately by verify.sh."""
import argparse
import concurrent.futures
import hashlib
import importlib.metadata
import json
import math
import os
import platform
import signal
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.metrics import mean_absolute_error, r2_score
from sklearn.model_selection import train_test_split

from methods.regelsuche.regressor import CV_SELECTIONS, PROFILES, SELECTIONS

HERE = Path(__file__).resolve().parent
CAVA_REV = "1a15b21e78b2b2ae45e5c45679f53d00452e4b16"
PMLB_REV = "7c1f4bdc00136dc2e55c87fa6b8ba6e8af6d1a68"
CAVA = {
    "192_vineyard_small": "c7104d862ca4f3672c5de53078689e72f20ae0208de5caa525990c8df68e5980",
    "strogatz_shearflow1": "a71c05581e59bc83a6e500c66ea94ff9e355d5e457f0b094e10a61e7f13fdecc",
}
PMLB = {
    "228_elusage": "3928945d6aa3bf9ed029c35c270e8791cfd127d1641dc7e0b655ff069b8af480",
    "678_visualizing_environmental": "996db450c025b7586db095411d743fa8632c3e810f60435b6150c3869972c37f",
    "210_cloud": "030e8ed8bc25b858a391eb1f9eb275c144de9bbe08ce0e5150c068903d8f8246",
    "687_sleuth_ex1605": "a5a5d15adf74702c323b62b595cdefcdd157f68ebd86af5e504bc16c9890c2ff",
}
DATA = CAVA | PMLB
FRESH = {
    "712_chscase_geyser1": "9231e5c6bb08d6a7fab8509e4a8330063a5e3da77b75ff3b9dc412557ed3e334",
    "first_principles_hubble": "bef7e5fb62eb611f1d60e8418df7b546c0df0ae28a51b5c3f7501b2128fdbb17",
    "first_principles_leavitt": "85b0d6a23ccc3a1db5e2a94928c32e35dd2388d2cb13328c9a914fc594e7bab1",
    "first_principles_schechter": "21586d500f0961c0d2c8296644e3ec269e2ecf783f3c39c0fdf1dc6159edee0a"
}
INPUTS = DATA | FRESH
CONFIRM = {
    "690_visualizing_galaxy": "5fe909e08a622224135a2dcfd409bbe10abab4919f917a07b771c3fb00580852",
    "nikuradse_2": "0d43780ab866e54a2a78d8c86ba231ad0a5d55588450a33ed6fe52bee9638341",
}
VINEYARD = {"192_vineyard": "55dbc985067fc77003b9eeabd829198669ae84868f6e8c3cf35031bf846571a4"}
BLIND = {
    "624_fri_c0_100_5": "0443c7987f602af94da4ff78a9105b84def1fd8a755b65b4e92907ed148b0c9d",
    "611_fri_c3_100_5": "c413fd972449c1b57e6bb4cf5c00d7f0c4ac5591faaf0ad5f40461531da346a3",
    "first_principles_ideal_gas": "346b2e3bbc0c631bc00b2d001dfc5791fe729cb472795b23d593895252ce6bb8",
    "first_principles_supernovae_zg": "9f946159fb4fa4d6351952d89148572682de6c062f14b6c0f401b9479ad277de"
}
SOURCES = INPUTS | CONFIRM | VINEYARD | BLIND
SEEDS = (42, 137, 2026)
BUDGET = 45
BASELINE = "joint/parsimonious"
PRIMARY = "robust/bounded"
REFERENCES = ("sklearn_linear", "sklearn_ridge", "sklearn_lasso", "sklearn_randomforest",
              "sklearn_adaboost", "sklearn_sgd", "sklearn_mlp", "pysr")
METHODS = (tuple(f"{p}/parsimonious" for p in PROFILES)
           + tuple(f"{p}/{s}" for p in ("joint", "robust") for s in SELECTIONS
                   if s != "parsimonious" and s not in CV_SELECTIONS)
           + ("robust/linear_guard",) + REFERENCES)
THREADS = ("OMP_NUM_THREADS", "MKL_NUM_THREADS", "OPENBLAS_NUM_THREADS", "BLIS_NUM_THREADS",
           "NUMEXPR_NUM_THREADS", "JULIA_NUM_THREADS", "PYTHON_JULIACALL_THREADS")


def sha(blob):
    return hashlib.sha256(blob).hexdigest()


def source(name, cache):
    path = cache / f"{name}.tsv.gz"
    if path.exists():
        blob = path.read_bytes()
    elif name in CAVA and os.getenv("SRBENCH_REPOSITORY"):
        blob = subprocess.check_output(["git", "-C", os.environ["SRBENCH_REPOSITORY"],
                                        "show", f"{CAVA_REV}:experiment/test/{path.name}"])
    else:
        if os.getenv("SRBENCH_OFFLINE") == "1":
            raise FileNotFoundError(f"Missing offline input {path}")
        if name in CAVA:
            url = f"https://raw.githubusercontent.com/cavalab/srbench/{CAVA_REV}/experiment/test/{path.name}"
        else:
            url = f"https://media.githubusercontent.com/media/EpistasisLab/pmlb/{PMLB_REV}/datasets/{name}/{path.name}"
        with urllib.request.urlopen(url, timeout=30) as response:
            blob = response.read()
    if sha(blob) != SOURCES[name]:
        raise ValueError(f"Wrong SHA-256 for {path}")
    if not path.exists():
        path.write_bytes(blob)
    data = pd.read_csv(path, sep="\t")
    y = data.pop("target").to_numpy(dtype=float)
    return data.to_numpy(dtype=float), y, list(data)


def split(x, y, seed):
    train, test = train_test_split(np.arange(len(y)), train_size=.75, test_size=.25, random_state=seed)
    payload = dict(x=x[train].tolist(), y=y[train].tolist(), test_x=x[test].tolist(), seed=seed)
    return payload, y[test], dict(train=train.tolist(), test=test.tolist())


def run_worker(payload, method, cpu, budget=BUDGET):
    env = dict(os.environ, **{k: "1" for k in THREADS}, PYTHONHASHSEED="0",
               PYTHON_JULIACALL_COMPILED_MODULES="yes", PYTHON_JULIAPKG_OFFLINE="yes")
    request = json.dumps(dict(payload, method=method, cpu=cpu, budget=budget), allow_nan=False)
    with tempfile.TemporaryDirectory() as work:
        result = Path(work) / "result.json"
        start = time.monotonic()
        proc = subprocess.Popen([sys.executable, str(HERE / "benchmark_worker.py"), str(result)],
                                stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                start_new_session=True, env=env, text=True)
        try:
            _, err = proc.communicate(request, timeout=max(0, budget - (time.monotonic() - start)))
        except subprocess.TimeoutExpired:
            try:
                os.killpg(proc.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            proc.communicate()
            return dict(status="timeout", wall_s=time.monotonic() - start)
        elapsed = time.monotonic() - start
        if elapsed > budget:
            return dict(status="timeout", wall_s=elapsed)
        if proc.returncode or not result.exists():
            return dict(status="error", reason=err[-500:], wall_s=elapsed)
        return dict(json.loads(result.read_text(encoding="utf-8")), wall_s=elapsed)


def score(row, truth):
    if row["status"] != "ok":
        return row
    prediction = np.asarray(row["prediction"])
    if prediction.shape != truth.shape or not np.isfinite(prediction).all():
        return dict(row, status="invalid_predict")
    r2 = float(r2_score(truth, prediction, force_finite=False))
    mae = float(mean_absolute_error(truth, prediction))
    if not (math.isfinite(r2) and math.isfinite(mae)):
        return dict(row, status="invalid_score")
    return dict(row, r2=r2, mae=mae)


def version(name):
    try:
        return importlib.metadata.version(name)
    except importlib.metadata.PackageNotFoundError:
        return None


def execute(output, suite, jobs):
    if suite == "smoke":
        names, seeds, methods = CAVA, SEEDS[:1], (BASELINE, PRIMARY, "sklearn_linear")
    else:
        names, seeds, methods = DATA, SEEDS, METHODS
    cpus = sorted(os.sched_getaffinity(0))
    if not 1 <= jobs <= len(cpus):
        raise ValueError(f"jobs must be between 1 and {len(cpus)}")
    output.mkdir(exist_ok=True, parents=True)
    cache = Path(os.getenv("SRBENCH_CACHE", output.parent / "srbench-inputs"))
    cache.mkdir(parents=True, exist_ok=True)
    inputs, splits = [], {}
    for name in names:
        x, y, columns = source(name, cache)
        for seed in seeds:
            job, truth, indices = split(x, y, seed)
            splits[f"{name}/{seed}"] = dict(indices, columns=columns)
            inputs.append((name, seed, job, truth))
    versions = {k: version(k) for k in ("numpy", "pandas", "scikit-learn", "scipy", "sympy",
                                       "pysr", "juliacall", "juliapkg", "threadpoolctl", "joblib")}
    head = subprocess.run(["git", "-C", str(HERE), "rev-parse", "HEAD"], capture_output=True, text=True)
    java = subprocess.run(["java", "-version"], capture_output=True, text=True, check=True)
    sources = [HERE / "compare.py", HERE / "benchmark_worker.py", HERE / "experiment/methods/regelsuche/regressor.py",
               HERE / "julia/Manifest.toml", HERE.parents[1] / "scripts/erbench/equations.py",
               HERE.parents[1] / "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java"]
    manifest = dict(suite=suite, seeds=seeds, methods=methods, budget_s=BUDGET, cpus=cpus[:jobs],
                    cava=CAVA_REV, pmlb=PMLB_REV, sha256={k: DATA[k] for k in names}, splits=splits,
                    python=platform.python_version(), platform=platform.platform(), packages=versions,
                    java=java.stderr.splitlines()[0], head=head.stdout.strip(),
                    sources={p.name: sha(p.read_bytes()) for p in sources})
    (output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    def lane(cpu, items):
        for name, seed, payload, truth, method in items:
            if method == "pysr" and versions["pysr"] is None:
                result = dict(status="not_run", reason="PySR is not installed")
            else:
                result = score(run_worker(payload, method, cpu), truth)
            row = dict(dataset=name, seed=seed, method=method, cpu=cpu, train_n=len(payload["y"]),
                       test_n=len(truth), **result)
            with lock:
                stream.write(json.dumps(row, allow_nan=False) + "\n")
                stream.flush()
                print(name, seed, method, result["status"], result.get("r2", result.get("reason", "")), flush=True)

    # Spread cold Julia starts across the run. Each lane owns one distinct CPU.
    import threading
    lock = threading.Lock()
    tasks = []
    for i, item in enumerate(inputs):
        order = methods[i % len(methods):] + methods[:i % len(methods)]
        tasks.extend((*item, method) for method in order)
    with (output / "runs.jsonl").open("w", encoding="utf-8") as stream:
        with concurrent.futures.ThreadPoolExecutor(max_workers=jobs) as pool:
            futures = [pool.submit(lane, cpu, tasks[i::jobs]) for i, cpu in enumerate(cpus[:jobs])]
            for future in futures:
                future.result()
    rows = pd.DataFrame(json.loads(line) for line in (output / "runs.jsonl").read_text().splitlines())
    rows = rows.reindex(columns=["dataset", "seed", "method", "status", "r2", "mae", "wall_s", "fit_s",
                                 "candidates", "rank", "family", "linear_fallback", "reason"])
    rows.sort_values(["dataset", "seed", "method"]).to_csv(output / "scores.csv", index=False)
    print(rows.status.value_counts().to_dict())
    if not rows.loc[rows.method.isin((BASELINE, PRIMARY, "sklearn_linear")), "status"].eq("ok").all():
        raise RuntimeError("Incomplete primary comparison. Inspect runs.jsonl.")
    if rows.status.eq("error").any():
        raise RuntimeError("Worker error. Inspect runs.jsonl.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--suite", choices=["full", "smoke"], default=os.getenv("SRBENCH_SUITE", "full"))
    parser.add_argument("--jobs", type=int, default=os.getenv("SRBENCH_JOBS", "1"))
    args = parser.parse_args()
    execute(args.output.resolve(), args.suite, args.jobs)
