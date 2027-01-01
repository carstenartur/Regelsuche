"""Score frozen decisions. Run from the evidence directory after all JVMs have exited."""
import csv
import json
import re
from collections import Counter
from pathlib import Path
import numpy as np

def load(path):
    with open(path) as stream:
        return {r['dataset']:r for r in csv.DictReader(stream)}

def compare(a,b):
    if abs(a-b) <= 1e-8:
        return 'tie'
    return 'win' if a < b else 'loss'

def error(raw):
    values = np.array(json.loads(raw))
    assert y.shape == values.shape and np.isfinite(values).all()
    return float(np.sqrt(np.mean((values-y)**2)))/float(ref['sd'])

root = Path(__file__).resolve().parent.parent
old = load(root/'graph54/validation.csv')
refs = load(root/'transfer54/forecast.csv')
costs = {}
for path in Path('.').glob('w[0-9]*'):
    for line in path.read_text().splitlines():
        d,status,cpu,rss = line.split()
        assert d not in costs and status == '0' and float(cpu) <= 45,line
        costs[d] = float(cpu)
assert len(costs) == 54 and refs.keys() == costs.keys() == old.keys()
rows = []
for d,ref in refs.items():
    y = np.loadtxt('truth/'+d+'.csv',ndmin=1)
    assert len(y) == int(ref['test'])
    lines = Path('rs',d+'.tsv').read_text().splitlines()
    stage,key,sse,pred = lines[0].split('\t')
    control,loss,other = lines[1].split('\t')
    opaque = int(lines[2].split('\t')[1])
    counts = Counter(line.split('status=')[1][:-1] for line in lines[3:])
    eligible = [line for line in lines[3:] if line.endswith('status=ELIGIBLE]')]
    best = min(eligible,key=lambda line:float(line.split('total=')[1].split(',')[0]))
    assert best.startswith(f'Score[key=Key[stage={stage}, structure={key}],')
    assert float(best.split('total=')[1].split(',')[0]) == float(sse)
    groups = len(np.unique(np.loadtxt('data/'+d+'.csv',delimiter=',',ndmin=2)[:,:-1],axis=0))
    assert len(re.search(r'errors=\[([^]]+)\]',best)[1].split(',')) == min(3,groups)
    same_stage = [line for line in eligible if line.startswith(f'Score[key=Key[stage={control}, structure=')]
    a,b,c = error(pred),error(other),float(old[d]['expanded'])
    limit = float(ref['envelope'])
    assert compare(c,limit) == old[d]['vs_envelope']
    rows.append(dict(dataset=d,test=len(y),cpu=costs[d],previous=old[d]['winner'],paired=control,
                     stable=stage,structure=key,paired_sse=loss,stable_sse=sse,
                     paired_stage_eligible=len(same_stage),eligible=len(eligible),missing_fold=counts['MISSING_FOLD'],
                     missing_refit=counts['MISSING_REFIT'],nonfinite=counts['NONFINITE'],opaque=opaque,
                     previous_error=c,paired_error=b,stable_error=a,best=ref['best'],envelope=limit,
                     previous_result=compare(c,limit),paired_result=compare(b,limit),
                     vs_previous=compare(a,c),vs_paired=compare(a,b),paired_vs_previous=compare(b,c),
                     **{'vs_'+k:compare(a,float(ref[k])) for k in
                        ('envelope','cat','extra','forest','xgb','hist','lgb','ridge','linear','kernel','mean')}))
assert sum(r['test'] for r in rows) == 1216
with open('results.csv','w') as stream:
    writer = csv.DictWriter(stream,rows[0],lineterminator='\n')
    writer.writeheader()
    writer.writerows(rows)
for k in ('previous_result','paired_result','paired_vs_previous','vs_previous','vs_paired','vs_envelope','vs_cat','vs_extra'):
    print(k,Counter(r[k] for r in rows))
for k in ('previous_error','paired_error','stable_error','cpu'):
    print(k,np.median([r[k] for r in rows]),max(r[k] for r in rows))
for k in ('eligible','missing_fold','missing_refit','nonfinite','opaque'):
    print(k,sum(r[k] for r in rows))
print('paired stage with no eligible structure',sum(r['paired_stage_eligible']==0 for r in rows))
print(Counter((r['previous_result'],r['vs_envelope']) for r in rows))
for r in rows:
    if r['vs_envelope'] != 'loss' or r['previous_result'] != 'loss':
        print(r['dataset'],r['previous_result'],r['vs_envelope'])
