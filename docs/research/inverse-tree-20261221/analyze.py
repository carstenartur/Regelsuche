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

old=read('previous.tsv','baseline/full?.tsv')
new=read('tree?.tsv','hold/tree?.tsv')
for key,row in read('retry/*.tsv').items():
    assert new[key][1]=='TIME_LIMIT' and row[1]=='COMPLETED'
    new[key]=row

def isolated(name):
    ret=defaultdict(dict)
    for row in csv.DictReader(open(name+'.tsv'),delimiter='\t'):
        assert int(row['units'])<=4000000
        ret[row['id']][row['arm']]=row
    return ret

p=isolated('probes')
tight=isolated('tight')
panels=defaultdict(list)
records=[]
for panel in 'laws confirm prior independent safety history'.split():
    manifest=json.load(open(panel+'/manifest.json'))
    for key,item in manifest.items():
        a,b=old[key],new[key]
        for r in (a,b):
            assert r[1] in ('EVALUATION_LIMIT','COMPLETED') and int(r[2])<=20000000 and int(r[3])<=20000000
        label=item.get('label',panel)
        rec=dict(id=key,panel=panel,label=label,group=item['group'],units=int(b[4]),offered=int(b[5]))
        for arm in ['forward','expanded','tree']:
            q=p[key][arm]
            rec[arm]=int(q['external']=='true')
        rec['raw']=int(q['formula']!='-')
        rec['limited']=int(q['status']=='GENERATION_LIMIT')
        for arm in ['expanded','tree']:
            rec['tight_'+arm]=int(tight[key][arm]['external']=='true') if key in tight else ''
        for arm,r in [('old',a),('new',b)]:
            rec[arm+'_rank']=int(r[13]=='true')
            for i,rule in [(14,'std'),(18,'val')]:
                rec[arm+'_'+rule]=int(r[i]=='true')
                rec[arm+'_'+rule+'_error']=float(r[i+1])
        records.append(rec)
        panels[panel].append(rec)
        if panel in ('laws','confirm'): panels['  '+label].append(rec)
assert len(records)==len(old)==len(new)==len(p)==627 and len(tight)==88

def save(path,rows):
    with open(path,'w') as f:
        w=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

save('pairs.tsv',records)
totals=[]
for name,rows in panels.items():
    line=dict(panel=name,n=len(rows))
    for k in 'old_std new_std old_val new_val old_rank new_rank offered raw forward expanded tree limited tight_expanded tight_tree'.split():
        line[k]=sum(r[k] for r in rows) if rows[0][k]!='' else ''
    for rule in ('std','val'):
        for change,label in [(1,'won'),(-1,'lost')]:
            line[rule+'_'+label]=sum(r['new_'+rule]-r['old_'+rule]==change for r in rows)
        for arm in ('old','new'):
            k=arm+'_'+rule+'_error'
            values=[r[k] for r in rows if math.isfinite(r[k])]
            line[k]=statistics.median(values) if values else None
            line[k+'_invalid']=len(rows)-len(values)
        line[rule+'_changed']=sum(r['old_'+rule+'_error']!=r['new_'+rule+'_error'] and
                not all(math.isnan(r[a+'_'+rule+'_error']) for a in ('old','new')) for r in rows)
    totals.append(line)
save('summary.tsv',totals)
