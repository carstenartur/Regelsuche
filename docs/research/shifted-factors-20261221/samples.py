"""New families and paired noise levels. Within family the latent function and inputs stay fixed."""
from pathlib import Path
import numpy as np
import hashlib,json
root=Path('fresh')
root.mkdir()
cases={}
ops=[np.sin,np.tanh,np.arctan]
for g in range(24):
    rng=np.random.default_rng(358100+g)
    a,b,c,d,e,f=rng.uniform(.36,1.3,6)*rng.choice([-1,1],6)
    p,q,r=rng.uniform(-.45,.45,3)
    order=rng.permutation(4)
    draws=[]
    for part,n in [('train',160),('external',256)]:
        X=rng.uniform(-.83,.83,(n,4))
        if part=='external':X[:,order[1]]=rng.choice([-1,1],n)*rng.uniform(.86,1.22,n)
        x,y,z,t=X[:,order].T
        u=a*x+b*(x*y if g%2 else y*y)
        v=c*z+d*(z*t if g%3 else t*t)
        A,B=ops[g%3],ops[(g//3+1)%3]
        val=[lambda:e*A(u)*B(v), lambda:e*A(u+p)+f*B(v+q)+r,
             lambda:e*A(u+p)*B(v+q)+r,lambda:e*A(u)+f*np.tanh(B(v)+q*x)+r][g//6]()
        draws.append((part,X,val))
    for mode in ('clean','low','high','spikes'):
        key=hashlib.sha256(f'prong-v1-{g}-{mode}'.encode()).hexdigest()[:24]
        info=dict(group=g,seed=358100+g,mode=mode,panel=['product','shift','both','nested'][g//6])
        for part,X,val in draws:
            y=val.copy()
            if part=='train' and mode!='clean':
                y+=rng.normal(0,{'low':1e-4,'high':.01,'spikes':.001}[mode],len(y))
                if mode=='spikes':
                    ix=rng.choice(len(y),8,replace=False)
                    y[ix]+=rng.choice([-1,1],8)*.16
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,y)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
