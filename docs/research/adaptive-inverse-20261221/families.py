import numpy as np, json, hashlib
from pathlib import Path
out={}
root=Path("families")
root.mkdir()
for i in range(72):
    label=['sum','product','nested','sin','cos','square','noise','outlier','control'][i//8]
    key=hashlib.sha256(f'paths-a-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    perm=rng.permutation(3)
    a,b,c=rng.uniform(.25,.65,3)
    info=dict(label=label,group=i)
    for part,n in [('train',144),('external',207)]:
        X=rng.uniform(.25,1.45,(n,3))
        if part=='external': X[:,perm[0]]=rng.uniform(1.47,1.85,n)
        x,y,z=X[:,perm].T
        u=np.sin(x) if i%2 else np.log(x)
        v=np.sqrt(y) if i%4<2 else np.cos(y)
        t=a+b*u-c*v
        h=10*b*x+11*c*y-a
        Y={'sum':np.cos(z)+np.exp(t),'product':np.sin(z)*np.tanh(t),
           'nested':np.exp(np.sin(z)+t),'sin':np.sin(h),'cos':np.cos(h),
           'square':(a+b*x-c*y-.4)**2,'noise':np.exp(t),'outlier':np.tanh(t),
           'control':np.sin(x*y+z*z)}[label]
        if part=='train' and label in ('noise','outlier'):
            Y+=rng.normal(0,1e-4,n)
            if label=='outlier':Y[::21]+=.025
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
