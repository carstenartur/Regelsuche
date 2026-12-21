import numpy as np, json, hashlib
from pathlib import Path
out={}
root=Path("blind")
root.mkdir()
for i in range(48):
    label=['divide','reverse','phase','cubic','noisy','spikes'][i//8]
    key=hashlib.sha256(f'paths-b-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    perm=rng.permutation(3)
    a,b,c=rng.uniform(.25,.65,3)
    info=dict(label=label,group=i)
    for part,n in [('train',173),('external',211)]:
        X=rng.uniform(.45,1.75,(n,3))
        if part=='external': X[:,perm[0]]=rng.uniform(1.8,2.1,n)
        x,y,z=X[:,perm].T
        u=np.sqrt(x) if i%2 else np.cos(x)
        v=np.log(y)
        t=a-b*u+c*v
        h=12*b*x-14*c*y+a
        Y={'divide':np.log(z)*np.arctan(t),'reverse':np.tanh(np.cos(z)+t),
           'phase':np.cos(h) if i%2 else np.sin(h),'cubic':(a+b*x-c*y)**3,
           'noisy':np.tanh(2*t),'spikes':np.exp(t)}[label]
        if part=='train' and label in ('noisy','spikes'):
            Y+=rng.normal(0,2e-4,n)
            if label=='spikes':Y[::17]-=.04
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
