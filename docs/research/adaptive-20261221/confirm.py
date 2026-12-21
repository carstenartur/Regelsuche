"""Fresh draws after locking the ordering. Include model mismatch and nuisance columns."""
import hashlib,json,numpy as np
from pathlib import Path
root=Path("confirm")
root.mkdir()
rows={}
for i in range(24):
    key=hashlib.sha256(f"paired-holdout-20261221-{i}".encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    a,b,c,d=rng.uniform(-1.3,1.3,4)
    order=rng.permutation(4)
    info=dict(group=i,panel=['fraction','mixed','beyond'][i//8])
    for part,n in [('train',168),('external',211)]:
        X=rng.uniform(.14,1.21,(n,4))
        if part=='external': X[:,order[1]]+=.48
        x,y,z,t=X[:,order].T
        u=[np.sqrt,np.cos,np.sin,np.log][i%4](x)
        v=[np.sqrt,np.cos][i//4%2](y)
        if i<8:value=(b+a*u+c*v)/(1+.15*d*u+.22*a*v)
        elif i<16:value=a*u+b*v*v+c*u*v+d*u*u
        else:value=(b+a*u+c*v)/(1+.12*d*u*v+.21*np.sin(z))
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    rows[key]=info
(root/'manifest.json').write_text(json.dumps(rows,sort_keys=True,indent=2))
