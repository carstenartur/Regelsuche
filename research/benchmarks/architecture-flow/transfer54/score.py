"""Score frozen fits and unseen-group predictions. No fitting here."""
import csv,json,sys
from pathlib import Path
import numpy as np
import compare

csv.field_size_limit(10000000)
plan='ADAPTIVE REFIT COMBINE EXPAND STRUCTURE LEARNED SYMBOLIC POLYNOMIAL PARTITION SHARE MERGE LOCAL TRANSFER REWRITE ABSTRACT'.split()
def save(name,rows):
    with open(name+'.csv','w') as stream:
        writer=csv.DictWriter(stream,rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def report(rows,field,others):
    for k in [field]+others:
        a=np.array([r[field] for r in rows])
        b=np.array([r[k] for r in rows])
        delta=a-b
        print(k,round(np.median(b),6),sum(delta < -1e-8),sum(abs(delta)<=1e-8),sum(delta>1e-8))

def rmse(a,b):
    assert a.shape==b.shape and np.isfinite(b).all()
    return np.sqrt(np.mean((a-b)**2))

paths=sorted(Path('data').glob('*.csv'))
assert len(paths)==54
rows=[]
for f in paths:
    d=f.stem
    y=np.loadtxt(Path('truth')/f.name,ndmin=1)
    train=np.loadtxt(Path('train')/f.name,delimiter=',',ndmin=2)
    test=np.loadtxt(Path('test')/f.name,delimiter=',',ndmin=2)
    assert not set(map(tuple,test)) & set(map(tuple,train[:,:-1]))
    scale=train[:,-1].std()
    assert scale>0
    models=json.loads(Path('pred',d+'.json').read_text())
    others=list(models)
    for k,line in zip(['cold','transfer'],Path('pred',d+'.csv.tsv').read_text().splitlines(),strict=True):
        cpu,pred,_=line.split('\t')
        models[k]=[float(cpu),json.loads(pred)]
    assert len(models)==12
    scores={k:rmse(y,np.array(pred))/scale for k,(cpu,pred) in models.items()}
    assert max(cpu for cpu,pred in models.values())<=45
    best=min(others,key=scores.get)
    rows.append(dict(dataset=d,train=len(train),test=len(y),sd=scale,best=best,envelope=scores[best],**scores,
                     **{k+'_cpu':cpu for k,(cpu,pred) in models.items()}))
save('forecast',rows)
report(rows,'transfer',['cold','envelope']+others)
print('held out',sum(r['test'] for r in rows))
if 'forecast' in sys.argv:sys.exit()
costs=[compare.usage(Path(k)) for k in ('base','new')]
rows=[]
for f in paths:
    d=f.stem
    a=np.loadtxt(f,delimiter=',')
    y=a[:,-1]
    sd=y.std()
    g=np.unique(a[:,:-1],axis=0,return_inverse=True)[1].ravel()
    floor=rmse(y,(np.bincount(g,weights=y)/np.bincount(g))[g])/sd
    row=dict(dataset=d,n=len(y),sd=sd,floor=floor)
    for label,cost in zip(['base','new'],costs):
        root=Path(label)
        pool=compare.candidates(root,d)
        i=compare.winner(pool)
        e=pool[i]
        pred=np.array(json.loads((root/'rs'/(d+'.pred')).read_text()))
        assert abs(rmse(y,pred)-e.rmse)<=1e-8*sd
        assert cost[d][0]<=45
        row.update({label:e.rmse/sd,label+'_ops':e.operations,label+'_stage':e.stage,
                    label+'_direct':int((root/'rs'/(d+'.cost')).read_text().splitlines()[i]),label+'_cpu':cost[d][0]})
        if label=='base':
            old=e
            previous=pred
        else:
            _,checks=compare.trace(root,d,pool,i,plan)
            assert not any(v for k,v in checks.items() if k.endswith(('_lost','_extra','_unpaired')))
            row.update(preserved=old.expression in {v.expression for v in pool},bits=np.array_equal(previous.view('u8'),pred.view('u8')),
                       transferred=sum(v.stage.startswith('transfer/') for v in pool),events=checks['events'])
    methods='poly sparse ridge gp extra forest hist rbf xgb cat lgb'.split()
    simple=[]
    for k in methods:
        record=json.loads(Path('gp/'+d+'.json' if k=='gp' else 'ref/'+d+'_'+k+'.json').read_text())
        assert record['cpu']<=45
        row[k+'_cpu']=record['cpu']
        row[k]=min(record['pool'])[0]/sd
        if k in methods[:4]:simple.extend(record['pool'])
    row.update(best=min(methods,key=row.get),envelope=min(row[k] for k in methods),
               formula=min(simple)[0]/sd,formula_ops=min(simple)[1])
    rows.append(row)
save('fits',rows)
report(rows,'new',['base','floor','envelope','formula']+methods)
