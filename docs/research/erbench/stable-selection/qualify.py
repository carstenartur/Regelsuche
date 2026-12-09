"""Pair the two Java selections on public ERBench data and audit the blind-entry decision."""
import argparse
import csv
import hashlib
import json
import math
import os
from pathlib import Path
import subprocess
import sys

import numpy as np


ROOT = Path(__file__).resolve().parents[4]
SCRIPTS = ROOT / "scripts" / "erbench"
STRESS = Path(__file__).resolve().parents[1] / "extrapolation-stress"
sys.path.insert(0, str(SCRIPTS))
from external import matrix


def run(script, *args, check=True):
    env = dict(os.environ, SYMPY_GROUND_TYPES="python", OPENBLAS_NUM_THREADS="1")
    return subprocess.run([sys.executable, str(script), *map(str, args)], check=check, env=env)


def read(path):
    with path.open() as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def write(path, rows):
    with path.open("x", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def indexed(path, expected):
    rows = read(path)
    index = {row["id"]: row for row in rows}
    if len(index) != len(rows) or set(index) != expected:
        raise ValueError(f"{path} has missing, duplicated or surplus predictions")
    return index


def decisions(train, output, ordinary, stable):
    keys = {p.stem for p in train.glob("*.bin")}
    models = [indexed(path, keys) for path in (ordinary, stable)]
    rows = []
    for key in sorted(keys):
        path = train / (key + ".bin")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        _, y = matrix(path)
        center = np.median(y)
        baseline, alternate = [arm[key] for arm in models]
        if any(arm[key]["train_sha256"] != digest for arm in models):
            raise ValueError("model/input mismatch: " + key)
        a = baseline["expression"] if baseline["status"] == "ok" else ""
        b = alternate["expression"] if alternate["status"] == "ok" else ""
        rows.append(dict(id=key, train_sha256=digest, scale=max(1e-12, np.max(abs(y-center))),
                         fallback=int(a != b), ordinary=a, guarded=b,
                         joint_status=baseline["status"], stable_status=alternate["status"]))
    write(output, rows)
    return rows


def summary(scores, name):
    errors = sorted(float(row[name + "_scaled_rmse"]) for row in scores)
    def quantile(p):
        value = errors[math.ceil(p * len(errors)) - 1]
        return value if math.isfinite(value) else "nonfinite"
    return dict(draws=len(errors), strict=sum(int(row[name + "_strict"]) for row in scores),
                extreme=sum(not math.isfinite(e) or e > 1e6 for e in errors),
                p95=quantile(.95), p99=quantile(.99), maximum=quantile(1))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="pinned ERBench git checkout")
    parser.add_argument("output", type=Path, help="fresh work directory")
    panels = {"primary": (880, 32), "historical-500": (500, 32), "historical-800": (800, 64)}
    parser.add_argument("--panel", choices=panels, default="primary",
                        help="only the original primary panel evaluates the private-entry decision")
    args = parser.parse_args()
    start, families = panels[args.panel]
    source, output = args.source.resolve(), args.output.resolve()
    output.mkdir(parents=True, exist_ok=False)
    panel = output / "panel"
    run(SCRIPTS / "prepare.py", source, panel, "--skip-families", start, "--families", families)
    cp = os.pathsep.join(map(str, [*sorted(ROOT.glob("*/target/classes")),
                                   ROOT / "regelsuche-discovery-sdk/target/test-classes"]))
    for arm in ("joint", "stable"):
        run(SCRIPTS / "fit.py", panel / "train", output / f"{arm}.tsv", arm,
            "--java-classpath", cp, "--seconds", 45)
    chosen = output / "decisions.tsv"
    rows = decisions(panel / "train", chosen, output / "joint.tsv", output / "stable.tsv")
    median = output / "median-decisions.tsv"
    run(STRESS / "audit.py", ROOT, "freeze", panel / "train", output / "joint.tsv", median)
    for choices, name in [(chosen, "scores"), (median, "median-scores")]:
        run(STRESS / "audit.py", ROOT, "score", panel / "scoring", choices, output / (name + ".tsv"))
    scores = read(output / "scores.tsv")
    if len(rows) != 2 * families or len({r["family"] for r in scores}) != families:
        raise ValueError("unexpected panel size")
    # The pinned scorer can abort on some expressions. Isolate changed pairs and retain errors.
    changed = [r for r in rows if r["fallback"] == 1]
    recovery = []
    for row in changed:
        single = output / ("pair-" + row["id"] + ".tsv")
        result = single.with_suffix(".scored.tsv")
        write(single, [row])
        valid = all(row[k] == "ok" for k in ("joint_status", "stable_status"))
        code = run(STRESS / "recovery.py", ROOT, source, panel / "scoring", single, result,
                   check=False).returncode if valid else 1
        scored = read(result) if code == 0 else []
        if len(scored) == 1:
            a, b = scored[0]["ordinary_recovery"], scored[0]["guarded_recovery"]
        else:
            a = b = "error"
        recovery.append(dict(id=row["id"], joint=a, stable=b))
    if recovery:
        write(output / "changed-recovery.tsv", recovery)
    gains = sum(r["joint"] == "False" and r["stable"] == "True" for r in recovery)
    losses = sum(r["joint"] == "True" and r["stable"] == "False" for r in recovery)
    unknown = sum(v not in ("True", "False") for r in recovery for v in (r["joint"], r["stable"]))
    failures = sum(r["joint_status"] != "ok" or r["stable_status"] != "ok" for r in rows)
    joint, stable = summary(scores, "ordinary"), summary(scores, "guarded")
    affected = {r["family"] for r in scores if r["fallback"] == "1"}
    def extreme(value):
        return not math.isfinite(value) or value > 1e6
    pairs = [(extreme(float(r["ordinary_scaled_rmse"])), extreme(float(r["guarded_scaled_rmse"]))) for r in scores]
    result = dict(revision=subprocess.check_output(["git", "-C", ROOT, "rev-parse", "HEAD"], text=True).strip(),
                  joint=joint, stable=stable, stress_median=summary(read(output / "median-scores.tsv"), "guarded"),
                  changed=len(changed), changed_families=len(affected), recovery_gains=gains, recovery_losses=losses,
                  extreme_removed=pairs.count((True, False)), extreme_added=pairs.count((False, True)),
                  unresolved_recovery_values=unknown, failed_fits=failures)
    if args.panel == "primary":
        result["fresh_private_entry"] = ("undetermined" if unknown or failures else
                                         "supported" if stable["extreme"] < joint["extreme"] and gains >= losses
                                         else "unsupported")
    else:
        result["panel_interpretation"] = "retrospective previously examined public families"
    rendered = json.dumps(result, indent=2, allow_nan=False)
    (output / "summary.json").write_text(rendered + "\n")
    print(rendered)


if __name__ == "__main__":
    main()
