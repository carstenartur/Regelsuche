"""Paper-based reference settings on the exact folds of the screen. No test tuning."""
from pathlib import Path
import numpy as np
from sklearn.ensemble import ExtraTreesRegressor, RandomForestRegressor
from sklearn.neighbors import KNeighborsRegressor
from sklearn.linear_model import LinearRegression, Ridge
from sklearn.model_selection import GroupKFold
from sklearn.preprocessing import StandardScaler, PolynomialFeatures
from xgboost import XGBRegressor
from evaluate import measure
import sys,os
def paper(name,x,y,g,q):
    k=name.split('-')[0]
    if k=='airfoil':
        def transform(a):
            b=a.copy()
            cols=[0,2,3,4]
            b[:,cols]=np.log(b[:,cols])
            return b
        sc=StandardScaler().fit(transform(x))
        h,v=sc.transform(transform(x)),sc.transform(transform(q))
        poly=PolynomialFeatures(2,include_bias=False).fit(h)
        pred=LinearRegression().fit(poly.transform(h),y).predict(poly.transform(v))
        yield 'log 4 predictors, OLS degree 2','',pred
        return
    def predict(a,b,v):
        seed=42
        if k=='concrete':
            models=[RandomForestRegressor(n_estimators=300,n_jobs=1,random_state=seed),
                XGBRegressor(n_estimators=500,max_depth=4,learning_rate=.08,subsample=.8,
                             random_state=seed,n_jobs=1)]
        else:
            sc=StandardScaler().fit(a)
            a,v=sc.transform(a),sc.transform(v)
            models=[KNeighborsRegressor(n_neighbors=5),RandomForestRegressor(n_estimators=200,
                max_depth=10,random_state=seed,n_jobs=1),ExtraTreesRegressor(n_estimators=200,
                max_depth=10,random_state=seed,n_jobs=1)]
        return np.column_stack([m.fit(a,b).predict(v) for m in models])
    meta=Ridge(alpha=1) if k=='concrete' else LinearRegression()
    h=np.empty((len(x),2 if k=='concrete' else 3))
    for tr,va in GroupKFold(5).split(x,y,g):
        h[va]=predict(x[tr],y[tr],x[va])
    pred=meta.fit(h,y).predict(predict(x,y,q))
    yield '5 group stack, paper settings','',pred
if __name__=='__main__':
    assert len(os.sched_getaffinity(0))==1
    k=sys.argv[1]
    for f in sorted(Path('work').glob(k+'-*.npz')):
        measure(f,{'cnc':'Stack200','concrete':'Stack300','airfoil':'LogPoly'}[k],paper)
