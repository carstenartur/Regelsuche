"""Fresh JVM holdout, one operation per process."""
import json
import sys
from pathlib import Path
from statistics import median
from analyze import names,versions,read,write

if '--extract' in sys.argv:
    rows=[]
    for v in versions:
        for seed in range(9301,9304):
            for r in json.loads(Path(f'{v}/check{seed}.json').read_text()):
                p=r['params']
                assert int(p['seed'])==seed and r['mode']=='ss' and r['warmupIterations']==0
                assert r['forks']==r['measurementIterations']==1 and r['primaryMetric']['scoreUnit']=='us/op'
                rows.append([v,seed,p['name'],p['calls'],r['primaryMetric']['score']])
    write('checks.csv','jdk seed encoder calls us',rows)
raw=read('checks.csv')
t={(int(v),int(s),n,int(k)):float(us) for v,s,n,k,us in raw}
assert len(t)==len(raw)==36
for v in versions:
    for k in (12288,16384,20480):
        a,b=[[t[v,s,n,k]/1000 for s in range(9301,9304)] for n in names]
        print(v,k,round(median(a)),round(median(b)),sum(x>y for x,y in zip(a,b)))
