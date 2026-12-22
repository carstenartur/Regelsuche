"""Audit the re-use of the frozen baseline, outcomes and work for each arm."""
from pathlib import Path
import math,statistics,csv,hashlib
from collections import Counter

def read(files,n):
    out={}
    for path in files:
        for line in Path(path).read_text().splitlines():
            r=line.split('\t')
            assert len(r)==n and r[0] not in out,(r[0],len(r))
            out[r[0]]=r
    return out

def err(v):
    x=float(v)
    return x if math.isfinite(x) else math.inf

def write(file,rows):
    with open(file,'w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def evaluate():
    old=read(['raw.tsv','raw-independent.tsv'],29)
    runs=read(['0.tsv','1.tsv','2.tsv'],37)
    assert len(old)==564 and set(old)==set(runs)
    control=read(['control.tsv'],37)
    new=read(['candidate.tsv'],37)
    assert len(new)==48 and set(new)==set(control)
    close={r['case'] for r in csv.DictReader(open('cases-430.tsv'),delimiter='\t') if err(r['relative_error'])<1e-5}
    assert len(close)==52
    items=[]
    for group,path in [('old','full.list'),('fresh','bonus.list')]:
        for line in Path(path).read_text().splitlines():
            key,train,test=line.split('\t')
            a,b=(old[key],runs[key]) if group=='old' else (control[key],new[key])
            for row in (a,b):
                assert row[1]=='COMPLETED', (key,row[1])
                assert 0<=int(row[2])<=18000000 and 0<=int(row[3])<=20000000
            assert int(b[2])-int(b[28])==int(a[2]),key
            if group=='old':
                assert a[26]=='0'
                base=a[17]=='true'
                error=a[18]
                expression=a[21]
                had=a[6]=='true'
            else:
                base=a[10]=='0'
                error=a[11]
                expression=a[26]
                had=a[35]=='true'
            items.append(dict(case=('bonus/'+key if group=='fresh' else key),group=train.split('/')[0],close=int(key in close),
                base=int(base),candidate=int(b[10]=='0'),base_any=int(had),candidate_any=int(b[35]=='true'),
                original_error=error,new_error=b[11],changed=int(expression!=b[26]),
                base_generation=a[2],generation=b[2],base_fit=a[3],fit=b[3],extra=b[28],
                systems=b[29],refinements=b[30],added=b[31],kind=b[32],raw_pass=int(b[33]=='true'),
                direct_choice=int(b[34]=='true'),formula=b[26]))
    assert len(items)==len(set(r['case'] for r in items))==612
    write('pairs.tsv',items)
    summary=[]
    for group in ['history','close','panel','holdout','bonus']+sorted(set(k.split('-')[0] for k in new)):
        rows=[r for r in items if r['group']==group or (group=='close' and r['close']) or
              (r['group']=='bonus' and r['case'].split('/')[-1].split('-')[0]==group)]
        def total(k):return sum(int(r[k]) for r in rows)
        def p95(k):return sorted(err(r[k]) for r in rows)[math.ceil(.95*len(rows))-1]
        summary.append(dict(group=group,n=len(rows),before=total('base'),after=total('candidate'),
                wins=sum(r['candidate']>r['base'] for r in rows),losses=sum(r['candidate']<r['base'] for r in rows),
                any_before=total('base_any'),any_after=total('candidate_any'),changed=total('changed'),
                proposals=total('added'),correct_proposals=total('raw_pass'),refined_cases=sum(int(r['refinements'])>0 for r in rows),
                generation_before=total('base_generation'),generation_after=total('generation'),
                fit_before=total('base_fit'),fit_after=total('fit'),p95_before=p95('original_error'),p95_after=p95('new_error'),
                better=sum(err(r['new_error'])<.99*err(r['original_error']) for r in rows),
                worse=sum(err(r['original_error'])<.99*err(r['new_error']) for r in rows)))
    write('summary.tsv',summary)
    print(Path('summary.tsv').read_text())
    for r in items:
        if r['group']=='history' and r['base']!=r['candidate']:print(r['case'],r['kind'],r['formula'])
if __name__=='__main__':evaluate()
