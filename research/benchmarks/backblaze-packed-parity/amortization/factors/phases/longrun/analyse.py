"""From data/, run python3 ../analyse.py. Requires pandas and NumPy."""
import json
import gzip
from pathlib import Path
import numpy as np
import pandas as pd

def read(name,blocks,grid,ms):
    objects=json.load(gzip.open(name+'.json.gz'))
    records=[]
    for d in objects:
        v=np.array(d['primaryMetric']['rawData'])
        assert v.shape==(1,6) and np.all(v>0) and np.isclose(v.mean(),d['primaryMetric']['score'])
        assert d['primaryMetric']['scoreUnit']=='us/op' and d['jmhVersion']=='1.37'
        assert d['warmupIterations']==5 and d['measurementIterations']==6 and d['forks']==1
        assert d['warmupTime']==d['measurementTime']==f'{ms} ms'
        m=d['secondaryMetrics']
        assert ('gc.alloc.rate.norm' in m)==(name=='gc')
        rec=dict(n=int(d['params']['calls']),arm=d['params']['arm'],block=d['block'],
                 mean_ms=v.mean()/1000,early_ms=v[0,:3].mean()/1000,late_ms=v[0,3:].mean()/1000)
        if name=='gc':
            assert m['gc.alloc.rate.norm']['scoreUnit']=='B/op'
            rec.update(bytes_op=m['gc.alloc.rate.norm']['score'],collections=m['gc.count']['score'])
        records.append(rec)
    df=pd.DataFrame(records)
    expected=pd.MultiIndex.from_product([grid,['default','packed'],range(blocks)],names=['n','arm','block'])
    assert df.set_index(expected.names).index.sort_values().equals(expected.sort_values())
    df.to_csv(name+'-forks.csv',index=False,float_format='%.7f')
    return df

def interval(values):
    draws=rng.choice(values,(50000,len(values))).mean(axis=1)
    return np.percentile(draws,[2.5,97.5])

def timing():
    df=read('timing',10,[28,32,48,64],500)
    if Path('midpoint.json.gz').is_file():
        df=pd.concat([df,read('midpoint',10,[40],500)],ignore_index=True)
    rows=[]
    for n,g in df.groupby('n'):
        p=g.pivot(index='block',columns='arm',values='mean_ms')
        diff=p.default-p.packed
        lo,hi=interval(diff.values) if n!=40 else np.percentile(np.random.default_rng(413).choice(diff.values,(50000,10)).mean(axis=1),[2.5,97.5])
        naive=p.default.mean()
        fast=p.packed.mean()
        loo=(diff.sum()-diff)/9
        row=dict(n=n,default_ms=naive,packed_ms=fast,gain_ms=diff.mean(),low=lo,high=hi,
                 pct=100*diff.mean()/naive,wins=int((diff>0).sum()),median_ms=diff.median(),
                 default_first_ms=diff.iloc[::2].mean(),packed_first_ms=diff.iloc[1::2].mean(),
                 loo_min=loo.min(),loo_max=loo.max())
        for half in ['early_ms','late_ms']:
            h=g.pivot(index='block',columns='arm',values=half)
            row[half]=(h.default-h.packed).mean()
        rows.append(row)
    result=pd.DataFrame(rows)
    print(result.round(4).to_string(index=False))
    result.to_csv('summary.csv',index=False,float_format='%.7f')
    utilization('stat.txt',80)
    if Path('midpoint-stat.txt').is_file():
        utilization('midpoint-stat.txt',20)

def utilization(file,runs):
    lines=open(file).read().splitlines()
    cpus=[s.split()[0] for s in lines[:2]]
    assert len(set(cpus))==2 and len(lines)==2*(runs+1) and all(s.split()[0]==cpus[i%2] for i,s in enumerate(lines))
    ticks=np.array([list(map(int,l.split()[1:9])) for l in lines]).reshape(runs+1,2,8)
    delta=np.diff(ticks,axis=0).sum(axis=1)
    steal=100*delta[:,7]/delta.sum(axis=1)
    print('steal % min/median/max',np.percentile(steal,[0,50,100]))

def allocations():
    g=read('gc',3,[28,64],300)
    print(g.groupby(['n','arm']).bytes_op.agg(['min','median','max']).round(2))
    t=pd.read_csv('thread.csv.gz')
    keys=pd.MultiIndex.from_product([range(3),['default','packed','reuse'],[1,28,64],range(192)],
                                  names=['block','arm','n','trial'])
    assert t.set_index(keys.names).index.sort_values().equals(keys.sort_values())
    assert (t.bytes>=0).all()
    med=t.groupby(['n','arm','block']).bytes.median().unstack('arm')
    med['build']=med.packed-med.reuse
    print(med.to_string())
    med.to_csv('thread-medians.csv')
    s=pd.read_csv('samples.csv.gz')
    assert set(s.block)=={0,1,2} and s['stack'].str.contains('qualification.Series::series@',regex=False).all()
    s['site']=s['stack'].str.split('|',regex=False).str[0]
    s['path']=np.select([s['stack'].str.contains(k,regex=False) for k in [
        'SharedByteXor::bestPair@','SharedByteXor::compile@','PackedParityPlan::prepare@','PackedParityPlan::encode@']],
        ['bestPair','compile (other)','prepare (other)','encode'],default='other')
    # At recording start the first event can include bytes from earlier activity.
    # Preserve all raw events and report the sensitivity to this boundary.
    first=s.groupby('block').cumcount()==0
    boundary=s[first][['block','weight','path']].copy().set_index('block')
    check=pd.read_csv('boundary-check.csv').set_index('block')
    assert (boundary.weight==check.first_weight).all() and (s.groupby('block').size()==check['count']).all()
    boundary['raw_sum']=s.groupby('block').weight.sum()
    boundary['after_first']=s[~first].groupby('block').weight.sum()
    boundary['expected']=med.loc[28].packed*1600
    boundary['deviation_pct']=100*(boundary.after_first/boundary.expected-1)
    boundary.to_csv('boundary.csv',float_format='%.6f')
    print(boundary.to_string())
    raw=s.groupby(['block','path']).weight.sum().reset_index()
    raw['raw_pct']=100*raw.weight/raw.groupby('block').weight.transform('sum')
    s=s[~first]
    r=s.groupby(['block','path']).weight.agg(['size','sum']).reset_index()
    r['pct']=100*r['sum']/r.groupby('block')['sum'].transform('sum')
    r=r.merge(raw[['block','path','raw_pct']],on=['block','path'],how='outer').fillna(0)
    print(r.to_string(index=False))
    print(s.groupby('site').weight.sum().nlargest(8))
    r.to_csv('sites.csv',index=False,float_format='%.6f')

if __name__=='__main__':
    rng=np.random.default_rng(411)
    timing()
    allocations()
