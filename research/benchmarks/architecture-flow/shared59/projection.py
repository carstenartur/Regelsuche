"""Offline diagnostic only. Never expose the projection or reference to search."""
import csv
from collections import Counter
import numpy as np
from itertools import combinations_with_replacement

rows=[]
for r,s in zip(csv.DictReader(open('details.csv')),csv.DictReader(open('losses.csv')),strict=True):
    assert r['dataset']==s['dataset']
    if s['vs11']!='-': continue
    d=r['dataset']
    a=np.loadtxt('data/'+d+'.csv',delimiter=',')
    x,y=a[:,:-1],a[:,-1]
    z=(x-x.mean(0))/np.where(x.std(0)>0,x.std(0),1)
    terms=[np.ones(len(y))]
    for degree in range(1,6):
        for p in combinations_with_replacement(range(x.shape[1]),degree):
            terms.append(np.prod(z[:,p],axis=1))
    design=np.column_stack(terms)
    u,sigma,_=np.linalg.svd(design,full_matrices=False)
    def residual(threshold):
        q=u[:,sigma>threshold*sigma[0]]
        return np.linalg.norm(y-q@(q.T@y))/np.sqrt(len(y))
    relative=np.finfo(float).eps*max(design.shape)
    error=residual(relative)
    tol=float(r['tol'])
    target=float(s['best11'])
    archive=min(float(e) for stage,e,*_ in csv.reader(open('new/rs/'+d+'.tsv'),delimiter='\t') if stage.startswith('polynomial/'))
    rows.append(dict(dataset=d,rank=int(sum(sigma>relative*sigma[0])),columns=len(terms),projection=error,
        tol=tol,polynomial=archive,java_match=abs(archive-error)<=tol,selected=r['new'],best11=target,
        outside=error>target+tol,stable=all(residual(t)>target+tol for t in (relative/10,relative*10))))
with open('projection.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
    w.writeheader();w.writerows(rows)
print(Counter((a['java_match'],a['outside'],a['stable']) for a in rows))
