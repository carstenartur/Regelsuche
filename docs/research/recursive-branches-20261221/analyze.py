"""Recompute paired results. Raw hits and selected hits use the same numerical threshold."""
import csv,math,statistics
from pathlib import Path
from collections import Counter
from panels import panels

arms=('both','flat','recursive')

def read(path):
    out={}
    for line in Path(path).read_text().splitlines():
        key,status,model,hit,err,n,h,direct,formula=line.split('\t')
        assert key not in out and hit in ('true','false')
        assert status in ('COMPLETED','EVALUATION_LIMIT','GENERATION_LIMIT','TIME_LIMIT')
        out[key]=dict(hit=int(hit=='true'),status=status,error=float(err),rank=int(int(h)>0),model=model)
    return out

def write(file,rows):
    with open(file,'w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def summarize():
    meta=panels()
    variants={a:read('selected-'+a+'.tsv') for a in arms}
    assert all(v.keys()==meta.keys() for v in variants.values())
    raw=list(csv.DictReader(open('raw.tsv'),delimiter='\t'))
    lookup={(r['id'],r['source']):r for r in raw}
    assert len(lookup)==len(raw)==2*len(meta)
    rows=[]
    for k,item in meta.items():
        row=dict(id=k,panel=item['label'],group=item['group'],seed=item['seed'],task=item.get('task',''))
        for a,v in variants.items():
            for field,value in v[k].items():row[a+'_'+field]=value
        for arm,source in [('flat','depth0'),('recursive','depth2')]:
            entry=lookup[k,source]
            for f in ('count','hits','children','used'):row[arm+'_'+f]=int(entry[f])
            row[arm+'_generation']=entry['status']
        rows.append(row)
    write('pairs.tsv',rows)
    summary=[]
    for label in sorted({r['panel'] for r in rows}):
        rr=[r for r in rows if r['panel']==label]
        for a in arms:
            e=[r[a+'_error'] for r in rr]
            finite=[v for v in e if math.isfinite(v)]
            base=[r['both_error'] for r in rr]
            diffs=[r[a+'_hit']-r['both_hit'] for r in rr]
            count=lambda f:sum(r.get(a+'_'+f,0)>0 for r in rr)
            common=[(v,w) for v,w in zip(e,base) if math.isfinite(v) and math.isfinite(w)]
            summary.append(dict(panel=label,arm=a,n=len(rr),groups=len({r['group'] for r in rr}),hit=count('hit'),
                gain=diffs.count(1),loss=diffs.count(-1),rank=count('rank'),offered=count('count'),raw=count('hits'),
                lower=sum(v<w for v,w in common),higher=sum(v>w for v,w in common),invalid=len(e)-len(finite),
                median=statistics.median(finite) if finite else None,worst=max(finite,default=None),
                timeouts=sum(r[a+'_status']=='TIME_LIMIT' for r in rr),
                limited=sum(r[a+'_status']=='EVALUATION_LIMIT' for r in rr),
                rawLimit=sum(r.get(a+'_generation')=='GENERATION_LIMIT' for r in rr)))
    write('summary.tsv',summary)
    for a in arms:print(a,Counter(r[a+'_status'] for r in rows))
    for r in rows:
        if r['panel'] in ('development','independent') and r['both_error']!=r['recursive_error'] and not all(math.isnan(r[a+'_error']) for a in arms):
            print(r['task'],r['both_error'],r['flat_error'],r['recursive_error'])
if __name__=='__main__':summarize()
