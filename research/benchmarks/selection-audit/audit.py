from pathlib import Path
import pandas as pd, numpy as np
x=pd.read_csv('selections.csv')
a=pd.read_csv('results.csv')
p=pd.read_csv('pool.csv')
print('max CPU',x.cpu.max(), 'mean',x.cpu.mean(), 'timeouts',x[x.variant=='pair'].cut.sum())
for tag,g in a.groupby('panel'):
 print(tag)
 for k in ['pct_first','pct_fitonly','pct_allrows','pct_pair','within']:
    print(k,(g[k]<-1e-8).sum(),(g[k].abs()<=1e-8).sum(),(g[k]>1e-8).sum(),round(g[k].median(),3))
 for m in ['sse','absolute']:
    q=x[~x.split.isin(['gas-2013','gas-2014']) & (x.panel==tag)].pivot(index='split',columns='variant',values=m)
    print(m,'splits',sum(q.pair<q.control),sum(q.pair==q.control),sum(q.pair>q.control))
print('pair vs portfolio')
v=100*(a.pair/a.portfolio-1)
print(sum(v<0),sum(v==0),sum(v>0),v.median())
print('pooled',a[['pct_pair','pct_allrows','pct_fitonly']].median())
print('selected',x[x.variant=='pair'].groupby('panel').model.apply(lambda g:sum(g=='learned')))
print('profile',p.model.str.startswith('profile/').sum())
print('rank distribution', x[x.variant=='portfolio'].model.str.split('/').str[0].value_counts())
print('first-rank portfolio changes',sum(x[x.variant=='portfolio']['index']!=0))
print(x[(x.split=='trees-3')][['variant','model','fit','valid','sse']])
