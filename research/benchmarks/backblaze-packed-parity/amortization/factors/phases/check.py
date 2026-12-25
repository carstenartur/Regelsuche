import json
from pathlib import Path
import numpy as np
import pandas as pd
import sys

if len(sys.argv)>1:
    data=[]
    for path in sorted(Path(sys.argv[1]).glob('*.json')):
        entry,=json.loads(path.read_text())
        entry.pop('jvm',None)
        entry['block']=int(path.name[0])
        data.append(entry)
    assert len(data)==20
    Path('check.json').write_text(json.dumps(data,indent=2)+'\n')

rows=[]
for d in json.loads(Path('check.json').read_text()):
    v=np.array(d['primaryMetric']['rawData'])
    assert v.shape==(1,6) and d['primaryMetric']['scoreUnit']=='us/op'
    rows.append([d['block'],int(d['params']['calls']),d['params']['arm'],v.mean()/1000])
a=pd.DataFrame(rows,columns=['block','n','arm','ms'])
b=a.pivot(index=['n','block'],columns='arm',values='ms')
assert b.shape==(10,2) and b.notna().all().all()
b['gain']=b.default-b.packed
b.to_csv('check.csv',float_format='%.7f')
rng=np.random.default_rng(411)
print(b.round(3))
for n,g in b.groupby('n'):
    print(n,g.mean(),np.percentile(rng.choice(g.gain.values,(20000,5)).mean(axis=1),[2.5,97.5]))
