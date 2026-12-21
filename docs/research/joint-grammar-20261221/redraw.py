"""Post hoc reference audit. Never used to train, order or select a formula."""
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

import tempfile,collections
source={r['task_ID']:r for r in csv.DictReader(open(author/'train.csv'))}
# Explicitly post hoc. Source tasks are identified only by the original paired comparison.
root=Path("redraw")
root.mkdir()
out={}
cases=[r for r in csv.DictReader(open("diagnosis.tsv"),delimiter='\t') if r["original"]=="0" and r["current"]=="1"]
assert len(set(r['group'] for r in cases))==3
for j,item in enumerate(cases):
    row=source[item['task']]
    family=item['group']
    for seed in range(2026122301,2026122309):
        key=digest(f"redraw-joint/{family}/{seed}")[:24]
        np.random.seed((int(family[:8],16)+seed)%2**32)
        spec=dict(expression=row["expression"],support=ast.literal_eval(row["support"]),dtype=row["dtype"])
        ex,=generate_problems([spec],[64],0.,[.5],verbose=False)
        r=dict(group=family,label="task"+str(j),task=row["task_ID"],seed=seed,reference=ex["expression"])
        for part,x,y in [('train','X','y'),('external','X_eval','y_eval')]:
            path=root/(key+'.'+part)
            save_matrix(path,ex[x],ex[y])
            r[part]=hashlib.sha256(path.read_bytes()).hexdigest()
            pred=np.asarray(predict(ex['expression'],ex[x])).reshape(-1)
            r[part+'Invalid']=int(np.sum(~np.isclose(pred,np.asarray(ex[y]).reshape(-1),atol=1e-10,rtol=1e-10)))
        out[key]=r
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
