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
def stop(*args):raise TimeoutError()
signal.signal(signal.SIGPROF,stop)
def record(key,pred,size,expr):
 if np.isfinite(pred).all():
    err=float(np.sqrt(mean_squared_error(y,pred)))
    pool.append([err,int(size),expr])
def fit(key):
 global pool
 pool=[]
 start=time.process_time()
 signal.setitimer(signal.ITIMER_PROF,39)
 try:
    if key in ['ridge','poly','rbf']:
        mu=x.mean(0);sd=x.std(0);sd[sd==0]=1;u=(x-mu)/sd
    if key in ['ridge','poly']:
        for deg in range(1,3 if key=='ridge' else 6):
            cnt=math.comb(p+deg,deg)-1
            if cnt>1500 or cnt*n>6500000:break
            poly=PolynomialFeatures(deg,include_bias=False)
            h=poly.fit_transform(u)
            features=poly.get_feature_names_out()
            for alpha in ([.001,1,10,100] if key=='ridge' else [0,1e-6,0.1,3,30]):
                model=(LinearRegression() if alpha==0 else Ridge(alpha=alpha)).fit(h,y)
                terms=[];ops=0
                for c,powers in zip(model.coef_,poly.powers_):
                    if c==0:continue
                    factors=[]
                    for i in np.flatnonzero(powers):
                        term=f'((x{i}-({mu[i]}))/({sd[i]}))'
                        factors.append(term if powers[i]==1 else f'({term}^{powers[i]})')
                        ops+=2+int(powers[i]>1)
                    terms.append('('+str(c)+')*'+'*'.join(factors));ops+=len(factors)+1
                expr=str(model.intercept_)+'+'+'+'.join(terms)
                record(key,model.predict(h),ops,expr)
            if h.shape[1]>=n*2:break
    if key=='rbf':
        for gamma in [.03,.15,.6]:
            if n>2000:t=Nystroem(gamma=gamma,n_components=320,random_state=20270101,n_jobs=1).fit_transform(u)
            for a in [.001,.03,.3]:
                if n>2000:pred=Ridge(alpha=a).fit(t,y).predict(t)
                else:pred=KernelRidge(kernel='rbf',gamma=gamma,alpha=a).fit(u,y).predict(u)
                record(key,pred,min(n,320) if n>2000 else n,str((gamma,a)))
    if key in ['forest','extra']:
        cls=ExtraTreesRegressor if key=='extra' else RandomForestRegressor
        for leaf in [1,5]:
            m=cls(n_estimators=24,min_samples_leaf=leaf,random_state=42,n_jobs=1).fit(x,y)
            record(key,m.predict(x),sum(t.tree_.node_count for t in m.estimators_),str(leaf))
    if key=='hist':
        for leaf in [2,5,10]:
            m=HistGradientBoostingRegressor(min_samples_leaf=leaf,random_state=42,early_stopping=False).fit(x,y)
            record(key,m.predict(x),sum(len(t[0].nodes) for t in m._predictors),str(leaf))
    if key=='xgb':
        for depth,it,lr in [(2,300,.08),(4,500,.06),(6,400,.06),(8,280,.08)]:
            m=XGBRegressor(n_estimators=it,learning_rate=lr,max_depth=depth,tree_method='hist',n_jobs=1,random_state=20270101).fit(x,y)
            record(key,m.predict(x),sum(s.count('\n') for s in m.get_booster().get_dump()),str(depth))
    if key=='lgb':
        for nodes,leaf,it in [(7,2,350),(15,5,500),(31,12,500),(47,30,350)]:
            m=LGBMRegressor(n_estimators=it,num_leaves=nodes,min_child_samples=leaf,learning_rate=.06,random_state=20270101,n_jobs=1,verbosity=-1,force_col_wise=True).fit(x,y)
            record(key,m.predict(x),sum(2*t['num_leaves']-1 for t in m.booster_.dump_model()['tree_info']),str(nodes))
    if key=='cat':
        for depth,it in [(4,400),(6,550),(8,420)]:
            m=CatBoostRegressor(depth=depth,iterations=it,learning_rate=.07,thread_count=1,random_seed=20270101,allow_writing_files=False,verbose=False).fit(x,y)
            record(key,m.predict(x,thread_count=1),sum(2*m.get_tree_leaf_counts()-1),str(depth))
 except TimeoutError:pass
 finally:signal.setitimer(signal.ITIMER_PROF,0)
 elapsed=time.process_time()-start
 print(d,key,round(elapsed,3),len(pool),flush=True)
 if pool:Path('ref/'+d+'_'+key+'.json').write_text(json.dumps(dict(cpu=elapsed,pool=pool)))
for path in sorted(Path('data').glob('*.csv'),key=lambda p:-p.stat().st_size)[int(sys.argv[1])::int(sys.argv[2])]:
 d=path.stem
 a=np.loadtxt(path,delimiter=',');x=a[:,:-1];y=a[:,-1];n,p=x.shape
 for key in sys.argv[3:]:
    if not Path('ref/'+d+'_'+key+'.json').exists():fit(key)
