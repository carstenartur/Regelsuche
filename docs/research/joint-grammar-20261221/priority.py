"""Separate follow-up after observing starvation. Evaluate the schedule including its own fresh controls."""
from analyze import read,save,load,actual
from collections import defaultdict
import json,math,statistics
arms=['paths','joint','early','earlyCold']
data={a:read('check-'+a+'.tsv') for a in arms}
assert all(len(p)==48 for p in data.values())
for a in arms[:2]:data[a].update(actual[a])
data['early'].update(read('early?.tsv'))
first={k:dict(v) for k,v in data.items()}
for a in arms:
    for k,r in read('again-'+a+'.tsv').items():
        assert data[a][k][1]=='TIME_LIMIT'
        data[a][k]=r
panels=defaultdict(list)
records=[]
for panel in 'history prior families blind control hold check'.split():
    for k,item in json.load(open(panel+'/manifest.json')).items():
        r=dict(id=k,panel=panel,label=item.get('label',panel))
        for arm in arms:
            a=data[arm].get(k)
            if a:
                assert a[1]!='TIME_LIMIT'
                if arm in ('early','earlyCold'):assert int(a[22])<=120000
            for key,idx in [('std',9),('val',13),('family',17),('rank',6),('pool',8)]:
                r[arm+'_'+key]=int(a[idx]=='true') if a else ''
            r[arm+'_first']=int(first[arm][k][17]=='true') if a else ''
            r[arm+'_err']=float(a[18]) if a else ''
            r[arm+'_offered']=int(a[23]) if a and len(a)>22 else ''
        records.append(r)
        panels[panel].append(r)
        if panel in ('control','hold'):panels['fresh'].append(r)
        if panel in ('control','hold','check'):panels['  '+r['label']].append(r)
assert len(records)==788 and len(data['early'])==788
save('priority-pairs',records)
totals=[]
for name,rows in panels.items():
    line=dict(panel=name,n=len(rows))
    for k in ['paths_val','paths_family','joint_family','early_family','earlyCold_family','early_std','early_val','early_rank','early_pool','early_offered','early_first']:
        line[k]=sum(r[k] for r in rows) if rows[0][k]!='' else ''
    for a in ['paths_val','paths_family','joint_family']:
        line[a+'_won']=sum(r['early_family']>r[a] for r in rows)
        line[a+'_lost']=sum(r['early_family']<r[a] for r in rows)
    for k in ['paths_err','joint_err','early_err']:
        v=[r[k] for r in rows if math.isfinite(r[k])]
        line[k+'_median']=statistics.median(v) if v else None
        line[k+'_invalid']=len(rows)-len(v)
    totals.append(line)
save('priority',totals)
