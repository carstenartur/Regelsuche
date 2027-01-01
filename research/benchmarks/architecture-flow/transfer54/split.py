from pathlib import Path
import numpy as np
for f in sorted(Path('data').glob('*.csv')):
    a=np.loadtxt(f,delimiter=',')
    u,g=np.unique(a[:,:-1],axis=0,return_inverse=True)
    mask=np.random.default_rng(42).permutation(len(u))[g]%5==0
    assert min(sum(mask),sum(~mask))>0
    for d,v in [('train',a[~mask]),('test',a[mask,:-1]),('truth',a[mask,-1])]:
        Path(d).mkdir(exist_ok=True)
        np.savetxt(Path(d)/f.name,v,delimiter=',',fmt='%.17g')
