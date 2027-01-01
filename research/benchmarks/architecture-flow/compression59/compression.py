"""Reconcile each selected candidate, direct cost, and bitwise-identical predictions with #1867."""
import csv,statistics,struct,json
from pathlib import Path
import compare
from collections import Counter

rows=[]
for r in csv.DictReader(open('details.csv')):
    d=r['dataset']
    pool=compare.candidates(Path('new'),d)
    old=compare.candidates(Path('base'),d)
    costs=list(map(int,Path('new/rs/'+d+'.cost').read_text().splitlines()))
    assert len(costs)==len(pool)
    def bits(k):
        return [struct.pack('>d',v) for v in json.loads(Path(k+'/rs/'+d+'.pred').read_text())]
    assert bits('base')==bits('new') and r['old']==r['new'],d
    data=dict(dataset=d,n=r['n'],rmse=r['new'],old_cpu=r['old_cpu'],new_cpu=r['new_cpu'])
    stages=['compress/share','compress/merge','compress/local']
    prefix=[i for i,v in enumerate(pool) if v.stage not in stages]
    j=compare.winner([pool[i] for i in prefix])
    assert pool[prefix[j]]==old[compare.winner(old)],d
    for name in ['before','share','merge','local']:
        prefix.extend(i for i,v in enumerate(pool) if v.stage=='compress/'+name)
        winner=prefix[compare.winner([pool[i] for i in prefix])]
        data[name]=pool[winner].operations
        data[name+'_direct']=costs[winner]
    assert pool[winner]==pool[compare.winner(pool)]
    for suffix in ('','_direct'):
        vals=[data[name+suffix] for name in ('before','share','merge','local')]
        assert vals==sorted(vals,reverse=True)
    data['saved']=data['before']-data['local']
    data['compact_before'],data['compact_after']=[min(v.operations for v in entries if v.rmse<=float(r['new'])+float(r['tol'])) for entries in (old,pool)]
    data['winner']=r['stage']
    rows.append(data)
assert len(rows)==59
with open('compression.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
for suffix in ('','_direct'):
    for label in ('before','share','merge','local'):
        x=[r[label+suffix] for r in rows]
        print(label+suffix,sum(x),statistics.median(x),max(x))
    for a,b in zip(('before','share','merge','before'),('share','merge','local','local')):
        print(a,b,suffix,sum(r[a+suffix]>r[b+suffix] for r in rows))
print('tolerance',[(k,statistics.median(r[k] for r in rows),sum(r[k] for r in rows)) for k in ('compact_before','compact_after')])
print('biggest',sorted(((r['saved'],r['dataset']) for r in rows),reverse=True)[:5])
