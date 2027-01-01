"""Audit each operation and compare observed formula frontiers. Run from the measurements directory."""
from pathlib import Path
from collections import Counter
import csv,sys,json,statistics,math
from witness import refs
import compare as audit

csv.field_size_limit(10000000)
plan='ADAPTIVE REFIT COMBINE EXPAND STRUCTURE LEARNED SYMBOLIC POLYNOMIAL PARTITION SHARE MERGE LOCAL ABSTRACT'.split()
costs=[audit.usage(Path(k)) for k in ('base','new')]
replay={d:(float(e),int(n),gate,int(k)) for d,e,n,gate,k in csv.reader(open('replay.csv'))}
def result(a,b):
    return '=' if abs(a-b)<=tol else '+' if a<b else '-'
def best(pool,cap=1e10):
    return min(r for r in pool if r[1]<=cap)
rows=[]
for path in sorted(Path('data').glob('*.csv')):
    d=path.stem
    y=[float(r[-1]) for r in csv.reader(path.open())]
    tol=statistics.pstdev(y)*1e-8
    ref,cpu=refs(d)
    old,new=[audit.candidates(Path(k),d) for k in ('base','new')]
    i,j=audit.winner(old),audit.winner(new)
    a,b=old[i],new[j]
    last,checks=audit.trace(Path('new'),d,new,j,plan)
    assert not any(v for k,v in checks.items() if k.endswith(('_lost','_extra','_unpaired')))
    assert max(cpu,costs[0][d][0],costs[1][d][0])<=45
    for label,entry in [('base',a),('new',b)]:
        pred=json.loads(Path(label+'/rs/'+d+'.pred').read_text())
        assert len(y)==len(pred) and abs(math.sqrt(math.fsum((v-w)**2 for v,w in zip(pred,y))/len(y))-entry.rmse)<=tol
    e,k,m,expr=best(ref)
    re,n,g,op=replay[d]
    assert op==k,(d,k,op)
    row=dict(dataset=d,n=len(y),tol=tol,old=a.rmse,old_ops=a.operations,
             new=b.rmse,new_ops=b.operations,stage=b.stage,ref=e,ref_ops=k,method=m,replayed=re,nodes=n,gate=g,
             replay_ok=abs(e-re)<=tol,old_ref=result(a.rmse,e),new_ref=result(b.rmse,e),
             vs_old=result(b.rmse,a.rmse),simpler=result(b.operations,a.operations),
             old_cpu=costs[0][d][0],new_cpu=costs[1][d][0],ref_cpu=cpu,
             old_present=a.expression in {v.expression for v in new},**checks)
    for cap,c in zip((30,100,300,500,a.operations),('30','100','300','500','fixed')):
        x,z=[min(r.rmse for r in pool if r.operations<=cap) for pool in (old,new)]
        q=best(ref,cap)[0]
        row.update({name+c:val for name,val in [('old_vs_ref',result(x,q)),('new_vs_ref',result(z,q)),('new_vs_old',result(z,x)),('new_error',z),('ref_error',q)]})
    reasons=Counter(r[2] for r in csv.reader(open('new/rs/'+d+'.events'),delimiter='\t'))
    for key in ['NODE_LIMIT','DOMAIN','DICTIONARY_LIMIT','TERM_LIMIT','BUDGET','FIT_FAILED']:
        row[key]=reasons[key]
    rows.append(row)
assert len(rows)==len(replay)==len(costs[0])==len(costs[1])
with open('details.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
for k in ['old_ref','new_ref','vs_old','simpler','replay_ok','old_present','new_vs_oldfixed','new_vs_reffixed']+[a+str(c) for c in (30,100,300,500) for a in ('old_vs_ref','new_vs_ref','new_vs_old')]:
    print(k,dict(Counter(r[k] for r in rows)))
for k in ('n','admitted','events','learned_internal','symbolic_internal','NODE_LIMIT','DOMAIN','BUDGET','FIT_FAILED','old_cpu','new_cpu','ref_cpu','old_ops','new_ops','ref_ops'):
    vals=[r[k] for r in rows]
    print(k,sum(vals),statistics.median(vals),max(vals))
for r in rows:
    if r['new_ref']=='-' or r['vs_old']=='-' or not r['replay_ok']:print(r['dataset'],r['method'],r['new_ref'],r['vs_old'],r['gate'],r['nodes'],r['new_ops'],r['stage'],r['replay_ok'],r['BUDGET'])
