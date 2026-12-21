"""Summarize all three experiments. Requires Python, numpy, pandas, scipy."""
import sys
import math
from pathlib import Path
import numpy as np
import pandas as pd
from scipy.stats import spearmanr

root = Path(sys.argv[1])
def read(name):
    f = root/(name+'.csv')
    return pd.read_csv(f if f.exists() else str(f)+'.gz')

def check(ok):
    if not ok:
        raise ValueError('Missing or inconsistent records')

keys = ['jdk','mode','fork','size']
d = read('raw')
f = read('fit')
check(len(f)==55 and not f.duplicated(keys).any())
check(len(d)==15*864+10*400 and d.ns.gt(0).all())
check(not d.duplicated(keys+['phase','pool','n','trial','arm']).any())
for k,g in d.groupby(keys):
    check(len(g[g.phase=='fit'])==56 and len(g[g.phase=='start'])==8)
    check(len(g[g.phase=='test'])==(336 if k[-1]==4096 else 168))
    fit = g[g.phase=='fit'].pivot(index=['n','trial'],columns='arm',values='ns')
    diff = (fit[0]-fit[1]).groupby('n').median()
    slope = np.median([(diff[b]-diff[a])/(b-a) for a in diff.index for b in diff.index if b>a])
    cost = np.median(diff.index*slope-diff.values)
    cutoff = max(1,math.floor(cost/slope)+1) if slope>0 else 2147483647
    check(cutoff==f.set_index(keys).loc[k,'cutoff'])

test = d[d.phase=='test'].copy()
time = test.pivot(index=keys+['pool','n','trial'],columns='arm',values='ns')
check(time.notna().all().all())
time['saving'] = time[0]-time[1]
g = time.groupby(keys+['pool','n']).median().reset_index().merge(f,on=keys,validate='many_to_one')
g['fixed'] = g['size'].map({1024:128,4096:28,16384:6})
g['gain'] = ((g.n>=g.cutoff).astype(int)-(g.n>=g.fixed).astype(int))*g.saving
g['error'] = ((g.n>=g.cutoff)!=(g.saving>0)).astype(int)
g['fixed_error'] = ((g.n>=g.fixed)!=(g.saving>0)).astype(int)
g['oracle'] = np.where(g.fixed_error,g.saving.abs(),0)
g['residual'] = abs(g.saving-(g.rate*g.n-g.cost))
g['stock'] = g[0]/g.n
g['packed'] = g[1]/g.n
g['warm_ratio'] = g[0]/g[1]
g['win'] = g.saving>0
g.to_csv(root/'choices.csv',index=False)
rows = []
for k,u in g.groupby(keys+['pool']):
    check(len(u)==14)
    charge = u.wall_ns.iloc[0]
    gain = u.gain.mean()
    rows.append([*k,charge/1e6,u.cutoff.iloc[0],gain/1000,
                 math.floor(charge/gain)+1 if gain>0 else None,
                 u.error.sum(),u.fixed_error.sum(),u.residual.mean()/1e6,u.oracle.mean()/1000])
s = pd.DataFrame(rows,columns=keys+['pool','ms','cutoff','gain_us','payback','wrong','fixed_wrong','mae','ceiling_us'])
s.to_csv(root/'payback.csv',index=False)
normal = s.query("mode=='normal' and pool==1").copy()
print('Normal, single buffer set')
rng=np.random.default_rng(9987)
for size in [0,1024,4096,16384]:
    u=normal if not size else normal[normal['size']==size]
    means=u.groupby(['jdk','fork'])[['gain_us','ms']].mean().values.reshape(3,5,2)
    draws=means[np.arange(3)[None,:,None],rng.integers(0,5,(10000,3,5))].mean(axis=(1,2))
    print(size,'median/mean ms',u.ms.median(),u.ms.mean(),'gain us',u.gain_us.mean(),
          '95%',np.percentile(draws[:,0],[2.5,97.5]),'positive/tied/negative',
          (u.gain_us>0).sum(),(u.gain_us==0).sum(),(u.gain_us<0).sum(),
          'pooled N',math.floor(u.ms.mean()*1000/u.gain_us.mean())+1 if u.gain_us.mean()>0 else '-',
          'wrong',u.wrong.sum(),u.fixed_wrong.sum(),'oracle',u.ceiling_us.mean())
