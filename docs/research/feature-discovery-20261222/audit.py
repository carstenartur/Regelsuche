"""Audit only post-selection. The generator never sees labels or historical predictions."""
import sys,json,math,csv,gzip,struct,re
from pathlib import Path
from collections import Counter
import numpy as np
from equations import submission_expression,predict
from symbol import work
from concurrent.futures import ProcessPoolExecutor

def matrix(path):
    b=Path(path).read_bytes()
    n,d=struct.unpack('>ii',b[:8])
    return np.frombuffer(b[8:],'>f8').reshape((n,d+1)).astype(float)

def export(k,s):
    y=matrix(k+'.train')[:,-1]
    a=matrix(k+'.external')
    text=submission_expression(re.sub(r'\bx(\d+)\b',r'x_\1',s),a.shape[1]-1)
    with np.errstate(all='ignore'):
        v=predict(text,a[:,:-1])
        scale=max(np.longdouble(1e-12),np.max(np.abs(y-np.median(y))))
        err=np.sqrt(np.mean(((v.astype(np.longdouble)-a[:,-1])/scale)**2))
        hit=np.isrealobj(v) and np.isfinite(v).all() and (np.abs(v-a[:,-1])<=1e-8+1e-6*np.abs(a[:,-1])).all()
    return str(int(hit)),float(err) if np.isfinite(err) else math.inf

def rows(path):
    return {r[0]:r for p in path.glob('part??.tsv') for r in (l.split('\t') for l in p.read_text().splitlines())}

if __name__=='__main__':
    previous,folder=map(Path,sys.argv[1:3])
    old=rows(previous)
    new=rows(folder)
    prior={r['id']:r for r in csv.DictReader(open(previous/'paired.tsv'),delimiter='\t')}
    expected={k for k in prior if prior[k]['historical']=='1'} if len(new)==444 else {k for k in prior if k.startswith('independent/')}
    assert len(new) in (444,128) and expected==new.keys()
    labels=json.load(open('results/labels.json'))
    changes=[k for k,r in new.items() if old[k][21]!=r[21]]
    assert all(len(r)==29 and r[1]=='COMPLETED' and 0<=int(r[4])<=int(r[2])<=20000000 and int(r[3])<=20000000 and int(r[5])<=100000 for r in new.values())
    print('changed',len(changes),'proposals',sum(r[28]!='-' for r in new.values()),flush=True)
    with ProcessPoolExecutor(4) as pool, (folder/'comparison.tsv').open('w') as stream:
        pending={k:pool.submit(work,(k,labels[k],new[k][21])) for k in changes}
        writer=csv.writer(stream,delimiter='\t')
        writer.writerow('id task old_hit hit old_error error old_symbol symbol proposal changed'.split())
        stats=[]
        for k,r in sorted(new.items()):
            p=prior[k]
            before=p['hit_new'],float(p['error_new']),p['symbolic_new']
            after=(*export(k,r[21]),pending[k].result()) if k in pending else before
            assert (after[0]=='1')==(r[18]=='0')
            writer.writerow([k,p['task'],before[0],after[0],before[1],after[1],before[2],after[2],int(r[28]!='-'),int(k in pending)])
            stats.append((before,after))
        for i in [0,2]:
            print('hits' if i==0 else 'symbol',Counter((a[i],b[i]) for a,b in stats))
        print('extremes',Counter((a[1]>1e6,b[1]>1e6) for a,b in stats))
        print('nonfinite',Counter((math.isinf(a[1]),math.isinf(b[1])) for a,b in stats))
        print('better/worse',sum(b[1]<a[1] for a,b in stats),sum(b[1]>a[1] for a,b in stats))
        for source in [old,new]:
            print('work',[(i,sum(int(source[k][i]) for k in new),max(int(source[k][i]) for k in new)) for i in [2,3,5,9,11]])
