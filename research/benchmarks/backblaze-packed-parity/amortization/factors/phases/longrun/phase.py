"""Reanalyse the parent sequence with per-arm JVM thread allocation counters."""
import pandas as pd
import numpy as np
from pathlib import Path
import gzip
import sys
from scipy.optimize import isotonic_regression

if len(sys.argv)>1:
    Path('phase.csv.gz').write_bytes(gzip.compress(Path(sys.argv[1]).read_bytes(),mtime=0))
d=pd.read_csv('phase.csv.gz')
grid=[8,16,24,28,32,40,48,80]
idx=pd.MultiIndex.from_product([range(100,108),['base','flush','sham','idle','load'],
                range(8),grid,[0,1]], names=['fork','phase','trial','n','arm'])
assert d.set_index(idx.names).index.sort_values().equals(idx.sort_values())
assert (d.ns>0).all() and (d.bytes>=0).all()
rows=[]
for (fork,phase),g in d[(d.trial>=2)&d.phase.isin(['base','idle'])].groupby(['fork','phase']):
    mat=g.pivot(index=['n','trial'],columns='arm',values='ns')
    gains=(mat[0]-mat[1]).groupby('n').median().values
    fit=isotonic_regression(gains).x
    crossing=np.interp(0,fit,grid) if fit[0]<0<fit[-1] else (np.inf if fit[-1]<=0 else -np.inf)
    for n,r in g.groupby('n'):
        a=r.groupby('arm').median(numeric_only=True)
        rows.append((fork,phase,n,crossing,a.loc[0,'ns']/1e6,a.loc[1,'ns']/1e6,a.loc[0,'bytes'],a.loc[1,'bytes']))
p=pd.DataFrame(rows,columns=['fork','phase','n','cross','default_ms','packed_ms','default_bytes','packed_bytes'])
p.to_csv('phase-summary.csv',index=False,float_format='%.6f')
print(p[p.n==28].groupby('phase').median().to_string())
print(p[p.n==28].pivot(index='fork',columns='phase',values=['cross','packed_bytes','packed_ms']).round(4))
diff=p.pivot(index=['fork','n'],columns='phase',values='packed_bytes')
print('bytes, late minus early', (diff.idle-diff.base).describe())
