"""Fixed training draws with separately sampled extrapolation rows and permuted input order."""
from pathlib import Path
import numpy as np
import hashlib,json
root=Path("novel")
root.mkdir()
cases={}
ops=[np.sin,np.arctan,np.tanh]
for g in range(24):
    for seed in range(3):
        key=hashlib.sha256(f"grove-a-{g}-{seed}".encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        a,b,c,d,e,f=rng.uniform(.31,1.22,6)*rng.choice([-1,1],6)
        order=rng.permutation(4)
        panel=("separate","overlap","third","deep","product","offset")[g//4]
        info=dict(group=g,seed=seed,panel=panel if seed<2 else "noise")
        for part,n in [("train",144),("external",240)]:
            X=rng.uniform(-.65,.65,(n,4))
            if part=="external":X[:,order[0]]=rng.choice([-1,1],n)*rng.uniform(.72,1.05,n)
            x,y,z,t=X[:,order].T
            u=ops[g%3](a*x+b*(y**2 if g%2 else x*y))
            v=ops[(g+1)%3](c*(x if panel=="overlap" else t)+d*z*t)
            value=e*u+f*v
            if panel=="third":value+=.6*np.cos(u*y)
            if panel=="deep":value+=.47*np.arctan(v*x)+.38*np.sin(u*z)
            if panel=="product":value=e*u*v
            if panel=="offset":value=e*u+f*np.tanh(v+.37*z)+.23
            if g%4==1:value=np.tanh(value)
            if g%4==2:value=np.sin(value)
            if g%4==3:value=np.exp(value)
            if seed==2 and part=="train":value+=rng.normal(0,1e-4,n)
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
