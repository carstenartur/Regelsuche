"""Exploratory grouped selection. Score only after all choices have been written."""
import csv,json
from collections import Counter
from pathlib import Path
import numpy as np

def result(a,b):
    return 'tie' if abs(a-b)<=1e-8 else 'win' if a<b else 'loss'
cpu={}
for f in Path('cv').glob('w[0-9]*'):
    for line in f.read_text().splitlines():
        d,status,seconds,rss=line.split()
        assert status=='0' and float(seconds)<=45 and d not in cpu
        cpu[d]=float(seconds)
assert len(cpu)==54
cases={r['dataset']:r for r in csv.DictReader(open('cases.csv'))}
rows=[]
for r in csv.DictReader(open('forecast.csv')):
    d=r['dataset']
    y=np.loadtxt('truth/'+d+'.csv',ndmin=1)
    lines=Path('cv/rs',d+'.tsv').read_text().splitlines()
    winner,sse,pred=lines[0].split('\t')
    values=np.array(json.loads(pred))
    assert y.shape==values.shape and np.isfinite(values).all()
    err=float(np.sqrt(np.mean((values-y)**2)))/float(r['sd'])
    if winner.startswith('menu/'):assert abs(err-float(r['transfer']))<1e-10
    stages=dict(line.split('\t') for line in lines[1:])
    oracle_stage=cases.get(d,{}).get('stage','')
    other=stages.get(oracle_stage,'')
    reason='control'
    if d in cases:
        reason=('missing' if other=='' else 'selected' if winner==oracle_stage else
                'tie' if float(other)==float(sse) else 'nonfinite' if not np.isfinite(float(other)) else 'higher')
    rows.append(dict(archive_stage=oracle_stage,archive_stage_sse=other,stage_decision=reason,dataset=d,group='gap' if d in cases else 'control',winner=winner,
                     shared_stages=len(lines)-1,inner_sse=sse,original=r['transfer'],expanded=err,cpu=cpu[d],
                     **{'vs_'+k:result(err,float(r[k])) for k in ('transfer','envelope','cat','extra','forest','xgb','hist','lgb','ridge','linear','kernel','mean')}))
with open('validation.csv','w') as stream:
    writer=csv.DictWriter(stream,rows[0],lineterminator='\n')
    writer.writeheader()
    writer.writerows(rows)
for group in [rows,[r for r in rows if r['group']=='gap'],[r for r in rows if r['group']=='control']]:
    print(len(group),np.median([float(r['original']) for r in group]),np.median([r['expanded'] for r in group]),
          max(r['cpu'] for r in group),sum(not r['winner'].startswith('menu/') for r in group))
    for k in ['vs_transfer','vs_envelope','vs_cat','vs_extra']:print(k,Counter(r[k] for r in group))
    print('wins',[r['dataset'] for r in group if r['vs_envelope']!='loss'])
