"""Generate paired errors on untouched test units and aggregate by fixed reference family."""
from pathlib import Path
import numpy as np
import pandas as pd
import json
from baselines import methods
study=Path('comparison')
study.mkdir(exist_ok=True)
keys='cnc concrete gas battery airfoil grind sweden traffic air yacht power slump auto'.split()
assert len(list(Path('work').glob('*.npz')))==46
def score(y,p):
    d=np.abs(y-p)
    return dict(n=len(d),rmse=np.mean(d**2)**.5,mae=np.mean(d),maxae=d.max(),
            r2=1-np.sum(d**2)/np.sum((y-y.mean())**2))
def gain(x,z): return 100*(1-x/z)
def ci(y,p,r,block):
    rng=np.random.default_rng(20270101)
    _,g=np.unique(block,return_inverse=True)
    a=np.bincount(g,weights=(y-p)**2)
    b=np.bincount(g,weights=(y-r)**2)
    draws=rng.integers(len(a),size=(5000,len(a)))
    delta=gain(np.sqrt(a[draws].sum(1)),np.sqrt(b[draws].sum(1)))
    return np.quantile(delta,[.025,.975])
def write_csv(name,data):
    pd.DataFrame(data).to_csv(study/(name+'.csv'),index=False)
def emit(obj):
    if isinstance(obj,np.generic):return obj.item()
    raise TypeError(type(obj))
