"""Reconcile winner links and isolate the effect of generator and representation gates."""
import csv
from collections import Counter

rows=[]
for r,m in zip(csv.DictReader(open('details.csv')),csv.DictReader(open('models.csv')),strict=True):
    d=r['dataset']
    assert d==m['dataset']
    tol=float(r['tol'])
    ref=float(r['ref'])
    def outcome(value,target=ref):
        return '=' if abs(value-target)<=tol else '+' if value<target else '-'
    events=list(csv.reader(open('new/rs/'+d+'.events'),delimiter='\t'))
    terminal=[v for v in events if v[1].startswith('flow/') and v[2] in ('SELECTED','HIGHER_RMSE','TIE_BREAK')]
    winner,=[v for v in terminal if v[2]=='SELECTED']
    assert all(v[4]==winner[3] for v in terminal)
    sizes={(s,i,k):int(float(z)) for _,s,k,i,_,z in events if k in ('TREE_NODES','SHARED_NODES','SHARED_OPS')}
    before=min(float(v[5]) for v in terminal if not v[1].startswith('flow/polynomial/'))
    assert outcome(before,float(r['old']))=='='
    data=dict(dataset=d,without_polynomial=before,original=outcome(before))
    for k in ('TREE_NODES','SHARED_NODES','SHARED_OPS'):
        feasible=[(float(z),sizes[s[5:],i,k]) for _,s,_,i,_,z in terminal if s.startswith('flow/polynomial/')]
        data[k]=min(feasible)[1] if feasible else ''
        data[k+'_result']=outcome(min([before]+[e for e,n in feasible if n<=1024]))
    assert data['SHARED_OPS_result']==r['new_ref']
    target=min(ref,float(m[m['best']]))
    total=float(m['cpu'])+float(r['ref_cpu'])
    assert total<=45
    data.update(all_cpu=total,best11=target,vs11=outcome(float(r['new']),target),
                floor=float(m['floor']),gap=float(r['new'])-target,
                reference_at_floor=target<=float(m['floor'])+tol)
    rows.append(data)
    if data['original']=='-':print(d,r['old'],r['new'],ref,data)
with open('losses.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
    w.writeheader()
    w.writerows(rows)
for k in ('original','TREE_NODES_result','SHARED_NODES_result','SHARED_OPS_result','vs11'):
    print(k,Counter(r[k] for r in rows))
print(max(r['all_cpu'] for r in rows),Counter(r['reference_at_floor'] for r in rows if r['vs11']=='-'))
