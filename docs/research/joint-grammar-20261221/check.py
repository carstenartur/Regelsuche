"""Fresh draws after freezing the production counts, with reversed roles and shifted support."""
from pathlib import Path
import numpy as np,hashlib,json
root=Path('check')
root.mkdir()
out={}
for i in range(48):
    key=hashlib.sha256(f'independent-priority-{i}'.encode()).hexdigest()[:24]
    rng=np.random.default_rng(int(key,16))
    axes=rng.permutation(4)
    a,b,c,d,e=rng.uniform(-.31,.31,5)
    label=['factor','quotient','saturated','recombine','cosine','sum'][i//8]
    row=dict(label=label,group=i)
    for name,n in [('train',147),('external',197)]:
        X=rng.uniform(.6,1.41,(n,4))
        if name=='external': X[:,axes[2]]=rng.uniform(1.5,2.25,n)
        x,y,z,w=X[:,axes].T
        u,v,s,t=np.sin(x),np.log(y),np.cos(z),np.sqrt(w)
        if label=='factor': u,v,s,t=np.sin(x),np.cos(y),np.log(z),np.sqrt(w)
        if label=='recombine': u,v,s,t=np.sin(x),np.sqrt(y),np.cos(z),np.log(w)
        A=a+b*u+c*v
        B=1+d*s+e*t
        Y=A/B
        if label=='saturated':Y=np.tanh(Y)
        if label=='factor':Y=A*B
        if label=='cosine':Y=np.cos(A/B)
        if label=='sum':Y=A+B
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
        (root/(key+'.'+name)).write_bytes(buf)
        row[name]=hashlib.sha256(buf).hexdigest()
    out[key]=row
(root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
