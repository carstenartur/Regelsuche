import pandas as pd
import numpy as np
from scipy.optimize import isotonic_regression

def crossing(d):
    y=isotonic_regression(d.groupby('n').gain.median().values).x
    if y[-1]<=0: return np.inf
    if y[0]>=0: return -np.inf
    return np.interp(0,y,sorted(d.n.unique()))

rows=[]
for mode in ['trace','plain']:
    events=pd.read_csv(mode+'-events.csv.gz')
    data=pd.read_csv(mode+'.csv.gz')
    for run,x in events.groupby('run'):
        a=x[(x.kind=='study.Arm')&(x.trial>=0)].sort_values('start_ns').copy()
        a['ns']=data[data.fork==100+int(run[-1])].ns.values
        a['gc']=False
        for g in x[x.kind=='jdk.GarbageCollection'].itertuples():
            a.loc[(a.start_ns<=g.end_ns)&(a.end_ns>=g.start_ns),'gc']=True
        for phase in ('base','idle'):
            b=a[(a.phase==phase)&(a.trial>=2)]
            wide=b.pivot(index=['n','trial'],columns='arm',values='ns')
            wide['gain']=wide[0]-wide[1]
            wide['overlap']=b.groupby(['n','trial']).gc.any()
            clean=wide[~wide.overlap]
            assert clean.index.get_level_values('n').nunique()==8
            rows.append([run,phase,wide.overlap.sum(),crossing(wide.reset_index()),crossing(clean.reset_index())])
r=pd.DataFrame(rows,columns=['run','phase','gc_pairs','all','clean'])
r.to_csv('gc.csv',index=False,float_format='%.6f')
print(r.groupby([r.run.str[:-2],'phase']).agg({'gc_pairs':'sum','all':'median','clean':'median'}))
s=[]
for mode in ['demand','touch']:
    d=pd.read_csv(mode+'.csv.gz')
    assert (d.major==0).all()
    for (fork,phase),g in d[(d.trial>=2)&(d.arm==1)].groupby(['fork','phase']):
        s.append([mode,fork,phase,len(g),(g.minor>=50).sum(),(g.minor==0).sum(),g.minor.median()])
    if mode=='demand':
        t=d[(d.trial>=2)&(d.phase=='idle')&(d.arm==1)].copy()
        t['faults']=np.where(t.minor>=50,'many',np.where(t.minor==0,'none','other'))
        p=t.groupby(['fork','n','faults']).ns.median().unstack()
        print(p.count())
        if {'many','none'}<=set(p):
            u=(p.many-p.none).dropna()/1e6
            print('within idle',len(u),u.groupby('fork').median())
s=pd.DataFrame(s,columns=['mode','fork','phase','windows','many','none','median'])
s.to_csv('faults.csv',index=False)
print(s.groupby(['mode','phase'])[['windows','many','none']].sum())

c=pd.read_csv('crossings.csv')
p=c[c['mode'].isin(['demand','touch'])].pivot(index=['mode','block'],columns='phase',values='cross')
shift=(p.idle-p.base).unstack('mode')
shift['reduction']=shift.demand-shift.touch
shift.to_csv('shift.csv',float_format='%.6f')
print(shift.round(2))
rng=np.random.default_rng(411)
print('median reduction',shift.reduction.median(),np.percentile(np.median(rng.choice(shift.reduction,(20000,8)),axis=1),[2.5,97.5]))
