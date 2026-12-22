"""Reconcile numeric, export and author results by the exact matrix ID."""
from pathlib import Path
import math,csv,json
from audit import numbers
status={}
for line in Path('results/symbol.tsv').read_text().splitlines():
    k,arm,outcome=line.split('\t')
    assert (k,arm) not in status
    status[k,arm]=outcome
assert len(status)==1792
with open('results/cases.tsv','w',encoding='utf-8') as out:
    table=csv.writer(out,delimiter='\t')
    arms=['replay','improved','robust']
    table.writerow(['id','task','seed','family']+[a+'_'+metric for a in arms for metric in
            ['hit','nonfinite','relative_l2','seconds']]+['author_joint','author_robust'])
    for folder,n in [('development',768),('independent',128),('sr',133),('noise',133),('fm',96)]:
        erbench=folder in ['development','independent']
        meta=json.load(open(folder+'/manifest.json')) if erbench else {}
        data=[numbers(folder,a) for a in arms]
        assert len(data[0])==n and data[0].keys()==data[1].keys()==data[2].keys()
        for key in sorted(data[0]):
            assert all(0<=d[key][3]<=30 for d in data)
            identity=key.split('/')[1]
            m=meta.get(identity,{})
            if erbench:assert all((key,a) in status for a in ['replay','robust'])
            table.writerow([key,m.get('task',identity),m.get('seed',''),m.get('group','')]+
                     [v for d in data for v in d[key][:4]]+[status.get((key,a),'') for a in ['replay','robust']])
