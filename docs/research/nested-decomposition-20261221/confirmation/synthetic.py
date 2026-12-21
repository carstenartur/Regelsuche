"""Form a new structural panel by drawing distinct operation sequences before fitting."""
import hashlib
import json
from pathlib import Path
import numpy as np

rng=np.random.default_rng(81581139)
ops=dict(sin=np.sin,tanh=np.tanh,atan=np.arctan,exp=np.exp,log=np.log,sqrt=np.sqrt,cos=np.cos)
root=Path('synthetic')
root.mkdir()
cases={}
for depth in range(1,7):
    for kind in ('sum','product','ratio','branches'):
        while True:
            path=[]
            lo,hi=-.85,.85
            for _ in range(depth):
                candidates=['sin','tanh','atan','cos']
                if hi<1.6:
                    candidates.append('exp')
                if lo>.02:
                    candidates.extend(['log','sqrt'])
                op=str(rng.choice(candidates))
                f=ops[op]
                path.append(op)
                if op in ['sin','cos']:
                    lo,hi=-1.,1.
                else:
                    lo,hi=f(lo),f(hi)
            group=kind+'_'+'-'.join(path)
            if group not in {v['group'] for v in cases.values()}:
                break
        for seed in range(2):
            key=hashlib.sha256(f'confirmation-{group}-{seed}'.encode()).hexdigest()[:24]
            draw=np.random.default_rng(int(key,16))
            a,b,c=draw.uniform(.12,.32,3)
            info=dict(group=group,seed=seed,depth=depth,noise=False)
            for part,n in [('train',128),('external',192)]:
                X=draw.uniform(-.55,.55,(n,3))
                if part=='external':
                    X[:,0]=draw.choice([-1,1],n)*draw.uniform(.65,1.08,n)
                x,y,z=X.T
                v={'sum':a*x+b*y+c*z,'product':a*x+b*y*z,
                   'ratio':(a*x+b*y)/(1+c*z),'branches':a*np.sin(x)*np.cos(y)+b*z}[kind]
                assert np.max(abs(v))<=.85
                for op in path:
                    v=ops[op](v)
                assert np.isfinite(v).all()
                data=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,v)).astype('>f8').tobytes()
                (root/(key+'.'+part)).write_bytes(data)
                info[part]=hashlib.sha256(data).hexdigest()
            cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
