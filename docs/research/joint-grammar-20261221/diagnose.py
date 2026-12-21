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
def ops(t):
    if isinstance(t,ast.Call):return t.func.id
    if isinstance(t,(ast.BinOp,ast.UnaryOp)):return type(t.op).__name__
def depth(t):
    return int(bool(ops(t)))+max((depth(z) for z in ast.iter_child_nodes(t)),default=0)
def nest(t):
    return int(isinstance(t,ast.Call))+max((nest(z) for z in ast.iter_child_nodes(t)),default=0)
results=[]
with tempfile.TemporaryDirectory() as work:
    for k,item in json.load(open('history/manifest.json')).items():
        r=source[item['task']]
        np.random.seed((int(item['group'][:8],16)+item['seed'])%2**32)
        spec=dict(expression=r['expression'],support=ast.literal_eval(r['support']),dtype=r['dtype'])
        ex,=generate_problems([spec],[64],0.,[.5],verbose=False)
        bad=0
        for part,x,y in [('train','X','y'),('external','X_eval','y_eval')]:
            path=Path(work,'test')
            save_matrix(path,ex[x],ex[y])
            assert hashlib.sha256(path.read_bytes()).hexdigest()==item[part],k
            path.unlink()
            pred=np.asarray(predict(ex['expression'],ex[x])).reshape(-1)
            bad+=int(np.sum(~np.isclose(pred,np.asarray(ex[y]).reshape(-1),atol=1e-10,rtol=1e-10)))
        tree=ast.parse(ex['expression'].replace('^','**'),mode='eval').body
        nodes=list(ast.walk(tree))
        counts=collections.Counter(filter(None,map(ops,nodes)))
        def variables(t):
            return {n.id for n in ast.walk(t) if isinstance(n,ast.Name) and n.id.startswith('x_')}
        mixed=sum(isinstance(t,ast.BinOp) and bool(variables(t.left)) and bool(variables(t.right)) for t in nodes)
        row=dict(id=k,group=item['group'],task=item['task'],depth=depth(tree),nest=nest(tree),
                 inputs=len(variables(tree)),couplings=mixed,discrepancies=bad,
                 variableDivisor=int(any(isinstance(t,ast.BinOp) and isinstance(t.op,ast.Div) and variables(t.right) for t in nodes)),
                 variableExponent=int(any(isinstance(t,ast.BinOp) and isinstance(t.op,ast.Pow) and variables(t.right) for t in nodes)))
        row.update({name:counts[name] for name in ['Add','Sub','Mult','Div','Pow','sin','cos','exp','log','sqrt','Abs']})
        row['formula']=ex['expression']
        results.append(row)
with open('reference.tsv','w') as f:
    w=csv.DictWriter(f,fieldnames=results[0],delimiter='\t',lineterminator='\n')
    w.writeheader()
    w.writerows(results)
