"""Fixed independent draws. Inputs, parameters and seeds are disjoint from development."""
from pathlib import Path
import numpy as np
import hashlib,json
root=Path('synthetic')
root.mkdir()
cases={}
for group in range(32):
    for seed in range(3):
        key=hashlib.sha256(f'forks-v1-{group}-{seed}'.encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        a,b=rng.uniform(.25,.55,2)
        panel=('branches' if seed<2 else 'noise') if group<16 else 'outside' if group<24 else 'scale'
        info=dict(group=group,seed=seed,panel=panel)
        for part,n in [('train',128),('external',192)]:
            X=rng.uniform(-.45,.45,(n,4))
            if part=='external':X[:,0]=rng.choice([-1,1],n)*rng.uniform(.5,.8,n)
            x,y,z,t=X.T
            w=x if group%2 else t
            if group<24:
                p=[np.sin(x+y),np.tanh(x*y),np.arctan(x-y),np.cos(x*y)][group%4]
                q=[np.cos(z*w),np.arctan(z+w),np.exp(z-w),np.sin(z*w)][(group//4)%4]
                if group>=16:
                    p=np.sin(a*x+y*y)
                    q=np.arctan(z*w-b*x)
                    if group%4>=2:q=q+np.cos(p*z)
                value=[lambda:a*p+b*q,lambda:np.tanh(a*p-b*q),
                       lambda:np.sin(a*p*q),lambda:np.exp(b*p*q)][group//4%4]()
                if panel=='noise' and part=='train':value+=rng.normal(0,1e-4,n)
            else:
                X=X[:,:1].copy()
                X[:,0]=rng.uniform(-560,-260,n) if part=='train' else rng.uniform(-180,-35,n)
                u=X[:,0]
                value=[np.log(-u),np.log(-u)/u,np.sin(u)/u,np.sqrt(-u),np.cos(u),
                       1/u,np.exp(u+260),np.sin(u)][group-24]*a+b/u+np.log(-u)/u
            data=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(data)
            info[part]=hashlib.sha256(data).hexdigest()
        cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
