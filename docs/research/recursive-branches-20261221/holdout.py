"""Last panel, generated after freezing the two-step projection."""
from pathlib import Path
import numpy as np
import hashlib,json
root=Path("holdout")
root.mkdir()
cases={}
ops=[np.sin,np.arctan,np.tanh]
for g in range(12):
    for seed in range(2):
        key=hashlib.sha256(f"cascade-holdout-a-{g}-{seed}".encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        a,b,c,d,e,h=rng.uniform(.36,1.08,6)
        order=rng.permutation(4)
        info=dict(group=g,seed=seed,panel='cascade')
        for part,n in [("train",160),("external",240)]:
            X=rng.uniform(-.7,.7,(n,4))
            if part=='external':X[:,order[1]]=rng.choice([-1,1],n)*rng.uniform(.8,1.11,n)
            x,y,z,t=X[:,order].T
            u=ops[g%3](a*x+y*y)
            v=ops[g//3%3](b*t+x*z)
            w=np.cos(u*(x if g<6 else t))
            value=c*u+d*v-e*w+.15*h*ops[(g+1)%3](w*y)
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
