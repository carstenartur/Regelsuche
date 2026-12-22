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
from export_selection import Candidate, select


def rank_export(line, digest, x, y, mode):
    fields = line.rstrip("\n").split("\t")
    if (len(fields) < 4 or len(fields) > 22 or len(fields) % 2
            or fields[:2] != ["COMPLETED", digest] or "\n" in line.rstrip("\n")):
        raise ValueError("invalid or unbound candidate list")
    picks = []
    for raw, values in zip(fields[2::2], fields[3::2]):
        vector = np.array(values.split(","), dtype=float)
        if vector.shape != y.shape or not raw.strip():
            raise ValueError("invalid candidate payload")
        picks.append(Candidate(raw, vector))
    return select(picks, x, y, mode=mode)


def solve(item):
    key, task, mode = item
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
        flags = [] if mode == "legacy" else ["--candidates"]
        result = subprocess.run(["java", "-XX:-UsePerfData", "-XX:ActiveProcessorCount=1",
                                 "-XX:+UseSerialGC", "-Xmx340m", "-cp", os.environ["CP"], "Fit", *flags],
                                input=str(path)+"\n", capture_output=True, text=True,
                                check=True, timeout=60)
    if mode != "legacy":
        chosen = rank_export(result.stdout, digest, x, y, mode)
        return key, digest, chosen.formula, dict(rank=chosen.rank, actions=chosen.actions,
                                                 assumptions=chosen.assumptions)
    status, formula = result.stdout.strip().split("\t")
    if status != "COMPLETED":
        raise RuntimeError(f"unfinished task {key}")
    text, reason = export(formula, x, y)
    expression(text, x.shape[1])
    if not np.isfinite(predict(text, x)).all():
        raise ValueError(f"invalid fitted expression at {key}")
    return key, digest, text, reason


def assemble(bundle, workers, mode="stable", audit=None):
    problems = bundle["problems"]
    if not isinstance(bundle["submission_id"], str) or not bundle["submission_id"].strip():
        raise ValueError("missing submission ID")
    if not problems or set(problems) != {str(i) for i in range(len(problems))}:
        raise ValueError("expected contiguous task indices")
    ordered = [(str(i), problems[str(i)], mode) for i in range(len(problems))]
    with ThreadPoolExecutor(max_workers=workers) as pool:
        rows = list(pool.map(solve, ordered))
    if [r[0] for r in rows] != [p[0] for p in ordered]:
        raise ValueError("misaligned output")
    if audit is not None:
        audit.extend(dict(index=row[0], matrix=row[1], selection=row[3]) for row in rows)
    return dict(submission_id=bundle["submission_id"], expressions=[r[2] for r in rows])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--workers", type=int, default=3)
    parser.add_argument("--export", choices=["original", "stable", "guarded", "legacy"],
                        default="stable", help="guarded allows empirical sign assumptions")
    parser.add_argument("--audit", type=Path, help="local per-task decisions, separate from the submission")
    args = parser.parse_args()
    if args.export == "guarded" and not args.audit:
        parser.error("guarded sign assumptions need a local --audit path")
    audit = []
    answer = assemble(json.loads(args.input.read_text(encoding="utf-8")), args.workers, args.export, audit)
    if args.audit:
        with args.audit.open("x", encoding="utf-8") as file:
            json.dump(audit, file, allow_nan=False)
    with args.output.open("x", encoding="utf-8") as out:
        json.dump(answer, out, allow_nan=False)
