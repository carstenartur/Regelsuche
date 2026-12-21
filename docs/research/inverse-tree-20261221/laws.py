"""Generate controlled structural families with extrapolation and shuffled input axes."""
import json,hashlib,numpy as np
from pathlib import Path
root=Path('laws')
root.mkdir()
out={}
for i in range(56):
    key=hashlib.sha256(f'inverse-tree-a-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    order=rng.permutation(3)
    a,b,c,d=rng.uniform(-.35,.35,4)
    g=i//8
    info=dict(group=i,label=['direct','outer','chain','sibling','shared','branch','noise'][g])
    for part,n in [('train',144),('external',207)]:
        X=rng.uniform(.28,1.15,(n,3))
        if part=='external':X[:,order[0]]=rng.uniform(1.19,1.72,n)
        x,y,z=X[:,order].T
        u=[np.log,np.sin,np.cos,np.sqrt][i%4](x)
        v=[np.sin,np.sqrt][i//4%2](y)
        t=a+b*u+c*v+d*u*v
        if g==0:Y=t
        elif g==1:Y=[np.tanh,np.arctan,np.exp,np.sin][i%4](t)
        elif g==2:Y=np.exp(np.tanh(t)) if i%2 else np.tanh(np.exp(t))
        elif g==3:Y=np.tanh(t)*z if i%2 else np.exp(t)+z
        elif g==4:Y=np.tanh(a+(b+c*u)*(u+v))
        elif g==5:Y=np.sin(5*x+3*y)
        else:
            Y=np.exp(np.tanh(t))
            if part=='train':Y+=rng.normal(0,1e-4,n)
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
