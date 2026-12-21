"""Outer validation on tails not used in learning. Groups of eight independent draws."""
import json,hashlib,numpy as np
from pathlib import Path
root=Path('laws')
root.mkdir()
out={}
for i in range(48):
    key=hashlib.sha256(f'outer-v1-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    a,b,c,d=rng.uniform(.25,1.1,4)
    order=rng.permutation(3)
    g=i//8
    info=dict(group=i,label=['interaction','quotient','composition','pole','growth','ambiguous'][g])
    for part,n in [('train',144),('external',211)]:
        X=rng.uniform(.37,1.22,(n,3))
        if part=='external': X[:,order[0]]=rng.uniform(1.25,1.81,n)
        x,y,z=X[:,order].T
        u=[np.log,np.sin,np.cos,np.sqrt][i%4](x)
        v=[np.sqrt,np.sin][i//4%2](y)
        w=np.cos(z)
        if g==0:Y=(a+b*u-c*v)/(1+.17*d*u*v+.22*c*w)
        if g==1:Y=(a+b*u+c*v)/(1+.22*d*u/(1+v*v)+.14*c*w)
        if g==2:Y=(a-b*u+c*v)/(1+.15*d*np.sin(u+v)+.2*b*w)
        if g==3:Y=(a+b*x)/(1-x/(1.88+.12*d))
        if g==4:Y=np.exp(a*x*x+b*x)+c
        if g==5:
            Y=a+b*x+c*np.sin(d*x)
            if part=='train':Y+=rng.normal(0,1e-5,n)
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
