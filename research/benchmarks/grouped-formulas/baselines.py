"""Fixed menu. Validation by measure(), test labels never provided to learners."""
from pathlib import Path
import numpy as np
from sklearn.ensemble import ExtraTreesRegressor, RandomForestRegressor, GradientBoostingRegressor, HistGradientBoostingRegressor
from sklearn.linear_model import LinearRegression,Ridge,ElasticNet
from sklearn.neighbors import KNeighborsRegressor
from sklearn.kernel_ridge import KernelRidge
from sklearn.kernel_approximation import Nystroem
from sklearn.model_selection import GroupKFold
from sklearn.preprocessing import StandardScaler, PolynomialFeatures
from sklearn.neural_network import MLPRegressor
from sklearn.svm import SVR
from xgboost import XGBRegressor
from lightgbm import LGBMRegressor
from catboost import CatBoostRegressor
from evaluate import measure
import os,sys,traceback
SEED=20270101

def methods(k):
    base=['XGBoost','CatBoost','LightGBM','ExtraTrees','Forest','Boost','PolyRidge','RBF','MLP']
    if k not in ('gas','air','traffic'):base+=['SVR']
    return base+dict(traffic=['Persistence'],battery=['Variance','ElasticNet'],cnc=['CNCStack'],concrete=['ConcreteStack'],
                     sweden=['Season','Mean'],yacht=['Speed']).get(k,[])

def xgb(depth,n,eta):
    return XGBRegressor(n_estimators=n,learning_rate=eta,max_depth=depth,tree_method='hist',n_jobs=1,
                        random_state=SEED,verbosity=0)
def forest(cls,leaf,n):
    return cls(min_samples_leaf=leaf,n_estimators=n,random_state=SEED,n_jobs=1)
