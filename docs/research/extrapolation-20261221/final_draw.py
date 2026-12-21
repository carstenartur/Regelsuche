"""Fresh extrapolation test after denominator balancing. Include inverse direction and new atoms."""
from pathlib import Path
import numpy as np,hashlib,json
root=Path('last')
root.mkdir()
out={}
for i in range(12):
    key=hashlib.sha256(f'outer-last-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    a,b,c,d,e=rng.uniform(-1.25,1.25,5)
    order=rng.permutation(3)
    info=dict(group=i,label='deep')
    for part,n in [('train',152),('external',203)]:
        X=rng.uniform(.49,1.48,(n,3))
        if part=='external':
            X[:,order[0]]=rng.uniform(1.51,1.96,n)
            X[:,order[1]]=rng.uniform(.19,.42,n)
        x,y,z=X[:,order].T
        u=[np.log,np.sin,np.cos][i%3](x)
        v=[np.sqrt,np.cos][i//3%2](y)
        w=[np.sin,np.log][i//6](z)
        Y=(a-b*u+c*v)/(1+.14*d*u/(1+(v/(1+v*v))**2)-.21*e*w)
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
