"""Pair only complete final predictions on the same fit/evaluation matrices."""
import math, statistics, hashlib, sys
from pathlib import Path
from collections import defaultdict

def load(*paths):
    rows={}
    for path in paths:
        for f in sorted(Path(path).glob('batch*.tsv')):
            for line in f.read_text().splitlines():
                if line.startswith('[0.001s][warning][perf,memops]'): continue
                a=line.split('\t')
                assert len(a) in (32,41,42,45) and a[1]=='COMPLETED' and a[0] not in rows,(f,a[:2])
                assert 0<=int(a[2])<=20000000 and 0<=int(a[3])<=20000000,(a[0],a[2:4])
                if Path(path).name.startswith('signal'):
                    assert len(a)==45 and 0<=int(a[42])<=100000 and 0<=int(a[41])<=1800000
                    assert int(a[42])+int(a[32])<=int(a[2])
                    assert not int(a[41]) or int(a[43])>=7
                rows[a[0]]=a
    return rows

def hit(a):
    return int(a[12])==0 and int(a[13])==0
def err(a):
    x=float(a[14])
    return x if math.isfinite(x) else math.inf
arms=['base','spare','next','signal']
groups=defaultdict(list)
matrices={}
def panel(name,suffix):
    paths=Path(name+'.list').read_text().splitlines()
    ids={row.split('\t')[0] for row in paths}
    assert len(ids)==len(paths)
    data=[]
    for arm in arms:
        if '--rerun' in sys.argv:
            a=load('rerun/'+arm+suffix)
            assert a.keys()==ids
        elif name in ('external','validation') or arm=='signal':
            a=load(('signalFinal' if arm=='signal' and name!='validation' else arm)+suffix)
            if '--partial' not in sys.argv: assert a.keys()==ids,(arm,suffix,len(a))
        else:
            if name=='standard': a=load(arm)
            else:
                a=load(arm+'Replica',arm+'Holdback',arm+'Wide')
                a.update({k:v for k,v in load('base2' if arm=='base' else arm).items() if k.startswith('blind/')})
            if '--partial' not in sys.argv: assert ids<=a.keys()
        data.append(a)
    for row in paths:
        key,train,test=row.split('\t')
        if any(key not in a for a in data):continue
        fingerprint=tuple(hashlib.sha256(Path(p).read_bytes()).digest() for p in (train,test))
        assert matrices.setdefault(key,fingerprint)==fingerprint
        g=train.split('/')[0]
        if g=='freshfm':g='FM-'+name
        elif g not in ('history','blind','replica','holdback','external','validation'):g='previous'
        pair=tuple(a[key] for a in data)
        groups[g].append(pair)
        if g not in ('history','previous'):groups[g+'/'+key.split('/')[-1].rsplit('-',1)[0]].append(pair)
        if g in ('blind','replica','holdback'):groups['development'].append(pair)

panel('standard','')
panel('expanded','Wide')
panel('external','External')
panel('validation','Validation')
if '--partial' not in sys.argv:
    assert len(matrices)==len(set(f[0] for f in matrices.values()))==1100
    assert sum(len(groups[k]) for k in ['history','previous','FM-standard','FM-expanded','development','external','validation'])==1160
print('sample n base spare fixed adaptive wins losses vsSpareWins vsSpareLosses vsFixedWins vsFixedLosses better worse medianBase medianAdaptive genBase genSpare genFixed genAdaptive fitBase fitSpare fitFixed fitAdaptive reserved early probeCost'.replace(' ','\t'))
for g,rows in groups.items():
    cols=list(zip(*rows))
    a,b=cols[0],cols[3]
    counts=[sum(map(hit,c)) for c in cols]
    deltas=[]
    for c in cols[:3]:
        deltas.extend([sum(not hit(x) and hit(y) for x,y in zip(c,b)),sum(hit(x) and not hit(y) for x,y in zip(c,b))])
    changed=[sum(err(x)>err(y)*1.01+1e-8 for x,y in zip(u,v)) for u,v in [(a,b),(b,a)]]
    print(g,len(rows),*counts,*deltas,*changed,*[f'{statistics.median(map(err,c)):.7g}' for c in [a,b]],
          *[sum(int(x[k]) for x in c) for k in [2,3] for c in cols],
          sum(int(x[41])>0 for x in b),sum(int(x[44]) for x in b),sum(int(x[42]) for x in b),sep='\t')