print('4 KiB mode contrasts')
print(s[s['size']==4096].groupby(['jdk','mode','pool'])[['cutoff','gain_us','wrong','fixed_wrong','mae']].mean())
x=d[(d['size']==4096)&(d.n==28)&(d.pool==1)&((d.phase=='test')|((d.phase=='start')&(d.trial==0)))]
print(x.groupby(['jdk','mode','phase','arm'])[['ns','jit_ms']].median())
print('Observed compilation during test')
print(test[test['size']==4096].groupby(['jdk','mode']).jit_ms.agg(['count','sum',lambda z:(z>0).sum()]))
hot=g.query("mode=='normal' and size==4096").pivot(index=['jdk','fork','n'],columns='pool',values=['stock','packed','saving'])
for name in ['stock','packed']:
    ratio=hot[name][128]/hot[name][1]
    print('Rotation ratio',name,ratio.median(),ratio.groupby(level=[0,1]).median().describe())
print('Changed decisions',((hot.saving[128]>0)!=(hot.saving[1]>0)).sum())
clock=test[test['mode']=='normal'].copy()
clock['pulse']=(clock.before_ns+clock.after_ns)/2
print('Clock proxy ns',clock.pulse.quantile([.05,.5,.95]))
for col in ['ns','pulse']:
    clock[col+'_rel']=clock[col]/clock.groupby(keys+['n','arm','pool'])[col].transform('median')
print('Within-case rank correlation',spearmanr(clock.ns_rel,clock.pulse_rel).statistic)
print('JIT normal groups')
print(g.query("size==4096 and pool==1 and n==28").groupby(['jdk','mode'])[['stock','packed','saving']].median())

tables=read('tables')
t=tables.pivot(index=['jdk','fork','pair'],columns='cold',values='ns')
check(len(t)==6015 and t.notna().all().all())
t['effect']=t[1]-t[0]
t['ratio']=t[1]/t[0]
print('Cache paired medians',t.median(),t.groupby(level=[0,1]).median().to_string())
th=read('threads')
check(len(th)==2178 and (th.derived==th.cpu-th.user).all() and (th.kernel>=0).all())
for count,u in th.groupby('count'):
    print('MXBean',count,len(u),'negative',sum(u.derived<0),'zero user',sum(u.user==0),
          'user step',np.gcd.reduce(u.user),'system share',u.kernel.sum()/u.cpu.sum(),
          'median abs error ns',(u.derived-u.kernel).abs().median())
    print(u.groupby('jdk')[['wall','cpu','user','derived','kernel']].median())
print('MX time decisions')
for col in ['wall','cpu','user']:
    v=th[th['count']==1].pivot(index=['jdk','fork','n','trial'],columns='arm',values=col)
    print(col,(v[0]>v[1]).sum(),(v[0]==v[1]).sum())
pages=read('pages')
check(len(pages)==216 and not pages.duplicated(['jdk','fork','touch','arm','trial']).any())
z=pages[pages.trial>=0].copy()
z['ms']=z.wall/80000000
z['sys_ms']=z.sys_us/80000
z['mx_sys_ms']=(z.cpu-z.user)/80000000
z['minflt']=z.minor/80
print('Heap pre-touch: per batch medians')
print(z.groupby(['touch','arm'])[['ms','sys_ms','mx_sys_ms','minflt','major']].median())
z=z.pivot(index=['jdk','fork','trial'],columns=['arm','touch'],values='ms')
print('Time saved by pre-touch')
for arm in [0,1]:
    change=(z[arm,0]-z[arm,1]).groupby(level=[0,1]).mean()
    print(arm,change.mean(),(change>0).sum())
for flag in [0,1]:
    margin=z[0,flag]-z[1,flag]
    print('Packed wins',flag,(margin>0).sum(),len(margin),margin.mean())
con=read('parallel')
check(len(con)==18 and not con.duplicated(['jdk','fork','workers']).any())
con['parallelism']=con.process/con.wall
con['fraction']=con.negative/(150*con.workers)
print('Parallel control')
print(con.groupby('workers')[['parallelism','fraction']].median())
print(con.groupby('workers')[['negative','zero']].sum())
clocks=read('clocks')
windows=read('windows')
check(len(clocks)==54 and len(windows)==1800 and windows.upper.ge(windows.lower).all())
print(clocks.groupby('clock').agg({'same':'sum','back':'sum','longest_ns':'max','max':'max'}))
print(clocks.groupby(['jdk','clock']).same.sum())
gap=np.maximum(0,np.maximum(windows.lower-windows.nano,windows.nano-windows.upper))
print('Outside raw bounds',int((gap>0).sum()),gap.max(),'ns')
print('Median and maximum bracket width (ns)',(windows.upper-windows.lower).median(),(windows.upper-windows.lower).max())
pairs=windows.pivot(index=['jdk','fork','trial'],columns='arm',values=['nano','lower','upper'])
print('Non-overlapping pairs',((pairs.lower[0]>pairs.upper[1])|(pairs.lower[1]>pairs.upper[0])).sum())
print('Winner changes',((pairs.nano[0]>pairs.nano[1])!=
      ((pairs.lower[0]+pairs.upper[0])>(pairs.lower[1]+pairs.upper[1]))).sum())
