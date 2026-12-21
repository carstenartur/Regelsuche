"""Generate controlled structural families with extrapolation and shuffled input axes."""
import json,hashlib,numpy as np
from pathlib import Path
root=Path('confirm')
root.mkdir()
out={}
for i in range(32):
    key=hashlib.sha256(f'inverse-tree-c-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    order=rng.permutation(3)
    a,b,c,d=rng.uniform(-.35,.35,4)
    g=i//8
    info=dict(group=i,label=['atan-chain','divide-sine','deep-input','unseen-kernel'][g])
    for part,n in [('train',163),('external',223)]:
        X=rng.uniform(.45,1.35,(n,3))
        if part=='external':X[:,order[0]]=rng.uniform(1.4,1.95,n)
        x,y,z=X[:,order].T
        u=np.exp(x/1.) if i%2 else 1/x
        v=np.cos(y)
        t=a+b*u+c*v+d*u*v
        if g==0:Y=np.arctan(np.tanh(t))
        elif g==1:Y=np.sin(t*.3)/z
        elif g==2:Y=np.tanh(a+b*np.sin(np.log(x))+c*y)
        else:Y=np.exp(-((x-y)**2+(z-a)**2))
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