def candidates(method,name,x,y,g,q):
    mu,sd=y.mean(),y.std()
    z=(y-mu)/sd
    large=len(y)>6000
    if method in ('PolyRidge','RBF','SVR','MLP','CNCStack','ElasticNet'):
        scaler=StandardScaler().fit(x)
        x,q=scaler.transform(x),scaler.transform(q)
    if method=='XGBoost':
        for d,n,r in [(2,300,.08),(4,500,.06),(6,400,.06),(8,280,.08)]:
            yield f'd{d} n{n} eta{r}','',xgb(d,n,r).fit(x,y).predict(q)
    if method=='CatBoost':
        for d,n in [(4,400),(6,550),(8,420)]:
            reg=CatBoostRegressor(depth=d,iterations=n,learning_rate=.07,thread_count=1,
                allow_writing_files=False,verbose=False,random_seed=SEED)
            yield f'd{d} n{n}','',reg.fit(x,y).predict(q,thread_count=1)
    if method=='LightGBM':
        for leaves,leaf,n in [(7,2,350),(15,5,500),(31,12,500),(47,30,350)]:
            m=LGBMRegressor(n_estimators=n,num_leaves=leaves,min_child_samples=leaf,
                learning_rate=.06,random_state=SEED,n_jobs=1,verbosity=-1,force_col_wise=True)
            yield f'l{leaves} min{leaf} n{n}','',m.fit(x,y).predict(q)
    if method in ('ExtraTrees','Forest'):
        cls=ExtraTreesRegressor if method=='ExtraTrees' else RandomForestRegressor
        n=200 if cls==ExtraTreesRegressor else (80 if large else 170)
        for leaf in [1,5]:
            yield f'leaf{leaf} n{n}','',forest(cls,leaf,n).fit(x,y).predict(q)
    if method=='Boost':
        for d,n in [(2,250),(3,450),(5,300)]:
            if large:
                m=HistGradientBoostingRegressor(max_iter=n,max_depth=d,learning_rate=.08,
                    random_state=SEED,early_stopping=False)
            else:
                m=GradientBoostingRegressor(n_estimators=n,max_depth=d,learning_rate=.08,random_state=SEED)
            yield f'd{d} n{n}','',m.fit(x,y).predict(q)
    if method=='PolyRidge':
        for d in [1,2]:
            poly=PolynomialFeatures(d,include_bias=False).fit(x)
            h,v=poly.transform(x),poly.transform(q)
            for a in [1e-6,.1,3.,30.]:
                yield f'd{d} L2={a}','',Ridge(alpha=a).fit(h,z).predict(v)*sd+mu
    if method=='RBF':
        for gamma in [.03,.15,.6]:
            if len(x)>2000:
                mapping=Nystroem(gamma=gamma,n_components=320,random_state=SEED,n_jobs=1).fit(x)
                h,v=mapping.transform(x),mapping.transform(q)
            for a in [.001,.03,.3]:
                if len(x)>2000: pred=Ridge(alpha=a).fit(h,z).predict(v)
                else: pred=KernelRidge(kernel='rbf',gamma=gamma,alpha=a).fit(x,z).predict(q)
                yield f'g{gamma} L2={a}','',pred*sd+mu
    if method=='SVR':
        for gamma in [.03,.15,.6]:
            for c in [1,20]:
                yield f'g{gamma} C{c}','',SVR(gamma=gamma,C=c,epsilon=.05).fit(x,z).predict(q)*sd+mu
    if method=='MLP':
        for shape,alpha,act in [((24,),.12,'tanh'),((48,24),.03,'relu'),((64,32),.15,'tanh')]:
            m=MLPRegressor(hidden_layer_sizes=shape,activation=act,alpha=alpha,random_state=SEED,
                solver='adam' if len(x)>1800 else 'lbfgs',max_iter=230 if len(x)>1800 else 520)
            yield f'{shape} {act} L2={alpha}','',m.fit(x,z).predict(q)*sd+mu
    if method=='Variance':
        yield 'log variance','',LinearRegression().fit(x[:,0:1],y).predict(q[:,0:1])
    if method=='ElasticNet':
        for a in [.001,.01,.03,.1,.3]:
            for l in [.2,.8]:
                yield f'a{a} l{l}','',ElasticNet(alpha=a,l1_ratio=l,max_iter=5000).fit(x,z).predict(q)*sd+mu
    if method in ('CNCStack','ConcreteStack'):
        def stack(a,b,v):
            ms=[forest(RandomForestRegressor,1,100)]
            if method=='CNCStack':
                ms += [KNeighborsRegressor(n_neighbors=5),forest(ExtraTreesRegressor,1,120)]
            else: ms.append(xgb(4,420,.065))
            return np.column_stack([m.fit(a,b).predict(v) for m in ms])
        oof=np.empty((len(x),3 if method=='CNCStack' else 2))
        for tr,va in GroupKFold(4).split(x,y,g):
            oof[va]=stack(x[tr],y[tr],x[va])
        v=stack(x,y,q)
        for a in [0,1.]:
            m=LinearRegression() if a==0 else Ridge(alpha=a)
            yield f'stack L2={a}','',m.fit(oof,y).predict(v)
    if method=='Persistence':
        for j in range(4): yield ['last','yesterday','week','weekly median'][j],'',q[:,j]
    if method=='Season':
        yield 'annual','',LinearRegression().fit(x[:,-2:],y).predict(q[:,-2:])
    if method=='Mean': yield 'train mean','',np.full(len(q),mu)
    if method=='Speed':
        yield 'Froude means','',np.array([y[x[:,-1]==s].mean() for s in q[:,-1]])

if __name__=='__main__':
    i,stride=map(int,sys.argv[1:3])
    if len(os.sched_getaffinity(0))!=1: raise RuntimeError('one CPU required')
    files=sorted(Path('work').glob(sys.argv[3] if len(sys.argv)>3 else '*.npz'))
    for f in files[i::stride]:
        for m in methods(f.stem.split('-')[0]):
            if len(sys.argv)>4 and m!=sys.argv[4]: continue
            try: measure(f,m,lambda *args:candidates(m,*args))
            except Exception:
                print('ERROR',f,m,flush=True)
                traceback.print_exc()
