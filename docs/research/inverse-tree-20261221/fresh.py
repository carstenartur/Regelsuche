"""Generate one of two disjoint panels from a pinned, public ERBench training corpus."""
import ast
import csv
import hashlib
import json
from pathlib import Path
import sys

import numpy as np
from prepare import shape, digest, save_matrix

author = Path(sys.argv[1])
for path, expected in {
    "train.csv": "03c0ceb53ed0348650c0a94ed5cd1e452325d2b7c7d3be68f9a458316eda33b1",
    "src/benchmark.py": "122aee3f6d9741065555c629bb0439eeed7644ce8be9757374da4cf97a678d1d",
    "src/utils.py": "2f1685f4c114f6c82133cd2d181a54755a6c8f1db43b14659766f5c62c9fe485",
}.items():
    if hashlib.sha256((author / path).read_bytes()).hexdigest() != expected:
        raise ValueError(f"Unexpected ERBench file: {path}")

from benchmark import generate_problems
from utils import predict

groups = {}
with (author / "train.csv").open(encoding="utf-8", newline="") as stream:
    for row in csv.DictReader(stream):
        tree = ast.parse(row["expression"].replace("^", "**"), mode="eval").body
        key = digest("erbench-family-v1:" + shape(tree))
        if int(key, 16) % 5 == 0:
            groups.setdefault(key, []).append(row)
if len(groups) != 1065:
    raise ValueError("Unexpected corpus")
salt = "erbench-translated-confirmation-20261211:"
prior = set(sorted(groups, key=lambda k: digest("erbench-prequalification-20261211:" + k))[:256])
main = sorted(set(groups) - prior, key=lambda k: digest(salt + k))[:256]
development = sys.argv[2:] == ["--development"]
if development:
    selected = main
    seeds = (2026121201, 2026121202, 2026121203)
else:
    eligible = set(groups) - prior - set(main)
    previous = sorted(eligible, key=lambda k: digest("structure-external-20261220:" + k))[:64]
    prior_recursive = sorted(eligible - set(previous), key=lambda k: digest("recursive-unseen-v1:" + k))[:80]
    first = sorted(eligible - set(previous) - set(prior_recursive), key=lambda k: digest("nested-split-v1:" + k))[:96]
    last = sorted(eligible - set(previous) - set(prior_recursive) - set(first), key=lambda k: digest("split-confirm-v1:" + k))[:64]
    forks=sorted(eligible-set(previous)-set(prior_recursive)-set(first)-set(last),key=lambda k:digest("forks-v1:"+k))[:64]
    grove=sorted(eligible-set(previous)-set(prior_recursive)-set(first)-set(last)-set(forks),key=lambda k:digest("grove-v1:"+k))[:48]
    previous_products=sorted(eligible-set(previous)-set(prior_recursive)-set(first)-set(last)-set(forks)-set(grove),key=lambda k:digest("prong-v1:"+k))[:48]
    adaptive=sorted(eligible-set(previous)-set(prior_recursive)-set(first)-set(last)-set(forks)-set(grove)-set(previous_products),key=lambda k:digest("adaptive-v1:"+k))[:48]
    selected=sorted(eligible-set(previous)-set(prior_recursive)-set(first)-set(last)-set(forks)-set(grove)-set(previous_products)-set(adaptive),key=lambda k:digest("extrapolation-v1:"+k))[:40]
    remaining=eligible-set(previous)-set(prior_recursive)-set(first)-set(last)-set(forks)-set(grove)-set(previous_products)-set(adaptive)-set(selected)
    assert len(remaining)==1
    selected=sorted(remaining)
    seeds=(2026122191,2026122192,2026122193)
root = Path("development" if development else "independent")
root.mkdir()
out = {}
for family in selected:
    row = min(groups[family], key=lambda r: digest(r["task_ID"]))
    for seed in seeds:
        prefix = salt + row["task_ID"] if development else family
        key = digest(prefix + "/" + str(seed))[:24]
        np.random.seed((int(family[:8], 16) + seed) % 2**32)
        spec = dict(expression=row["expression"], support=ast.literal_eval(row["support"]), dtype=row["dtype"])
        ex, = generate_problems([spec], [64], 0., [.5], verbose=False)
        item = dict(group=family, task=row["task_ID"], seed=seed, noise=False, reference=ex["expression"])
        for suffix, xx, yy in (("train", "X", "y"), ("external", "X_eval", "y_eval")):
            y = np.asarray(predict(ex["expression"],ex[xx])).reshape(-1)
            item[suffix+"Invalid"] = int(np.sum(~np.isfinite(y)))
            item[suffix+"Mismatch"] = int(np.sum(~np.isclose(y,np.asarray(ex[yy]).reshape(-1),rtol=1e-10,atol=1e-12)))
            target = root / (key + "." + suffix)
            save_matrix(target, ex[xx], ex[yy])
            item[suffix] = hashlib.sha256(target.read_bytes()).hexdigest()
        out[key] = item
(root / "manifest.json").write_text(json.dumps(out, sort_keys=True, indent=2), encoding="utf-8")
