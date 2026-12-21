import numpy as np,json,hashlib
from pathlib import Path
for panel,labels in [('learn',['source']*3),('control',['ratio','product','link','novel','mixed','noise','outside','deep'])]:
    root=Path(panel)
    root.mkdir()
    out={}
    for i in range(len(labels)*8):
        label=labels[i//8]
        key=hashlib.sha256(f'joint-1-{panel}-{i}'.encode()).hexdigest()[:24]
        rng=np.random.default_rng(int(key,16))
        axes=rng.permutation(4)
        a,b,c,d,e=rng.uniform(.12,.48,5)
        info=dict(group=i,label=label)
        for part,n in [('train',126),('external',193)]:
            X=rng.uniform(.35,1.3,(n,4))
            if part=='external':X[:,axes[0]]=rng.uniform(1.37,1.83,n)
            x,y,z,w=X[:,axes].T
            u,v,s,t=np.sin(x),np.log(y),np.cos(z),np.sqrt(w)
            if label=='source':
                u,v,s,t=[(u,v,s,t),(s,t,u,v),(v,t,u,s)][i//8]
            if label in ('novel','mixed'): u,v,s,t=np.exp(x),y*y,np.sin(z),1/w
            if label=='deep': u,v,s,t=np.sin(np.log(x)),np.sqrt(y),np.cos(z),w*w
            A=a+b*u+c*v
            B=1+d*s+e*t
            Y=A/B
            if label in ('product','mixed') or (panel=='learn' and i%2):Y=A*B
            if label=='link':Y=np.tanh(Y)
            if label=='outside':Y=np.sin(A+B**2)
            if label=='noise' and part=='train':Y+=rng.normal(0,1e-4,n)
            buf=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,Y)).astype('>f8').tobytes()
            (root/(key+'.'+part)).write_bytes(buf)
            info[part]=hashlib.sha256(buf).hexdigest()
        out[key]=info
    (root/'manifest.json').write_text(json.dumps(out,sort_keys=True,indent=2))
