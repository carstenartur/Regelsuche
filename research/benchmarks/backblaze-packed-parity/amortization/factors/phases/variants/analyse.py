"""Run in the data directory. Requires Python 3, pandas and NumPy."""
import gzip
import json
from pathlib import Path
import numpy as np
import pandas as pd

variants=['default','old','counts','scratch','cache','all','cold']
lengths=np.array([1,2,3,4,6,8,12,16,24,28,32,40,48,64])
def read(suite):
    rows=[]
    blocks=3 if suite=='gc' else 10
    for d in json.load(gzip.open(suite+'.json.gz')):
        v=d['params']['variant']
        b=d['block']
        m=d['primaryMetric']
        r=np.array(m['rawData'])
        assert d['jmhVersion']=='1.37' and d['forks']==1 and d['threads']==1
        assert m['scoreUnit']=='us/op' and np.all(r>0) and np.isclose(r.mean(),m['score'])
        assert d['jdkVersion']=='25.0.5.1'
        if suite in ('results','changing'):
            assert d['mode']=='ss' and d['warmupIterations']==140 and r.shape==(1,168)
            for i,ns in enumerate(r[0],140):
                n=lengths[(5*(i%14)+i//14+b)%14]
                rows.append(dict(variant=v,block=b,n=n,sweep=i//14-10,ms=ns/1000))
        else:
            assert d['mode']=='avgt' and r.shape==(1,6) and d['params']['calls']=='28'
            assert d['warmupIterations']==5 and d['warmupTime']==d['measurementTime']==('300 ms' if suite=='gc' else '500 ms')
            row=dict(variant=v,block=b,ms=r.mean()/1000)
            if suite=='gc':
                alloc=d['secondaryMetrics']['gc.alloc.rate.norm']
                assert alloc['scoreUnit']=='B/op'
                row.update(bytes_op=alloc['score'],collections=d['secondaryMetrics']['gc.count']['score'])
            rows.append(row)
    data=pd.DataFrame(rows)
    dims={'variant':['default','old','all'] if suite=='changing' else variants,'block':range(blocks)}
    if suite in ('results','changing'): dims.update(n=lengths,sweep=range(12))
    idx=pd.MultiIndex.from_product(dims.values(),names=list(dims))
    assert data.set_index(list(dims)).index.sort_values().equals(idx.sort_values())
    return data

def save(df,name):
    df.to_csv(name+'.csv',index=False,float_format='%.7f')

def cutoff(gains):
    # First measured length with a strict majority win at this and all larger lengths.
    majority=(gains>0).sum(axis=-2)>5
    stable=np.logical_and.accumulate(majority[...,::-1],axis=-1)[...,::-1]
    return np.where(stable.any(axis=-1),lengths[np.argmax(stable,axis=-1)],np.inf)

def grid(suite='results'):
    prefix='changing-' if suite=='changing' else ''
    g=read(suite)
    pivot=g.groupby(['block','n','variant']).ms.median().unstack()
    save(pivot.reset_index(),prefix+'grid')
    sample=np.random.default_rng(411).integers(0,10,(20000,10))
    old=(pivot.default-pivot.old).unstack().values
    old_boot=cutoff(old[sample])
    summaries=[]
    curves=[]
    for v in (['old','all'] if suite=='changing' else variants[1:]):
        gains=(pivot.default-pivot[v]).unstack().values
        estimate=cutoff(gains)
        boot=cutoff(gains[sample])
        lo,hi=np.percentile(boot,[2.5,97.5],method='inverted_cdf')
        # Do not impute a finite crossing for a resample with no persistent win.
        paired=np.isfinite(old_boot)&np.isfinite(boot)
        delta=boot[paired]-old_boot[paired]
        shift_low,shift_high=np.percentile(delta,[2.5,97.5],method='inverted_cdf')
        summaries.append(dict(variant=v,first=estimate,low=lo,high=hi,unresolved=np.mean(~np.isfinite(boot)),
                              shift=estimate-cutoff(old),shift_low=shift_low,shift_high=shift_high,
                              paired_resamples=paired.sum()))
        for n,vals in zip(lengths,gains.T):
            curves.append(dict(variant=v,n=n,wins=(vals>0).sum(),median_gain_ms=np.median(vals)))
    a=pd.DataFrame(summaries)
    c=pd.DataFrame(curves)
    print(a.to_string(index=False))
    print(c.pivot(index='variant',columns='n',values='wins').to_string())
    save(a,prefix+'cutoffs')
    save(c,prefix+'curves')

def fixed():
    df=read('fixed')
    save(df,'fixed-forks')
    p=df.pivot(index='block',columns='variant',values='ms')
    sample=np.random.default_rng(412).integers(0,10,(50000,10))
    rows=[]
    for v in variants:
        row=dict(variant=v,ms=p[v].mean(),median_ms=p[v].median())
        for ref in ('default','old'):
            diff=(p[ref]-p[v]).values
            lo,hi=np.percentile(diff[sample].mean(axis=1),[2.5,97.5])
            row.update({ref+'_wins':sum(diff>0),ref+'_gain':diff.mean(),ref+'_low':lo,ref+'_high':hi,
                        ref+'_pct':100*diff.mean()/p[ref].mean()})
        rows.append(row)
    a=pd.DataFrame(rows)
    save(a,'times')
    contrasts=[]
    for base,new in [('counts','cold'),('cache','all'),('cold','all')]:
        gain=(p[base]-p[new]).values
        lo,hi=np.percentile(gain[sample].mean(axis=1),[2.5,97.5])
        contrasts.append(dict(base=base,new=new,gain_ms=gain.mean(),low=lo,high=hi,wins=sum(gain>0)))
    save(pd.DataFrame(contrasts),'contrasts')
    print(a.round(3).to_string(index=False))

def memory():
    g=read('gc')
    save(g,'gc-forks')
    p=g.groupby('variant').bytes_op.agg(['median','min','max']).reindex(variants)
    p['saved_pct']=100*(1-p['median']/p.loc['old','median'])
    a=p.join(pd.read_csv('footprint.csv').set_index('variant'),validate='one_to_one')
    assert a.notna().all().all() and (a.loc[['cache','all','cold'],'full_entries']==256).all()
    save(a.reset_index(),'memory')
    print(a.round(2).to_string())

if __name__=='__main__':
    grid()
    if Path('changing.json.gz').is_file(): grid('changing')
    if Path('fixed.json.gz').is_file(): fixed()
    if Path('gc.json.gz').is_file(): memory()
