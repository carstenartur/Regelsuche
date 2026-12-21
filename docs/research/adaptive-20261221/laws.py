import numpy as np, json, hashlib
from pathlib import Path
root=Path('laws')
root.mkdir()
rows={}
for i in range(32):
    rng=np.random.default_rng(312514+i)
    key=hashlib.sha256(f'budget-test-{i}'.encode()).hexdigest()[:24]
    a,b,c,d=rng.uniform(.31,1.3,4)
    j=i//8
    order=rng.permutation(3)
    info=dict(group=i,panel=['fraction','mixed','product','branch'][j])
    for part,n in [('train',144),('external',224)]:
        X=rng.uniform(-.7,.7,(n,3)) if j>1 else rng.uniform(.25,1.4,(n,3))
        if part=='external': X[:,order[0]]+=.35
        x,y,z=X[:,order].T
        if j==0:
            u,v=[np.log,np.sqrt][i%2](x),[np.sin,np.exp][i//2%2](y)
            value=(a+b*u-c*v)/(1+.1*d*u+c*v)
        if j==1:
            u,v=[np.sin,np.cos][i%2](z),np.log(y)
            value=a*u*v+b*u**2+c*v+d
        if j==2:value=a*np.sin(b*x+c*y*z)*np.tanh(d*z+a*y*y)
        if j==3:value=a*np.arctan(b*x+c*x*z)+b*np.sin(c*y+d*y*y)
        buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,value)).astype('>f8').tobytes()
        (root/(key+'.'+part)).write_bytes(buf)
        info[part]=hashlib.sha256(buf).hexdigest()
    rows[key]=info
(root/'manifest.json').write_text(json.dumps(rows,sort_keys=True,indent=2))
