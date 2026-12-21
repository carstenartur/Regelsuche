"""Aggregate by panel. Lower error, exact thresholds and finite output are distinct outcomes."""
from panels import panels,arms
from reconcile import parse
from pathlib import Path
import math,csv,statistics
from collections import Counter

def write(file,rows):
    with open(file,'w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def summarize():
    meta=panels()
    data={a:parse(Path(a+'.tsv').read_text().splitlines(True)) for a in arms}
    assert all(r.keys()==meta.keys() for r in data.values())
    probe=list(csv.DictReader(open('probe.tsv'),delimiter='\t'))
    lookup={(r['id'],r['source']):r for r in probe}
    assert len(lookup)==len(probe)==3*len(meta)
    rows=[]
    for k,item in meta.items():
        row=dict(id=k,panel=item['label'],group=item['group'],seed=item['seed'],task=item.get('task',''))
        for a,s in zip(arms,('nested_decomposition_v1','guarded_decomposition_v1','coupled_subtrees_v1')):
            _,status,model,ok,err,n,h,direct,formula=data[a][k].split('\t')
            row.update({a+'_status':status,a+'_hit':int(ok=='true'),a+'_error':float(err),a+'_model':model,a+'_rank':int(int(h)>0)})
            for field in ('count','hits','vetoes'):
                row[a+'_'+field]=int(lookup[k,s][field])
        rows.append(row)
    write('pairs.tsv',rows)
    summary=[]
    for label in sorted({r['panel'] for r in rows}):
        rr=[r for r in rows if r['panel']==label]
        for a in arms:
            e=[r[a+'_error'] for r in rr]
            finite=[v for v in e if math.isfinite(v)]
            base=[r['chain_error'] for r in rr]
            diffs=[r[a+'_hit']-r['chain_hit'] for r in rr]
            count=lambda f:sum(r[a+'_'+f]>0 for r in rr)
            common=[(v,w) for v,w in zip(e,base) if math.isfinite(v) and math.isfinite(w)]
            summary.append(dict(panel=label,arm=a,n=len(rr),groups=len({r['group'] for r in rr}),hit=count('hit'),
                gain=diffs.count(1),loss=diffs.count(-1),rank=count('rank'),offered=count('count'),raw=count('hits'),
                veto=count('vetoes'),lower=sum(v<w for v,w in common),higher=sum(v>w for v,w in common),
                invalid=len(e)-len(finite),median=statistics.median(finite) if finite else None,
                worst=max(finite,default=None),timeouts=sum(r[a+'_status']=='TIME_LIMIT' for r in rr),
                limited=sum(r[a+'_status']=='EVALUATION_LIMIT' for r in rr)))
    write('summary.tsv',summary)
    print(Counter(r['status'] for r in probe))
    for r in rows:
        if r['panel'] in ('development','independent') and r['chain_error']!=r['both_error']:
            print(r['task'],r['chain_error'],r['guard_error'],r['both_error'])
if __name__=='__main__':summarize()
