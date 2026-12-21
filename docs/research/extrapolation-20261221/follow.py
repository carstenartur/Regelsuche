"""New families frozen after selection rules. Include misspecification and deeper denominators."""
import numpy as np,json,hashlib
from pathlib import Path
root=Path('follow')
root.mkdir()
out={}
for i in range(24):
    key=hashlib.sha256(f'outer-confirm-b-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    a,b,c,d,e=rng.uniform(-.85,.85,5)
    order=rng.permutation(3)
    info=dict(group=i,label=['deep','mismatch','boundary'][i//8])
    for part,n in [('train',176),('external',237)]:
        X=rng.uniform(.25,1.3,(n,3))
        if part=='external':
            X[:,order[1]]=rng.uniform(1.38,1.83,n)
            X[:,order[2]]=rng.uniform(.08,.22,n)
        x,y,z=X[:,order].T
        u=[np.sqrt,np.cos][i%2](x)
        v=[np.sin,np.log][i//2%2](y)
        w=[np.log,np.sqrt][i//4%2](z)
        if i<8:Y=(a+b*u+c*v)/(1+.18*d*u/(1+(v/(1+v*v))**2)+.18*e*w)
        elif i<16:Y=(a+b*u+c*v)/(1+.18*d*np.tanh(u+v*w)+.15*e*w)
        else:
            Y=a+b/(1.91+abs(e)-y)+c*np.sin(d*z)
            if part=='train':Y+=rng.normal(0,1e-6,n)
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    out[key]=info
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
