"""Audit all fixed splits. Never fit a model or feed a reference formula to a search here."""
import csv,json,sys
from pathlib import Path
from collections import Counter
import numpy as np

def load(path):
    with open(path) as stream:
        return {r['dataset']:r for r in csv.DictReader(stream)}
def costs(root):
    out={}
    for path in root.glob('w[0-9]*'):
        for line in path.read_text().splitlines():
            d,status,cpu,rss=line.split()
            assert d not in out and status=='0' and float(cpu)<=45,line
            out[d]=(float(cpu),int(rss))
    assert len(out)==54
    return out
def result(a,b):
    if abs(a-b)<=1e-8:return 'tie'
    return 'win' if a<b else 'loss'
def save(path,items):
    with open(path,'w') as stream:
        writer=csv.DictWriter(stream,items[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(items)

prior=Path(sys.argv[1])
old=load(prior/'validation.csv')
new=load('validation.csv')
ref=load('forecast.csv')
before=load(prior/'replay.csv')
after=load('replay.csv')
assert set(before)==set(after) and len(after)==41
for d,r in after.items():
    assert r['admission']=='accepted' and float(r['cpu'])<=45
    assert float(r['max_delta'])==float(before[d]['max_delta'])
assert len(new)==54 and new.keys()==old.keys()==ref.keys()
arms=[costs(Path('.')),costs(Path('cv'))]
out=[]
for d in sorted(new):
    score=float(ref[d]['envelope'])
    old_err=float(old[d]['expanded'])
    new_err=float(new[d]['expanded'])
    target=np.loadtxt('truth/'+d+'.csv',ndmin=1)
    scale=float(ref[d]['sd'])
    oracle=(float('inf'),0,'')
    count=0
    invalid=0
    for line in Path('rs',d+'.tsv').read_text().splitlines():
        stage,train,ops,pred,expr=line.split('\t')
        count+=1
        values=np.array(json.loads(pred))
        assert values.shape==target.shape
        if not np.isfinite(values).all():
            invalid+=1
            continue
        oracle=min(oracle,(float(np.sqrt(np.mean((values-target)**2)))/scale,int(ops),stage))
    out.append(dict(dataset=d,group=new[d]['group'],reference=ref[d]['best'],reference_error=score,
        default_error=ref[d]['transfer'],previous=old_err,current=new_err,change=result(new_err,old_err),
        previous_result=result(old_err,score),current_result=result(new_err,score),prior_stage=old[d]['winner'],
        current_stage=new[d]['winner'],candidates=count,nonfinite=invalid,oracle_error=oracle[0],
        oracle_ops=oracle[1],oracle_stage=oracle[2],oracle_result=result(oracle[0],score),
        archive_cpu=arms[0][d][0],archive_rss_kib=arms[0][d][1],cv_cpu=arms[1][d][0],cv_rss_kib=arms[1][d][1]))
save('limits.csv',out)
for group in [out,[r for r in out if r['group']=='gap']]:
    print(len(group),sum(r['candidates'] for r in group))
    for k in ['change','previous_result','current_result','oracle_result']:
        print(k,dict(Counter(r[k] for r in group)))
    print('transitions',Counter((r['previous_result'],r['current_result']) for r in group))
    print('changed',[(r['dataset'],r['change']) for r in group if r['change']!='tie'])
    print('medians',*[np.median([r[k] for r in group]) for k in ('previous','current')])
    print('maxima',*[max(r[k] for r in group) for k in ('archive_cpu','archive_rss_kib','cv_cpu','cv_rss_kib')])
