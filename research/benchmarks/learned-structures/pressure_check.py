"""Exploratory pressure-only controls after inspecting the primary results."""
from pathlib import Path
import numpy as np,pandas as pd,os
from scipy.interpolate import CubicSpline,PchipInterpolator
from evaluate import clock
assert len(os.sched_getaffinity(0))==1
def predict(model,x,y,q):
    if model=='cubic':return CubicSpline(x,y)(q)
    if model=='pchip':return PchipInterpolator(x,y)(q)
    logy=np.log(y)
    if model=='log-pchip':return np.exp(PchipInterpolator(x,logy)(q))
    if model=='log-cubic':return np.exp(CubicSpline(x,logy)(q))
    def curve(c):
        slope,intercept=np.polyfit(1/(x+c),logy,1)
        return lambda t: intercept+slope/(t+c)
    if model=='inverse-temperature': return np.exp(curve(273.15)(q))
    grid=np.arange(100,501,.25)
    c=min(grid,key=lambda c:np.sum((curve(c)(x)-logy)**2))
    return np.exp(curve(c)(q))
out=[]
for file in sorted(Path('work').glob('pressure-*.npz')):
    s=np.load(file)
    x,y,q,t=s['train'][:,0],s['target'],s['test'][:,0],s['test_y']
    order=np.argsort(x)
    for model in ('cubic','pchip','log-pchip','log-cubic','inverse-temperature','antoine'):
        start=clock()
        p=predict(model,x[order],y[order],q)
        spent=clock()-start
        assert spent<=45 and np.isfinite(p).all()
        out.append(dict(split=file.stem,method=model,cpu=spent,n=len(t),sse=sum((p-t)**2),absolute=sum(abs(p-t))))
df=pd.DataFrame(out)
df.to_csv('pressure.csv',index=False)
