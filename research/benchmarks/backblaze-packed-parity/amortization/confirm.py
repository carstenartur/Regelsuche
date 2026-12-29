"""Frozen decisions. Use after score.py on development and confirmation data."""
from pathlib import Path
import numpy as np
import pandas as pd
import sys

dev, val = map(Path,sys.argv[1:3])
keys = ['jdk','fork','size']
models = ['early','batch','hybrid','fixed']
limits = {}
for size, g in pd.read_csv(dev/'points.csv').groupby('size'):
    votes = g.saving_ns.gt(0).groupby(g.n).sum()
    limits[size] = votes[votes.index>votes[votes<=9].index.max()].index.min()
assert limits == {1024:128,4096:28,16384:6}
s = pd.read_csv(val/'scores.csv')
p = pd.read_csv(val/'points.csv').merge(s,on=keys,validate='many_to_one')
p['hybrid_n'] = np.where(p.early_rate>0,np.maximum(1,1+np.floor(p.batch_cost/p.early_rate)),np.inf)
p['fixed_n'] = p['size'].map(limits)
p['winning'] = p.saving_ns>0
for m in models:
    pred = p.n>=p[m+'_n']
    p[m+'_wrong'] = pred!=p.winning
    p[m+'_loss'] = np.where(pred!=p.winning,abs(p.saving_ns)/1e6,0)
    p[m+'_false'] = pred & ~p.winning
rng = np.random.default_rng(20261221)
draw = rng.integers(0,6,(10000,3,6))
rows = []
for size in [0,*limits]:
    g = p if size==0 else p[p['size']==size]
    for m in models:
        grouped = g.groupby(['jdk','fork'])[['early_wrong',m+'_wrong']].mean()
        diffs = (grouped.iloc[:,0]-grouped.iloc[:,1]).to_numpy().reshape(3,6)*100
        low, high = np.percentile(diffs[np.arange(3)[None,:,None],draw].mean(axis=(1,2)),[2.5,97.5])
        rows.append([size,m,len(g),g[m+'_wrong'].sum(),g[m+'_false'].sum(),g[m+'_loss'].sum(),
                     diffs.mean(),low,high])
metrics=pd.DataFrame(rows,columns='size model total errors false_packed lost_ms gain_pp low high'.split())
metrics.to_csv(val/'comparison.csv',index=False,float_format='%.4f')
print(metrics.round(2).to_string(index=False))
print(p.groupby('jdk')[[m+'_wrong' for m in models]].sum())
print(p.groupby(['size','n']).winning.sum().unstack(0).dropna(how='all').to_string())
print('Time excluding checks (s)',pd.read_csv(val/('raw.csv' if (val/'raw.csv').exists() else 'raw.csv.gz')).ns.sum()/1e9)
