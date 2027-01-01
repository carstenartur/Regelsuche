"""Outer labels are read here only after search, validation and independent reference replay."""
import csv,json,math
from pathlib import Path
import numpy as np
from collections import Counter

def table(name):
    with open(name+'.csv') as stream:
        return {r['dataset']:r for r in csv.DictReader(stream)}
cpu={}
for f in Path('.').glob('w[0-9]*'):
    for line in f.read_text().splitlines():
        d,status,seconds,rss=line.split()
        assert status=='0' and float(seconds)<=45 and d not in cpu
        cpu[d]=float(seconds)
assert len(cpu)==54
diagnosis=table('diagnosis')
forecast=table('forecast')
replay=table('replay')
assert set(replay)=={d for d,r in diagnosis.items() if float(r['menu_gap'])>1e-8}
with open('decisions.tsv') as stream:
    decisions=list(csv.DictReader(stream,delimiter='\t'))
assert len(decisions)==54*8
def outcome(a,b):
    return 'tie' if abs(a-b)<=1e-8 else 'win' if a<b else 'loss'
out=[]
for d,r in sorted(replay.items()):
    old=diagnosis[d]
    scale=float(forecast[d]['sd'])
    ref=float(old['competition'])
    y=np.loadtxt('truth/'+d+'.csv',ndmin=1)
    training=np.loadtxt('data/'+d+'.csv',delimiter=',',ndmin=2)
    train=training[:,-1]
    x=training[:,:-1]
    t=np.loadtxt('test/'+d+'.csv',delimiter=',',ndmin=2)
    assert not set(map(tuple,t)) & set(map(tuple,x))
    outside=np.any((t<x.min(axis=0))|(t>x.max(axis=0)),axis=1)
    preds=np.loadtxt('witness/'+d+'.pred')
    target=preds[len(train):]
    assert len(target)==len(y)
    def score(a,b):return float(np.sqrt(np.mean((a-b)**2))/scale)
    assert abs(score(target,y)-ref)<1e-10
    fit=score(preds[:len(train)],train)
    pool=[]
    invalid=0
    for i,line in enumerate(Path('rs',d+'.tsv').read_text().splitlines()):
        stage,error,ops,values,expr=line.split('\t')
        v=np.array(json.loads(values))
        assert len(v)==len(y)
        if not np.isfinite(v).all():
            invalid+=1
            continue
        pool.append((score(v,y),float(error)/scale,int(ops),stage,i,float(np.max(abs(v-target)))/scale,expr))
    best=min(pool)
    close=min(pool,key=lambda a:max(a[5],abs(a[1]-fit)))
    match=max(close[5],abs(close[1]-fit))<=1e-8
    group=[a for a in decisions if a['dataset']==d]
    [selected]=[a for a in group if a['decision']=='SELECTED']
    assert float(selected['validation_sse'])==min(float(a['validation_sse']) for a in group)
    chosen=group[int(old['best_index'])]
    out.append(dict(dataset=d,method=forecast[d]['best'],admission=r['admission'],operations=r['operations'],
        replay_delta_sd=float(r['max_delta'])/scale,reference=ref,selected=float(old['chosen']),
        selected_index=selected['index'],menu_best=old['oracle'],menu_index=chosen['index'],
        menu_reason=chosen['decision'],inner_sse=selected['validation_sse'],alternative_sse=chosen['validation_sse'],
        archive_best=best[0],archive_outcome=outcome(best[0],ref),stage=best[3],index=best[4],
        candidate_ops=best[2],matches_reference=match,closest=close[3],closest_index=close[4],
        max_prediction_gap_sd=close[5],train_rmse_gap_sd=abs(close[1]-fit),
        train_groups=len(np.unique(x,axis=0)),test_groups=len(np.unique(t,axis=0)),
        test_rows=len(t),outside_box=int(outside.sum()),candidates=len(pool)+invalid,nonfinite=invalid,cpu=cpu[d]))
with open('cases.csv','w') as stream:
    writer=csv.DictWriter(stream,out[0],lineterminator='\n')
    writer.writeheader()
    writer.writerows(out)
for key in sorted({r['method'] for r in out}|{'total'}):
    rows=[r for r in out if key in ['total',r['method']]]
    print(key,len(rows),sum(r['admission']=='accepted' for r in rows),sum(r['matches_reference'] for r in rows),
          Counter(r['archive_outcome'] for r in rows),max(r['replay_delta_sd'] for r in rows))
print('selector',Counter(r['menu_reason'] for r in out),'candidates',sum(r['candidates'] for r in out),'nonfinite',sum(r['nonfinite'] for r in out))
for r in out:
    if r['archive_outcome']!='loss' or r['matches_reference']:print(r['dataset'],r['archive_outcome'],r['stage'],r['matches_reference'],r['closest'])
