"""Paired decisions and separate checks for candidate generation and selection."""
from pathlib import Path
import math,sys,statistics,json,csv,hashlib
from collections import Counter
methods=['chosen','validation','windows','rays','consensus','combined']
def meta():
    items={}
    for folder in ('laws','independent','prior','history','follow','last'):
        path=Path(folder,'manifest.json')
        if not path.exists():continue
        for k,r in json.loads(path.read_text()).items():
            assert k not in items
            for suffix in ('train','external'):
                assert hashlib.sha256(Path(folder,k+'.'+suffix).read_bytes()).hexdigest()==r[suffix]
            label=folder
            if folder in ('laws','follow','last'):label=folder+'_'+r['label']
            if folder=='prior':label='prior_'+r['panel']
            items[k]=dict(label=label,folder=folder,group=r['group'])
    return items

def write(file,rows):
    with open(file,'w',newline='') as f:
        w=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

def load(paths):
    data={}
    for p in paths:
        for line in p.read_text().splitlines(True):
            if not line.endswith('\n'): continue
            row=line.rstrip('\n').split('\t')
            k=row[0]
            assert k not in data and len(row)==40 and row[1] in ('COMPLETED','GENERATION_LIMIT','EVALUATION_LIMIT','TIME_LIMIT'),(p,k,len(row))
            assert 0<=int(row[2])<=20000000 and 0<=int(row[3])<=20000000 and 0<=int(row[4])<=4000000
            d=dict(status=row[1],generation=int(row[2]),fit=int(row[3]),spent=int(row[4]),offered=int(row[5]),size=int(row[6]),
                 refits=int(row[7]),invalidProbes=int(row[8]),poles=int(row[9]),flat=int(row[10]),growth=float(row[11]),gap=float(row[12]),rank=int(row[13]=='true'))
            for i,a in enumerate(methods):
                h,v,m,c=row[14+4*i:18+4*i]
                assert h in ('true','false') and c in ('true','false')
                d[a+'_hit']=int(h=='true')
                d[a+'_error']=float(v)
                d[a+'_model']=m
                d[a+'_switch']=int(c=='true')
            data[k]=d
    return data

def reads():
    base=load(sorted(Path('matched').glob('priority?.tsv'))+list(Path('.').glob('last-priority.tsv')))
    den=load(sorted(Path('.').glob('full?.tsv'))+list(Path('.').glob('follow-full.tsv'))+list(Path('.').glob('last-full.tsv')))
    if Path('corrected.tsv').exists():
        patch=load([Path('corrected.tsv')])
        assert patch.keys()<=den.keys()
        den.update(patch)
    return dict(base=base,den=den)
def summarize():
    items=meta()
    data=reads()
    partial='--partial' in sys.argv
    timed={k for group in data.values() for k,v in group.items() if v['status']=='TIME_LIMIT'}
    for a,v in data.items():
        p=Path('retry-'+a+'.tsv')
        if p.exists():
            updates=load([p])
            assert set(updates)==timed
            v.update(updates)
        print(a,len(v),Counter(r['status'] for r in v.values()))
        if not partial:assert set(v)==set(items) and all(t['status']!='TIME_LIMIT' for t in v.values())
    rows=[]
    for k,item in items.items():
        if not all(k in v for v in data.values()):continue
        r=dict(id=k,**item)
        for a,v in data.items(): r.update({a+'_'+f:x for f,x in v[k].items()})
        rows.append(r)
    if not rows:return
    groups={l:[r for r in rows if r['label']==l] for l in sorted(set(r['label'] for r in rows))}
    groups['synthetic']=[r for r in rows if r['folder'] not in ('history','independent')]
    summary=[]
    for label,rr in groups.items():
        if not rr:continue
        for a in ('base','den'):
            for method in methods:
                arm=a+'_'+method
                # Primary contrast vs old selection, plus the same pool's validation-only control.
                finite=[r[arm+'_error'] for r in rr if math.isfinite(r[arm+'_error'])]
                row=dict(label=label,arm=arm,n=len(rr),hits=sum(r[arm+'_hit'] for r in rr),
                    invalid=len(rr)-len(finite),median=statistics.median(finite) if finite else None,
                    changed=sum(r[arm+'_switch'] for r in rr),rank=sum(r[a+'_rank'] for r in rr),
                    proposals=sum(r[a+'_offered'] for r in rr))
                for tag,control in [('old','base_chosen'),('score',a+'_validation'),('same',a+'_chosen')]:
                    diffs=[r[arm+'_hit']-r[control+'_hit'] for r in rr]
                    pairs=[(r[arm+'_error'],r[control+'_error']) for r in rr
                           if math.isfinite(r[arm+'_error']) and math.isfinite(r[control+'_error'])]
                    row.update({tag+'_gain':diffs.count(1),tag+'_loss':diffs.count(-1),
                                tag+'_better':sum(x<y for x,y in pairs),tag+'_worse':sum(x>y for x,y in pairs)})
                summary.append(row)
        print(label,len(rr),[r['hits'] for r in summary[-12:]])
    if not partial:
        write('pairs.tsv',rows)
        write('summary.tsv',summary)
        probes=[]
        for label,rr in groups.items():
            for a in ('base','den'):
                if not rr:continue
                for field,t in [('poles',0),('invalidProbes',0),('flat',0),('growth',1),('gap',.1),('refits',0),('size',1)]:
                    pos=[r for r in rr if r[a+'_'+field]>t]
                    probes.append(dict(label=label,source=a,diagnostic=field,threshold=t,n=len(rr),positive=len(pos),
                            correct=sum(r[a+'_chosen_hit'] for r in pos),negativeCorrect=sum(r[a+'_chosen_hit'] for r in rr if r[a+'_'+field]<=t)))
        write('probes.tsv',probes)
if __name__=='__main__':summarize()
