"""Exploratory grouped cross-validation, separate from the 59 full fits."""
from pathlib import Path
import numpy as np
from sklearn.ensemble import ExtraTreesRegressor
import csv, subprocess, os, json

source=Path(__file__).resolve().parent
prior=source.parent/'shared59'/'losses.csv'
names=[r['dataset'] for r in csv.DictReader(open(prior)) if r['vs11']=='-']
assert len(names)==25
path=Path('folds')
path.mkdir(exist_ok=True)
def load(name):
    a=np.loadtxt('data/'+name+'.csv',delimiter=',')
    return a[:,:-1],a[:,-1]
for name in names:
    x,y=load(name)
    unique,index=np.unique(x,axis=0,return_inverse=True)
    split=np.random.default_rng(42).permutation(len(unique))%5
    np.savetxt(path/name,split[index],fmt='%d')
subprocess.run(['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx710m','-cp',os.environ['CP'],
                'de.regelsuche.math.algorithms.scientific.HoldoutProbe',*names],check=True)
rows=[]
for name in names:
    x,y=load(name)
    f=np.loadtxt(path/name,dtype=int)
    pred=np.array(json.loads((path/(name+'.pred')).read_text()))
    mean=np.zeros_like(y)
    extra=np.zeros_like(y)
    for k in range(5):
        test=f==k
        mean[test]=y[~test].mean()
        extra[test]=ExtraTreesRegressor(n_estimators=24,random_state=42,n_jobs=1).fit(x[~test],y[~test]).predict(x[test])
    def error(v):return np.sqrt(np.mean((v-y)**2))
    rows.append(dict(dataset=name,mean=error(mean),partition=error(pred),extra=error(extra),tol=y.std()*1e-8))
with open('holdout.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n')
    w.writeheader();w.writerows(rows)
for key in ('mean','extra'):
    print(key,sum(r['partition']<r[key]-r['tol'] for r in rows),sum(r['partition']>r[key]+r['tol'] for r in rows))
