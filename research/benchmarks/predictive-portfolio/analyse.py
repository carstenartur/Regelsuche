from pathlib import Path
import json
import numpy as np
import pandas as pd
out=[]
for file in sorted(Path('results').glob('*.json')):
 r=json.loads(file.read_text())
 name=r['name']; arm=r['arm']; ds=name.split('-')[0]
 if arm=='plus': continue
 y=np.load('work/'+name+'.npz')['test_y']
 p=np.load(file.with_suffix('.npy'))
 assert np.isfinite(p).all() and p.shape==y.shape and r['seconds']<=45
 log=Path('work/'+name+'-'+arm+'.log')
 info=log.read_text() if log.exists() else ''
 out.append(dict(dataset=ds,name=name,arm=arm,n=len(y),sse=sum((p-y)**2),absolute=sum(abs(p-y)),cpu=r['seconds'],winner=r['chosen']['config'],profiles=info.count('Score[family=profile/')>0))
pd.DataFrame(out).to_csv('measurements.csv',index=False)
