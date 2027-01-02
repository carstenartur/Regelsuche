from pathlib import Path
import numpy as np,sys,json,time,signal,math,warnings
from sklearn.linear_model import Ridge,LinearRegression
from sklearn.preprocessing import PolynomialFeatures
from sklearn.ensemble import ExtraTreesRegressor, RandomForestRegressor,HistGradientBoostingRegressor
from sklearn.kernel_ridge import KernelRidge
from sklearn.kernel_approximation import Nystroem
from sklearn.metrics import mean_squared_error
from xgboost import XGBRegressor
from lightgbm import LGBMRegressor
from catboost import CatBoostRegressor
warnings.filterwarnings('ignore')
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import make_pipeline
import os
assert len(os.sched_getaffinity(0))==1
for f in sorted(Path('train').glob('*.csv')):
    a=np.loadtxt(f,delimiter=',',ndmin=2)
    x,y=a[:,:-1],a[:,-1]
    t=np.loadtxt(Path('test')/f.name,delimiter=',',ndmin=2)
    out={}
    for key,m in dict(mean=None,linear=LinearRegression(),ridge=make_pipeline(StandardScaler(),Ridge()),
            kernel=make_pipeline(StandardScaler(),KernelRidge(alpha=.1,kernel='rbf')),
            extra=ExtraTreesRegressor(n_estimators=100,n_jobs=1,random_state=42),
            forest=RandomForestRegressor(n_estimators=100,n_jobs=1,random_state=42),
            hist=HistGradientBoostingRegressor(min_samples_leaf=5,early_stopping=False,random_state=42),
            xgb=XGBRegressor(n_estimators=300,n_jobs=1,random_state=42),
            cat=CatBoostRegressor(iterations=400,thread_count=1,random_seed=42,verbose=False,allow_writing_files=False),
            lgb=LGBMRegressor(n_estimators=350,min_child_samples=5,n_jobs=1,verbosity=-1,random_state=42)).items():
        start=time.process_time()
        pred=m.fit(x,y).predict(t) if m is not None else np.full(len(t),y.mean())
        cpu=time.process_time()-start
        assert cpu<=45 and np.isfinite(pred).all()
        out[key]=[cpu,pred.tolist()]
    Path('pred',f.stem+'.json').write_text(json.dumps(out))
