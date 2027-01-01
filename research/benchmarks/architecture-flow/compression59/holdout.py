"""Fresh predictions on the same held-out input groups as in the partition study."""
from pathlib import Path
import numpy as np
import csv, subprocess, os, json
from collections import Counter

prior=list(csv.DictReader(open(Path(__file__).resolve().parent.parent/'regions59'/'holdout.csv')))
names=[r['dataset'] for r in prior]
assert len(names)==25
path=Path('folds')
subprocess.run(['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx710m','-cp',os.environ['CP'],
                'de.regelsuche.math.algorithms.scientific.CompressionHoldout',*names],check=True)
rows=[]
for r in prior:
    name=r['dataset']
    y=np.loadtxt('data/'+name+'.csv',delimiter=',')[:,-1]
    before,after=[np.array(json.loads((path/(name+suffix)).read_text())) for suffix in ('.pred','.compact')]
    assert abs(float(r['partition'])-np.sqrt(np.mean((before-y)**2)))<=float(r['tol'])
    rmse=float(np.sqrt(np.mean((after-y)**2)))
    delta=rmse-float(r['partition'])
    rows.append(dict(dataset=name,n=len(y),old=r['partition'],new=rmse,changed=int(sum(before!=after)),
                     result='=' if abs(delta)<=float(r['tol']) else '+' if delta<0 else '-'))
with open('holdout.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n')
    w.writeheader();w.writerows(rows)
print(Counter(r['result'] for r in rows),sum(r['changed'] for r in rows))
