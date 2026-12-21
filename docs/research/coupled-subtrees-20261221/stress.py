"""Fresh stress controls after revising the exponential dictionary."""
import json,hashlib
from pathlib import Path
import numpy as np
root=Path('stress')
root.mkdir()
cases={}
for group in range(8):
    for seed in range(3):
        key=hashlib.sha256(f'range-confirm-20261221-{group}-{seed}'.encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        a,b=rng.uniform(.25,.85,2)
        shift=rng.uniform(70,220)
        info=dict(group=group,seed=seed,panel='stress')
        for part,n in [('train',144),('external',216)]:
            x=-shift-rng.uniform(0,240,n) if part=='train' else -rng.uniform(4,55,n)
            y=[a*np.sqrt(-x)+b*np.sin(x)/x,a*np.log(-x)+b*np.cos(x),
               a*np.sin(x)+b/x,a*np.cos(x)+b*np.log(-x)/x,
               a*np.arctan(x)+b/np.sqrt(-x),a*np.log(-x)**2+b/x,
               a*np.exp(x+shift),a*np.exp(x+shift)+b*np.log(-x)][group]
            data=np.array([n,1],dtype='>i4').tobytes()+np.column_stack((x,y)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(data)
            info[part]=hashlib.sha256(data).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
