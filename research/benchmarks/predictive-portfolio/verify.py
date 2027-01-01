import pandas as pd,numpy as np
from pathlib import Path
df=pd.read_csv('measurements.csv')
assert not df.duplicated(['name','arm']).any() and df.cpu.between(0,45).all()
assert df.groupby('arm').size().to_dict()==dict(old=97,new=97,reserve=61,extra=15,forest=15,ridge=15,hist=15)
assert set(df[df.arm=='reserve'].name)==set(df[(df.arm=='old')&(df.dataset!='law')].name)
assert set(df[df.arm=='old'].name)==set(df[df.arm=='new'].name)
assert np.isfinite(df[['absolute','sse','cpu']]).all().all()
def rmse(g):return np.sqrt(g.sse.sum()/g.n.sum())
extra=['diabetes','linnerud','petal']
ref=pd.read_csv('references.csv').set_index('dataset')
summary=[]
for d,t in df[df.dataset!='law'].groupby('dataset'):
    t=t[~t.name.isin(['gas-2013','gas-2014'])]
    n=t[t.arm=='old'].name.nunique()
    refscore=min(rmse(u) for a,u in t.groupby('arm') if a in ['ridge','extra','forest','hist']) if d in extra else ref.loc[d,'ref_rmse']
    scores={a:rmse(u) for a,u in t.groupby('arm') if len(u)==n}
    scores.setdefault('reserve',float('nan'))
    summary.append(dict(dataset=d,reference=refscore,**scores))
a=pd.DataFrame(summary).set_index('dataset')
a['gain']=100*(1-a.reserve/a.old)
a['vsReference']=100*(1-a.reserve/a.reference)
assert a[['old','new','reserve','reference']].notna().all().all()
a.to_csv('comparison.csv')
print(a[['old','new','reserve','reference','gain','vsReference']].round(5).to_string())
print(df.groupby('arm').cpu.agg(['count','mean','max']))
print(df[df.winner=='fallback'][['name','arm','winner']])
b=df.pivot(index='name',columns='arm',values='sse')
c=b.dropna(subset=['reserve','new'])
print('profiles',len(c),sum(c.reserve<c.new),sum(c.reserve>c.new),sum(df.profiles))
for panel in (a.drop(extra),a.loc[extra]):
 print('better/equal/worse',sum(panel.gain>0),sum(panel.gain==0),sum(panel.gain<0),'median',panel.gain.median(),'beats ref',sum(panel.vsReference>0))
law=b[b.index.str.startswith('law')].groupby(lambda x:x[:6])[['old','new']].mean().div(128).pow(.5)
print(law)
law.to_csv('laws.csv')
