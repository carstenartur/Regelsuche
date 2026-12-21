"""Fresh compositions, including signed inners and inners restricted to a positive interval."""
import numpy as np
from pathlib import Path
import json, hashlib
root=Path("probe")
root.mkdir()
cases={}
rng=np.random.default_rng(9371237)
ops=dict(sin=np.sin,tanh=np.tanh,atan=np.arctan,exp=np.exp,log=np.log,sqrt=np.sqrt,cos=np.cos)
for depth in range(3,8):
    for family in range(8):
        while True:
            names=[]
            lo,hi=(-.72,.72) if family%2 else (.1,.83)
            for _ in range(depth):
                choices=['sin','cos','atan','tanh']
                if hi<1.6:choices+=['exp']
                if lo>.02:choices+=['log','sqrt']
                op=str(rng.choice(choices))
                names.append(op)
                if op in ['sin','cos']:
                    lo,hi=-1.,1.
                else:
                    lo,hi=ops[op](lo),ops[op](hi)
            group='-'.join(names)+'_'+str(family//2)
            if group not in {v['group'] for v in cases.values()}:break
        for seed in range(2):
            key=hashlib.sha256(f"extended-chain-v1-{group}-{seed}".encode()).hexdigest()[:24]
            draw=np.random.default_rng(int(key,16))
            a,b,c=draw.uniform(.08,.15,3)
            info=dict(group=group,depth=depth,seed=seed,positive=family%2==0)
            for part,n in [('train',128),('external',192)]:
                X=draw.uniform(-.51,.51,(n,3))
                if part=='external': X[:,0]=draw.choice([-1,1],n)*draw.uniform(.65,1.08,n)
                x,y,z=X.T
                v=[a*x+b*y+c*z,a*x*y+b*z,a*np.sin(x)*np.cos(y)+b*z,a*x+b*y*z+c*y][family//2]
                if family%2==0:v+=.45
                for op in names:v=ops[op](v)
                assert np.isfinite(v).all()
                data=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,v)).astype('>f8').tobytes()
                (root/(key+'.'+part)).write_bytes(data)
                info[part]=hashlib.sha256(data).hexdigest()
            cases[key]=info
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
