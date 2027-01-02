from pathlib import Path
import numpy as np
for f in sorted(Path('data').glob('*.csv')):
    d=f.stem
    a=np.genfromtxt(f,delimiter=',',skip_header=1,missing_values='NA')[:,1:]
    if d=='airquality': a=a[:,[1,2,3,0]]
    a=a[np.isfinite(a).all(axis=1)]
    x,y=a[:,:-1],a[:,-1]
    n=len(x); g=np.arange(n)
    if d=='rock':g=g//4
    if d=='cars':g=x[:,0].astype(int)
    folds=np.array_split(np.random.default_rng(451572).permutation(np.unique(g)),5)
    chrono=d in ['stackloss','airquality','faithful']
    for k in range(3 if chrono else 5):
        if chrono:
            t=n*(7+k)//10
            i,j,l=g[:t-n//5],g[t-n//5:t],g[t:n*(8+k)//10]
        else:
            l=np.where(np.isin(g,folds[k]))[0]
            j=np.where(np.isin(g,folds[(k+1)%5]))[0]
            i=np.setdiff1d(np.arange(n),np.r_[j,l])
        assert len(set(g[i]))>=3 and not set(g[i])&set(g[l]) and not set(g[j])&set(g[l]) and not set(g[i])&set(g[j])
        np.savez(f'work/{d}-{k}.npz',train=x[i],target=y[i],groups=g[i],valid=x[j],valid_y=y[j],test=x[l],test_y=y[l])
