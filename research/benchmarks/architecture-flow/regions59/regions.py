"""Audit all 59 archives at several partition sizes and against the eleven controls."""
from pathlib import Path
from collections import Counter
import csv,statistics

rows=[]
for r,m in zip(csv.DictReader(open('details.csv')),csv.DictReader(open('models.csv')),strict=True):
    d=r['dataset']
    assert d==m['dataset']
    tol=float(r['tol'])
    ref=min(float(r['ref']),float(m[m['best']]))
    def outcome(value,target=ref):
        return '=' if abs(value-target)<=tol else '+' if value<target else '-'
    events=list(csv.reader(open('new/rs/'+d+'.events'),delimiter='\t'))
    terminal=[v for v in events if v[1].startswith('flow/') and v[2] in ('SELECTED','HIGHER_RMSE','TIE_BREAK')]
    winner,=[v for v in terminal if v[2]=='SELECTED']
    assert all(v[4]==winner[3] for v in terminal)
    before=min(float(v[5]) for v in terminal if not v[1].startswith('flow/partition/'))
    assert outcome(before,float(r['old']))=='='
    data=dict(dataset=d,n=r['n'],old=r['old'],new=r['new'],best11=ref,control=m['best'] if ref<float(r['ref']) else r['method'],
              floor=m['floor'],original=outcome(before),current=outcome(float(r['new'])),stage=r['stage'])
    sizes={(s,i,k):int(float(z)) for _,s,k,i,_,z in events if s.startswith('partition/') and k in ('SINGLETONS','SHARED_OPS')}
    cuts=[(float(z),int(s.split('/')[-1]),sizes[s[5:],i,'SINGLETONS'],sizes[s[5:],i,'SHARED_OPS'])
          for _,s,_,i,_,z in terminal if s.startswith('flow/partition/')]
    data['at_floor']=float(r['new'])<=float(m['floor'])+tol
    data['all_cpu']=float(m['cpu'])+float(r['ref_cpu'])
    assert data['all_cpu']<=45
    for label,check in [('leaves8',lambda l,s,k:l<=8),('leaves32',lambda l,s,k:l<=32),
                        ('no_singletons',lambda l,s,k:s==0),('shared1024',lambda l,s,k:k<=1024),
                        ('old_tree_size',lambda l,s,k:(l-1)*15<=int(r['old_ops']))]:
        data[label]=outcome(min([before]+[e for e,l,s,k in cuts if check(l,s,k)]))
    if cuts:
        e,l,s,k=min(cuts)
        data.update(tree_error=e,leaves=l,singletons=s,shared=k,expanded=15*(l-1))
    rows.append(data)
with open('regions.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n',restval='')
    w.writeheader();w.writerows(rows)
losses=[r for r in rows if r['original']=='-']
assert len(rows)==59 and len(losses)==25
for k in ('original','current','at_floor','leaves8','leaves32','no_singletons','shared1024','old_tree_size'):
    print(k,Counter(r[k] for r in rows),Counter(r[k] for r in losses))
for k in ('leaves','singletons','shared','expanded'):
    print(k,statistics.median(r[k] for r in losses),sum(r[k] for r in losses))
print(max(r['all_cpu'] for r in rows),sum(int(r['n']) for r in losses))
compact=[]
for r,s,t in zip(rows,csv.DictReader(open('details.csv')),csv.DictReader(open('restricted.csv')),strict=True):
    assert r['dataset']==s['dataset']==t['dataset']
    tol=float(s['tol'])
    err=min(float(s['old']),float(t['restricted']))
    assert outcome(err,float(r['best11']))==r['shared1024']
    assert (t['replayed']=='true')==s['stage'].startswith('partition/')
    with open('new/rs/'+r['dataset']+'.tsv') as archive:
        best=min((int(k),float(e),stage) for stage,e,k,_ in csv.reader(archive,delimiter='\t') if float(e)<=float(s['new'])+tol)
    compact.append(dict(dataset=r['dataset'],old=s['old_ops'],raw=s['new_ops'],compact=best[0],error=best[1],
                        stage=best[2],vs11=outcome(best[1],float(r['best11']))))
with open('compact.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=compact[0],lineterminator='\n')
    w.writeheader();w.writerows(compact)
print('compact',statistics.median(c['compact'] for c in compact),Counter(c['vs11'] for c in compact))
print('avoided',sum(int(c['raw'])>c['compact'] for c in compact))