summaries=[]; arms=[]; details=[]; slices=[]; errors=[]; incomplete=[]; stats=[]
blocks=[]
for k in keys:
    files=sorted(Path('work').glob(k+'-*.npz'))
    expected=['Adaptive','Grouped','Regelsuche',*methods(k),*dict(gas=['ET451'],airfoil=['LogPoly'],concrete=['Stack300'],cnc=['Stack200']).get(k,[])]
    # One 2015 neural-net search exceeded the budget. Reject the family for the entire gas task.
    if k=="gas": expected.remove("MLP")
    missing=[]
    for f in files:
        for m in expected:
            if not Path('results/'+f.stem+'-'+m+'.json').exists():
                missing.append(f.stem+'-'+m)
    if missing:
        print('MISSING',missing);incomplete.extend(missing);continue
    ys=[];seq=[];groups=[];ids=[];parts=[];times={};preds={}
    for f in files:
        s=np.load(f)
        y,block,part,idx=[s[h] for h in ('test_y','block','part','ids')]
        ys.append(y);groups.append(block);parts.append(part);ids.append(idx);seq.extend([f.stem]*len(y))
        for m in expected:
            root=Path('results/'+f.stem+'-'+m)
            cfg=json.loads(root.with_suffix('.json').read_text())
            if m in ("Adaptive", "Grouped"):
                log=Path("work",f.stem+"-"+m+".log").read_text()
                assert log.startswith("rows="+str(len(s["target"]))+" ")
            assert cfg['arm']==m and cfg['name']==f.stem
            assert cfg['chosen']['valid_rmse']==min(t['valid_rmse'] for t in cfg['trials'])
            p=np.load(root.with_suffix('.npy'))
            assert p.shape==y.shape and np.isfinite(p).all() and cfg['seconds']<=45
            preds.setdefault(m,[]).append(p)
            times.setdefault(m,[]).append(cfg['seconds'])
            details.append(dict(name=f.stem,method=m,seconds=cfg['seconds'],options=len(cfg['trials']),
                      **cfg['chosen'],**score(y,p),formula=cfg['formula']))
        if k=='gas' and f.stem=='gas-2015': threshold=np.quantile(s['target'],.99)
    y,block,part,idx=map(np.hstack,(ys,groups,parts,ids))
    assert len(set(idx))==len(idx)
    preds={m:np.hstack(v) for m,v in preds.items()}
    select=part==2015 if k=='gas' else np.ones(len(y),bool)
    masks={str(i):part==i for i in np.unique(part)}
    if k=='gas': masks['top1%']=select&(y>=threshold)
    if k=='concrete': masks['>=60MPa']=y>=60
    if k=='battery': masks['exclCell22']=idx!=62
    r=preds['Adaptive']
    scores={}
    frame=pd.DataFrame(dict(dataset=k,split=seq,row_id=idx,block=block,part=part,primary=select.astype(int)))
    for m,p in preds.items():
        scores[m]=score(y[select],p[select])
        secs=np.array(times[m])
        arms.append(dict(dataset=k,method=m,**scores[m],cpu_total=secs.sum(),cpu_max=secs.max(),
            cpu_mean=secs.mean(),cpu_primary=secs[-1] if k=='gas' else secs.sum(),
            no_more_cpu_each=bool(np.all(secs<=np.array(times['Adaptive'])))))
        frame[m]=abs(p-y)
        for tag,b in masks.items():
            sf=score(y[b],p[b])
            if k=='battery':sf['mape']=100*np.mean(np.abs(p[b]/y[b]-1))
            slices.append(dict(dataset=k,method=m,part=tag,**sf))
    errors.append(frame)
    compact=frame.groupby(["dataset","split","block","part","primary"])[list(preds)]
    absolute=compact.sum().add_suffix("_abs")
    squares=frame.copy()
    squares[list(preds)]=squares[list(preds)]**2
    ss=squares.groupby(["dataset","split","block","part","primary"])[list(preds)].sum().add_suffix("_sq")
    blocks.append(absolute.join(ss).join(compact.size().rename("n")).reset_index())
    refs=expected[3:]
    def best(refs):return min(refs,key=lambda m:scores[m]['rmse'])
    win=best(refs)
    quick=best([m for m in refs if np.all(np.array(times[m])<=np.array(times['Adaptive']))])
    p=preds[win]
    wins=sum(int(np.sum((y[b]-r[b])**2)<np.sum((y[b]-p[b])**2)) for b in [part==v for v in np.unique(part)])
    a,b=scores['Adaptive'],scores[win]
    delta=gain(a['rmse'],b['rmse'])
    lo,hi=ci(y[select],r[select],p[select],block[select])
    folds=len(set(part))
    row=dict(dataset=k,n=int(select.sum()),groups=len(set(block[select])),methods=len(refs),
        reference=win,rs_rmse=a['rmse'],ref_rmse=b['rmse'],rs_mae=a['mae'],ref_mae=b['mae'],
        old=scores['Regelsuche']['rmse'],grouped=scores['Grouped']['rmse'],
        vs_old=gain(a['rmse'],scores['Regelsuche']['rmse']),vs_grouped=gain(a['rmse'],scores['Grouped']['rmse']),
        vs_xgb=gain(a['rmse'],scores['XGBoost']['rmse']),
        rs_r2=a['r2'],ref_r2=b['r2'],gain=delta,low=lo,high=hi,wins=wins,parts=folds,
        success=bool(delta>=10 and a['mae']<=b['mae'] and wins*3>=folds*2 and lo>0),
        quick=quick,quick_rmse=scores[quick]['rmse'],quick_gain=gain(a['rmse'],scores[quick]['rmse']))
    row['vs_old_low'],row['vs_old_high']=ci(y[select],r[select],preds['Regelsuche'][select],block[select])
    summaries.append(row)
    print(k,win,*[round(row[t],5) for t in ['rs_rmse','ref_rmse','rs_mae','ref_mae','gain','low','high']],wins,folds,quick,round(row['quick_gain'],2))
if incomplete:raise SystemExit('missing data')
write_csv('summary',summaries);write_csv('methods',arms);write_csv('splits',details);write_csv('parts',slices)
pd.concat(errors,ignore_index=True).to_csv(study/'abs_errors.csv.gz',index=False,compression={'method':'gzip','mtime':0})
(study/'summary.json').write_text(json.dumps(summaries,default=emit,allow_nan=False,indent=2))
pd.concat(blocks,ignore_index=True).to_csv(study/'blocks.csv',index=False)
pd.DataFrame(details).drop(columns=['formula']).to_csv(study/'runs.csv',index=False)
