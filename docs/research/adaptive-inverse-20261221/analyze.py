from pathlib import Path
import math,csv,statistics,json
from collections import defaultdict

def read(*patterns):
    result={}
    for pattern in patterns:
        for path in sorted(Path('.').glob(pattern)):
            for line in path.read_text().splitlines():
                row=line.split('\t')
                assert len(row)==40 and row[0] not in result
                result[row[0]]=row
    return result

old=read('previous.tsv','tree?.tsv','fresh/tree?.tsv')
new=read('paths?.tsv','fresh/paths?.tsv')
for arm,rows in [('tree',old),('paths',new)]:
    for key,row in read('retry/'+arm+'.tsv').items():
        assert rows[key][1]=='TIME_LIMIT' and row[1]=='COMPLETED'
        rows[key]=row

probes=defaultdict(dict)
arms=['all','noSibling','noBranch','ordinary','static']
for row in csv.DictReader(open('probes.tsv'),delimiter='\t'):
    assert int(row['units'])<=3000000 and row['arm'] not in probes[row['id']]
    probes[row['id']][row['arm']]=row

panels=defaultdict(list)
records=[]
for panel in 'families blind history prior independent safety laws confirm'.split():
    manifest=json.load(open(panel+'/manifest.json'))
    for key,item in manifest.items():
        a,b=old[key],new[key]
        for r in (a,b):
            assert r[1] in ('EVALUATION_LIMIT','COMPLETED') and int(r[2])<=20000000 and int(r[3])<=20000000
        label=item.get('label',panel)
        rec=dict(id=key,panel=panel,label=label,group=item['group'],units=int(b[4]),offered=int(b[5]))
        for arm in arms:
            q=probes[key][arm]
            rec[arm]=int(q['external']=='true')
            rec[arm+'_error']=float(q['error'])
            rec[arm+'_pairs']=int(q['pairs'])
            rec[arm+'_limited']=int(q['status']=='GENERATION_LIMIT')
        for arm,r in [('old',a),('new',b)]:
            rec[arm+'_rank']=int(r[13]=='true')
            for i,rule in [(14,'std'),(18,'val')]:
                rec[arm+'_'+rule]=int(r[i]=='true')
                rec[arm+'_'+rule+'_error']=float(r[i+1])
        records.append(rec)
        panels[panel].append(rec)
        if panel in ('families','blind'): panels['  '+label].append(rec)
        if label in ('noise','noisy','spikes','outlier') and panel in ('families','blind'):
            panels['noiseTotal'].append(rec)
assert len(records)==len(old)==len(new)==len(probes)==747

def save(path,rows):
    with open(path,'w') as f:
        w=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

def median(values):
    return statistics.median(values) if values else None

save('pairs.tsv',records)
totals=[]
for name,rows in panels.items():
    line=dict(panel=name,n=len(rows))
    for k in 'old_std new_std old_val new_val old_rank new_rank offered all noSibling noBranch ordinary static all_limited static_limited'.split():
        line[k]=sum(r[k] for r in rows)
    for k in ('all_pairs','static_pairs'):
        line[k]=median([r[k] for r in rows])
    for rule in ('std','val'):
        for change,label in [(1,'won'),(-1,'lost')]:
            line[rule+'_'+label]=sum(r['new_'+rule]-r['old_'+rule]==change for r in rows)
    for left,right in [('old_std','new_std'),('old_val','new_val'),('ordinary','all')]:
        both=[(r[left+'_error'],r[right+'_error']) for r in rows
              if math.isfinite(r[left+'_error']) and math.isfinite(r[right+'_error'])]
        line[right+'_paired']=len(both)
        line[right+'_lower']=sum(x>y for x,y in both)
        line[right+'_higher']=sum(x<y for x,y in both)
        line[left+'_median']=median([x for x,y in both])
        line[right+'_median']=median([y for x,y in both])
    totals.append(line)
save('summary.tsv',totals)
