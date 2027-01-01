from pathlib import Path
import numpy as np,json,time,signal,math,warnings
from sklearn.preprocessing import PolynomialFeatures
from sklearn.linear_model import orthogonal_mp
warnings.filterwarnings('ignore')
def timeout(*args):raise TimeoutError()
signal.signal(signal.SIGPROF,timeout)
for f in sorted(Path('data').glob('*.csv'),key=lambda f:-f.stat().st_size):
 d=f.stem
 z=np.loadtxt(f,delimiter=',');x=z[:,:-1];y=z[:,-1];n,p=x.shape
 start=time.process_time();pool=[]
 signal.setitimer(signal.ITIMER_PROF,38)
 try:
    for degree in sorted(set([1,2,3,5 if p<=5 else 3,10 if p<=2 else 3])):
        m=math.comb(degree+p,p)-1
        if n*m>5000000:continue
        poly=PolynomialFeatures(degree,include_bias=False)
        h=poly.fit_transform(x)
        mu=h.mean(0);hc=h-mu
        scale=np.linalg.norm(hc,axis=0)
        scale[scale==0]=1
        path=np.asarray(orthogonal_mp(hc/scale,y-y.mean(),n_nonzero_coefs=min(60,n-1,m),return_path=True,precompute=True)).reshape(m,-1)
        for beta in path.T:
            b=beta/scale;const=y.mean()-mu@b
            expr=str(const);cost=0
            powers=poly.powers_
            for j in np.flatnonzero(b):
                factors=[]
                for i in np.flatnonzero(powers[j]):
                    k=powers[j,i];factors.append('x'+str(i)+(f'^{k}' if k>1 else ''));cost+=int(k>1)
                expr+='+('+str(b[j])+')*'+'*'.join(factors);cost+=len(factors)+1
            r=np.mean((h@b+const-y)**2)**.5
            if np.isfinite(r):pool.append([float(r),int(cost),expr])
 except TimeoutError:pass
 finally:signal.setitimer(signal.ITIMER_PROF,0)
 elapsed=time.process_time()-start
 assert pool
 Path('ref/'+d+'_sparse.json').write_text(json.dumps(dict(cpu=elapsed,pool=pool)))
 print(d,elapsed,len(pool),flush=True)
