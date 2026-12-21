"""Additional confirmation after freezing the residual shortlist. Two independent draws per structure."""
from pathlib import Path
import numpy as np
import hashlib,json
root=Path("confirm")
root.mkdir()
cases={}
ops=[np.sin,np.arctan,np.tanh]
for g in range(18):
    for seed in range(2):
        key=hashlib.sha256(f"grove-confirm-v1-{g}-{seed}".encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        a,b,c,d,e=rng.uniform(.32,.94,5)
        order=rng.permutation(4)
        info=dict(group=g,seed=seed,panel=['child','grandchild','siblings'][g//6])
        for part,n in [("train",152),("external",224)]:
            X=rng.uniform(-.75,.75,(n,4))
            if part=='external':X[:,order[2]]=rng.choice([-1,1],n)*rng.uniform(.8,1.15,n)
            x,y,z,t=X[:,order].T
            u=ops[g%3](a*x+y*z)
            v=ops[(g+1)%3](b*t-z*z)
            w=np.cos(u*(x if g%6<3 else y))
            value=c*u-d*v+e*w
            if g//6==1:value+=.12*ops[(g+2)%3](w*z)
            if g//6==2:value+=.19*np.cos(v*x)
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
