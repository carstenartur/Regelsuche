from pathlib import Path
import json,csv,math,statistics
from collections import defaultdict
from collections import Counter
methods='extra forest hist rbf xgb cat lgb'.split()
rows=[]
for r in csv.DictReader(open('details.csv')):
    d=r['dataset'];tol=float(r['tol'])
    row=dict(dataset=d)
    errors={}
    cpu=0
    for m in methods:
        record=json.loads(Path('ref/'+d+'_'+m+'.json').read_text())
        e=min(v[0] for v in record['pool'])
        cpu+=record['cpu']
        errors[m]=e
        row[m]=e
    row['cpu']=cpu
    assert cpu<45,(d,cpu)
    row['best']=min(errors,key=errors.get)
    new=float(r['new'])
    row['comparison']='=' if abs(new-min(errors.values()))<=tol else '+' if new<min(errors.values()) else '-'
    samples=defaultdict(list)
    for record in csv.reader(open('data/'+d+'.csv')):
        samples[tuple(map(float,record[:-1]))].append(float(record[-1]))
    floor=math.sqrt(sum(sum((y-statistics.mean(ys))**2 for y in ys) for ys in samples.values())/int(r['n']))
    row.update(floor=floor,new_at_floor=new<=floor+tol,best_at_floor=min(errors.values())<=floor+tol)
    rows.append(row)
with open('models.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
print('tree+kernel',Counter(r['comparison'] for r in rows),max(r['cpu'] for r in rows))

print(Counter((a['comparison'],a['new_at_floor'],a['best_at_floor']) for a in rows))
