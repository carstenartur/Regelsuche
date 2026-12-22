"""Generate a local submission from the private task bundle. Never log the ID."""
import argparse
import hashlib
import json
import os
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import subprocess
import tempfile

import numpy as np
from equations import expression, predict
from prepare import save_matrix
from qualified import export


def solve(item):
    key, task = item
    x = np.asarray(task["X"], dtype=float)
    y = np.asarray(task["y"], dtype=float)
    if x.ndim != 2 or not (8 <= len(x) <= 1024 and 1 <= x.shape[1] <= 16):
        raise ValueError(f"unsupported dimensions at {key}")
    if y.shape != (len(x),) or not np.isfinite(x).all() or not np.isfinite(y).all():
        raise ValueError(f"invalid data at {key}")
    with tempfile.TemporaryDirectory() as work:
        path = Path(work) / "train.bin"
        save_matrix(path, x, y)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        result = subprocess.run(["java", "-XX:-UsePerfData", "-XX:ActiveProcessorCount=1",
                                 "-XX:+UseSerialGC", "-Xmx340m", "-cp", os.environ["CP"], "Fit"],
                                input=str(path)+"\n", capture_output=True, text=True,
                                check=True, timeout=60)
    status, formula = result.stdout.strip().split("\t")
    if status != "COMPLETED":
        raise RuntimeError(f"unfinished task {key}")
    text, reason = export(formula, x, y)
    expression(text, x.shape[1])
    if not np.isfinite(predict(text, x)).all():
        raise ValueError(f"invalid fitted expression at {key}")
    return key, digest, text, reason


def assemble(bundle, workers):
    problems = bundle["problems"]
    if not isinstance(bundle["submission_id"], str) or not bundle["submission_id"].strip():
        raise ValueError("missing submission ID")
    if not problems or set(problems) != {str(i) for i in range(len(problems))}:
        raise ValueError("expected contiguous task indices")
    ordered = [(str(i), problems[str(i)]) for i in range(len(problems))]
    with ThreadPoolExecutor(max_workers=workers) as pool:
        rows = list(pool.map(solve, ordered))
    if [r[0] for r in rows] != [p[0] for p in ordered]:
        raise ValueError("misaligned output")
    return dict(submission_id=bundle["submission_id"], expressions=[r[2] for r in rows])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--workers", type=int, default=3)
    args = parser.parse_args()
    answer = assemble(json.loads(args.input.read_text(encoding="utf-8")), args.workers)
    with args.output.open("x", encoding="utf-8") as out:
        json.dump(answer, out, allow_nan=False)
