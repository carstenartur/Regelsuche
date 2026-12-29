from pathlib import Path
import numpy as np
import pandas as pd
import json
from scipy.optimize import isotonic_regression
from scipy.stats import theilslopes

def crossings():
    rows=[]
    for mode in ('original','trace','plain','demand','touch'):
        d=pd.read_csv(mode+'.csv.gz')
        expect=pd.MultiIndex.from_product([range(100,108),['base','flush','sham','idle','load'],
            range(8),[8,16,24,28,32,40,48,80],[0,1]], names=['fork','phase','trial','n','arm'])
        assert d.set_index(expect.names).index.sort_values().equals(expect.sort_values())
        assert (d.ns>0).all() and (d.arm==(d.pos^(d.trial%2))).all()
        for (fork,phase),x in d[d.trial>=2].groupby(['fork','phase']):
            p=x.pivot(index=['n','trial'],columns='arm',values='ns')/1e6
            gain=(p[0]-p[1]).groupby('n').median()
            y=isotonic_regression(gain.values).x
            cross=np.interp(0,y,gain.index) if y[0]<0<y[-1] else (np.inf if y[-1]<=0 else -np.inf)
            slope,offset,*_=theilslopes(gain.values,gain.index,method='joint')
            at=p.loc[28].median()
            minor=x[x.arm==1].minor.median() if 'minor' in x else np.nan
            rows.append((mode,fork-100,phase,cross,at[0],at[1],-offset,slope*1000,minor))
    r=pd.DataFrame(rows,columns=['mode','block','phase','cross','default_ms','packed_ms','fixed_ms','saving_us','minor'])
    r.to_csv('crossings.csv',index=False,float_format='%.6f')
    print(r[r.phase.isin(['base','idle'])].groupby(['mode','phase']).median().round(3).to_string())
    print('outside grid',r[~np.isfinite(r.cross)][['mode','block','phase']].values)
    for mode,t in r.groupby('mode'):
        p=t.pivot(index='block',columns='phase',values='cross')
        print(mode,'late - early',np.round((p.idle-p.base).values,1))

def diagnose():
    rows=[]
    for mode in ('trace','plain'):
        d=pd.read_csv(mode+'-events.csv.gz')
        log=pd.read_csv(mode+'-jit.csv.gz')
        raw=pd.read_csv(mode+'.csv.gz')
        for run,x in d.groupby('run'):
            a=x[x.kind=='study.Arm'].sort_values('start_ns')
            assert len(a)==800
            measured=a[a.trial>=0]
            m=raw[raw.fork==100+int(run.split('-')[1])]
            assert (measured[['phase','trial','n','arm']].values==m[['phase','trial','n','arm']].values).all()
            assert ((measured.end_ns-measured.start_ns).values>=m.ns.values).all()
            base=measured.start_ns.min()
            late=a[a.phase.isin(['idle','load'])].start_ns.min()
            end=a.end_ns.max()
            de=x[x.kind=='jdk.Deoptimization']
            path=de[de['stack'].str.contains('qualification.Factors::time',na=False)]
            gc=x[x.kind=='jdk.GarbageCollection']
            comp=x[x.kind=='jdk.Compilation']
            codec=comp[comp.method.str.contains(r'^(?:de\.regelsuche\.|com\.backblaze\.|qualification\.PackedCodingLoop)')]
            ids=set(log[log.run==run].id)
            assert set(codec.id)<=ids
            hot=codec[(codec.level==4)&(codec.reason=='false')&(codec.action=='true')&
                codec.method.str.contains('SharedByteXor::compile|PackedParityPlan::encode|PackedParityPlan::prepare|InputOutputByteTableCodingLoop::codeSomeShards')]
            assert hot.method.nunique()==4
            def overlaps(z):
                return ((z.start_ns<end)&(z.end_ns>=late)).sum()
            rows.append([run,base/1e6,late/1e6,end/1e6,len(comp),len(codec),len(de),len(path),
                path.start_ns.max()/1e6,hot.end_ns.max()/1e6,len(gc),overlaps(gc),overlaps(comp),
                overlaps(codec),overlaps(path),overlaps(de),overlaps(hot)])
    z=pd.DataFrame(rows,columns='run base_ms late_ms end_ms compilations codec deopts path last_path_ms last_hot_ms gc late_gc late_comp late_codec late_path late_deopts late_hot'.split())
    z.to_csv('diagnostics.csv',index=False,float_format='%.6f')
    print(z.round(1).to_string(index=False))
    print(z.sum(numeric_only=True).round(2))

if __name__=='__main__':
    diagnose()
    crossings()

def jmh():
    data=json.loads(Path('jmh.json').read_text())
    forks=[]
    for d in data:
        assert d['primaryMetric']['scoreUnit']=='us/op'
        r=np.array(d['primaryMetric']['rawData'])
        assert r.shape==(5,6) and np.isfinite(r).all()
        assert np.isclose(r.mean(),d['primaryMetric']['score'])
        for i,v in enumerate(r):
            forks.append((int(d['params']['calls']),d['params']['arm'],i,v.mean()/1000))
    df=pd.DataFrame(forks,columns=['n','arm','fork','ms'])
    df.to_csv('jmh-forks.csv',index=False,float_format='%.7f')
    rng=np.random.default_rng(411)
    result=[]
    for n,g in df.groupby('n'):
        x,y=[g[g.arm==a].ms.values for a in ('default','packed')]
        sims=[rng.choice(v,(20000,5)).mean(axis=1) for v in (x,y)]
        lo,hi=np.percentile(sims[0]-sims[1],[2.5,97.5])
        result.append((n,x.mean(),y.mean(),x.mean()-y.mean(),lo,hi))
    z=pd.DataFrame(result,columns=['n','default_ms','packed_ms','gain_ms','low','high'])
    assert z.n.tolist()==[16,24,28,32,48,64]
    print(z.round(4).to_string(index=False))
    z.to_csv('jmh-summary.csv',index=False,float_format='%.7f')

if __name__=='__main__':
    jmh()
