"""Reconcile per-case selections and report prediction errors separately from strict hits."""
from panels import panels
import math,csv,statistics
from pathlib import Path
from collections import Counter

def load(file):
    rows={}
    for l in Path(file).read_text().splitlines():
        k,status,model,ok,err,n,h,direct,formula=l.split('\t')
        assert k not in rows and ok in ('true','false')
        assert status in ('COMPLETED','GENERATION_LIMIT','EVALUATION_LIMIT','TIME_LIMIT')
        rows[k]=dict(hit=int(ok=='true'),status=status,error=float(err),rank=int(int(h)>0),model=model)
    return rows

def write(file,rows):
    with open(file,'w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def summarize():
    meta=panels()
    variants={a:load('result-'+a+'.tsv') for a in ('recursive','strict','adaptive','before')}
    assert all(v.keys()==meta.keys() for a,v in variants.items() if a!='before')
    assert variants['before'].keys()==meta.keys()
    raw=list(csv.DictReader(open('raw.tsv'),delimiter='\t'))
    lookup={(r['id'],r['source']):r for r in raw}
    assert len(lookup)==len(raw)==2*len(meta)
    rows=[]
    for k,item in meta.items():
        label=item['label']
        row=dict(id=k,panel=label,law=item.get('panel',''),group=item['group'],seed=item['seed'],task=item.get('task',''))
        for a,v in variants.items():
            for field,value in v.get(k,{}).items():row[a+'_'+field]=value
        for arm,source in [('strict','variant0'),('adaptive','variant1')]:
            q=lookup[k,source]
            for f in ('count','hits','weighted','used'):row[arm+'_'+f]=int(q[f])
            row[arm+'_generation']=q['status']
            row[arm+'_firstError']=float(q['firstError'])
        rows.append(row)
    write('pairs.tsv',rows)
    summary=[]
    groups={v['panel']:[r for r in rows if r['panel']==v['panel']] for v in rows}
    for law in ('product','both','shift','nested'):
        groups['clean_'+law]=[r for r in groups['clean'] if r['law']==law]
    for label,rr in sorted(groups.items()):
        for a in variants:
            if a+'_hit' not in rr[0]:continue
            finite=[r[a+'_error'] for r in rr if math.isfinite(r[a+'_error'])]
            diffs=[r[a+'_hit']-r['recursive_hit'] for r in rr]
            count=lambda f:sum(r.get(a+'_'+f,0)>0 for r in rr)
            common=[(r[a+'_error'],r['recursive_error']) for r in rr if math.isfinite(r[a+'_error']) and math.isfinite(r['recursive_error'])]
            summary.append(dict(panel=label,arm=a,n=len(rr),groups=len({r['group'] for r in rr}),hit=count('hit'),
                gain=diffs.count(1),loss=diffs.count(-1),rank=count('rank'),offered=count('count'),raw=count('hits'),
                lower=sum(v<w for v,w in common),higher=sum(v>w for v,w in common),invalid=len(rr)-len(finite),
                median=statistics.median(finite) if finite else None,worst=max(finite,default=None),
                timeouts=sum(r[a+'_status']=='TIME_LIMIT' for r in rr),
                limited=sum(r[a+'_status']=='EVALUATION_LIMIT' for r in rr),
                rawLimit=sum(r.get(a+'_generation')=='GENERATION_LIMIT' for r in rr)))
    write('summary.tsv',summary)
    for a,v in variants.items():print(a,Counter(r['status'] for r in v.values()))
    for r in rows:
        if r['panel'] in ('development','independent') and r['recursive_error']!=r['adaptive_error'] and not all(math.isnan(r[a+'_error']) for a in ('recursive','adaptive')):
            print(r['task'],r['recursive_error'],r['strict_error'],r['adaptive_error'])
if __name__=='__main__':summarize()
