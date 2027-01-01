from pathlib import Path
import numpy as np,pandas as pd
setup={'Orange':(['age'],'circumference','Tree'),'Loblolly':(['age'],'height','Seed'),'hills':(['dist','climb'],'time',None),'whiteside':(['Temp','Insul'],'Gas','Temp'),'Cars93':(['Weight','Horsepower','EngineSize','Length'],'MPG.city','Manufacturer'),'attenu':(['mag','dist'],'accel','event'),'airmiles':(['time'],'value',None)}
for d,(cols,target,group) in setup.items():
 a=pd.read_csv('data/'+d+'.csv')
 if d=='whiteside':a.Insul=(a.Insul=='After').astype(int)
 a=a.dropna(subset=cols+[target]+([group] if group else []))
 x=a[cols].values.astype(float); y=a[target].values.astype(float)
 n=len(y);g=pd.factorize(a[group])[0] if group else np.arange(n)
 folds=np.array_split(np.random.default_rng(20270101).permutation(np.unique(g)),5)
 for k in range(3 if d=='airmiles' else 5):
    if d=='airmiles':
        i,j,l=np.split(g[:18+3*k],[12+3*k,15+3*k])
    else:
        l=np.where(np.isin(g,folds[k]))[0]
        j=np.where(np.isin(g,folds[(k+1)%5]))[0]
        i=np.setdiff1d(np.arange(n),np.r_[j,l])
    assert len(set(g[i]))>=3 and not set(g[i])&set(g[l]) and not set(g[j])&set(g[l]) and not set(g[i])&set(g[j])
    np.savez(f'new/{d}-{k}.npz',train=x[i],target=y[i],groups=g[i],valid=x[j],valid_y=y[j],test=x[l],test_y=y[l])
