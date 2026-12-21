"""Paired results. Join ground truth only after every model and external prediction is fixed."""
import csv,json,math,statistics,hashlib
from pathlib import Path
from collections import defaultdict, Counter

def read(*patterns):
    result={}
    for pattern in patterns:
        for path in sorted(Path('.').glob(pattern)):
            for line in path.read_text().splitlines():
                row=line.split('\t')
                assert len(row) in (22,24) and row[0] not in result,(path,line[:48])
                assert int(row[2])<=20000000 and int(row[3])<=20000000
                assert row[1] in ('COMPLETED','EVALUATION_LIMIT','TIME_LIMIT')
                result[row[0]]=row
    return result
def load(path):
    return list(csv.DictReader(open(path+'.tsv'),delimiter='\t'))
def save(path,rows):
    with open(path+'.tsv','w') as f:
        w=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

def med(v):
    return statistics.median(v) if v else ''
arms=['paths','joint','cold']
raw={arm:read(arm+'?.tsv','extra-'+arm+'.tsv') for arm in arms}
failed=set(k for a in raw.values() for k,r in a.items() if r[1]=='TIME_LIMIT')
actual={}
for arm in arms:
    retry=read('retry-'+arm+'.tsv')
    assert set(retry)==failed.intersection(raw[arm])
    assert not any(row[1]=='TIME_LIMIT' for row in retry.values())
    actual[arm]={**raw[arm],**retry}
assert len(actual['paths'])==len(actual['joint'])==740 and len(actual['cold'])==96
probes=defaultdict(dict)
for r in load('probes'):
    assert int(r['units'])<=2400000
    probes[r['id']][r['arm']]=r
assert len(probes)==740
reference={r['id']:r for r in load('reference')}
assert len(reference)==444
groups=defaultdict(list)
records=[]
audit=[]
for panel in 'history prior families blind control hold'.split():
    manifest=json.load(open(panel+'/manifest.json'))
    for key,item in manifest.items():
        rec=dict(id=key,panel=panel,label=item.get('label',panel),group=item['group'],retry=int(key in failed))
        for arm in arms:
            r=actual[arm].get(key)
            for name,i in [('rank',6),('legacyPool',7),('familyPool',8),('std',9),('old',13),('family',17)]:
                rec[arm+'_'+name]=int(r[i]=='true') if r else ''
            for name,i in [('std',9),('old',13),('family',17)]:
                rec[arm+'_'+name+'_error']=float(r[i+1]) if r else ''
                rec[arm+'_'+name+'_first']=int(raw[arm][key][i]=='true') if r else ''
            rec[arm+'_size']=int(r[5]) if r else ''
            rec[arm+'_offered']=int(r[23]) if r and len(r)>22 else ''
        for arm in ('warm','cold'):
            p=probes[key][arm]
            rec['raw_'+arm]=int(p['external']=='true')
            rec['systems_'+arm]=int(p['systems'])
            rec['units_'+arm]=int(p['units'])
        records.append(rec)
        groups[panel].append(rec)
        if panel in ('control','hold'):
            groups['fresh'].append(rec)
            groups['  '+item['label']].append(rec)
        if panel=='history':
            ref=reference[key]
            assert ref['group']==item['group']
            stage=('selected' if rec['joint_family'] else 'selection' if rec['joint_familyPool'] else
                   'shortlist' if rec['joint_rank'] else 'absent')
            audit.append(dict(**ref,stage=stage,original=rec['paths_old'],current=rec['joint_family'],
                              prediction=actual['joint'][key][21]))
assert len(set(r['id'] for r in records))==740
save('pairs',records)
save('diagnosis',audit)
totals=[]
for name,rows in groups.items():
    line=dict(panel=name,n=len(rows))
    for k in ('retry','paths_std','paths_old','paths_family','joint_std','joint_old','joint_family','cold_family',
              'paths_rank','joint_rank','paths_legacyPool','paths_familyPool','joint_legacyPool','joint_familyPool',
              'raw_cold','raw_warm','joint_offered','paths_old_first','joint_family_first','cold_family_first'):
        line[k]=sum(r[k] for r in rows) if rows[0][k]!='' else ''
    for k in ['units_cold','units_warm','systems_cold','systems_warm','joint_size']:
        line[k]=med([r[k] for r in rows])
    for a,b in [('paths_old','joint_family'),('paths_old','paths_family'),('paths_family','joint_family'),('cold_family','joint_family')]:
        prefix=a+'_'+b
        valid=[r for r in rows if r[a]!='' and r[b]!='']
        line[prefix+'_won']=sum(r[b]>r[a] for r in valid)
        line[prefix+'_lost']=sum(r[b]<r[a] for r in valid)
    for k in ['paths_old','paths_family','joint_family']:
        v=[r[k+'_error'] for r in rows if math.isfinite(r[k+'_error'])]
        line[k+'_median']=med(v)
        line[k+'_invalid']=len(rows)-len(v)
    totals.append(line)
save('summary',totals)
struct=[]
for feat in ['all','variableDivisor','variableExponent','nest>=2','inputs=1','inputs=2','inputs=3','inputs>=4',
             'log','sqrt','sin','cos','exp','Pow','Abs','depth>=6','couplings>=3']:
    def include(r):
        if feat=='all':return True
        if '>=' in feat:
            k,n=feat.split('>=')
            return int(r[k])>=int(n)
        if '=' in feat:
            k,n=feat.split('=')
            return int(r[k])==int(n)
        return int(r[feat])>0
    subset=[r for r in audit if include(r)]
    c=Counter(r['stage'] for r in subset)
    struct.append(dict(feature=feat,n=len(subset),groups=len(set(r['group'] for r in subset)),
                       **{k:c[k] for k in ['selected','selection','shortlist','absent']}))
save('structures',struct)
