"""Fresh shifted combinations, different ranges, paired Gaussian and outlier draws."""
import numpy as np
from pathlib import Path
import json,hashlib
root=Path('confirm')
root.mkdir()
cases={}
ops=[np.sin,np.arctan,np.tanh]
for g in range(12):
    rng=np.random.default_rng(358300+g)
    a,b,c,d,e,f=rng.uniform(.25,1.52,6)*rng.choice([-1,1],6)
    p,q,r=rng.uniform(-.6,.6,3)
    order=rng.permutation(4)
    draws=[]
    for part,n in [('train',176),('external',224)]:
        X=rng.uniform(-.94,.94,(n,4))
        if part=='external':X[:,order[2]]=rng.choice([-1,1],n)*rng.uniform(.98,1.24,n)
        x,y,z,t=X[:,order].T
        u=ops[g%3](a*x+b*y*z+p)
        v=ops[g//3%3](c*t+d*x*y+q)
        value=e*u*v+r if g%2 else e*u+f*v+r
        draws.append((part,X,value))
    for mode in ('check_clean','check_noise','check_spikes'):
        key=hashlib.sha256(f'confirmed-v1-{g}-{mode}'.encode()).hexdigest()[:24]
        info=dict(group=g,seed=358300+g,mode=mode,panel='overlap')
        for part,X,value in draws:
            y=value.copy()
            if part=='train' and mode!='check_clean':
                y+=rng.normal(0,.003,len(y))
                if mode=='check_spikes':
                    ix=rng.choice(len(y),6,replace=False)
                    y[ix]+=rng.choice([-1,1],6)*.23
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,y)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
