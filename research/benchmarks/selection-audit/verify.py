import pandas as pd,numpy as np
x=pd.read_csv('selections.csv')
z=pd.read_csv('pool.csv')
assert not x.duplicated(['split','variant']).any()
assert (x.groupby('split').variant.count()==7).all()
assert np.allclose(z.total,z.fit+z.valid)
for k,u in x.groupby('split'):
    w=z[z.split==k]
    r=u.set_index('variant')
    base=r.loc['portfolio','index']
    l=w[w.model=='learned']['index'].tolist()
    pair=w[w['index'].isin([base]+l)]
    for v,t,metric in [('portfolio',w[w.model!='learned'],'valid'),('control',pair,'valid'),('pair',pair,'total'),('pool',w[w.model!='learned'],'total'),('allrows',w,'total'),('fitonly',w,'fit')]:
        i=r.loc[v,'index']
        assert np.isclose(t[t['index']==i][metric].item(),t[metric].min(),rtol=1e-10)
print('split count',x.split.nunique(),'candidates',len(z),'overruns',x.loc[x.cpu>45,'split'].unique())
d=x[(x.cpu<=45)&~x.split.isin(['gas-2013','gas-2014'])]
g=d.groupby(['panel','dataset','variant'])[['sse','n','absolute']].sum()
a=np.sqrt(g.sse/g.n).unstack()
for v in ['first','portfolio','pair','pool','allrows','fitonly']:a['pct_'+v]=100*(a[v]/a.control-1)
a['within']=100*(a.pool/a.portfolio-1)
print(a[['control','pair','allrows','pct_pair','pct_allrows','within']].round(4).to_string())
a.to_csv('results.csv')
for p,t in a.groupby(level=0):
 print(p)
 for v in ['pct_pair','pct_allrows','within','pct_fitonly']:
    print(v,sum(t[v]<-1e-9),sum(abs(t[v])<1e-9),sum(t[v]>1e-9),round(t[v].median(),3))
print(d[d.variant=='control'].groupby('panel').agg({'n':'sum','split':'size','learned':'sum','cpu':'mean'}))
