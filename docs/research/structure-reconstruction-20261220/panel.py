"""New synthetic challenges. No ERBench data or expression strings are inputs."""
import numpy as np, pathlib,json,hashlib
from numpy import exp,sin,cos,sqrt,log,abs
root=pathlib.Path('panel')
root.mkdir()
cases={}
for seed in range(4):
 for num in range(20):
  rng=np.random.default_rng(882177+seed*100+num)
  a,b,c,d=rng.uniform(.37,.91,4)
  def sample(n,test):
   X=rng.uniform(.52,1.46,(n,4)) if not test else rng.uniform(.26,1.91,(n,4))
   if test:X[:,0]=np.where(np.arange(n)%2==0,rng.uniform(.26,.51,n),rng.uniform(1.47,1.91,n))
   x,y,z,w=X.T
   # Only the first column is forced outside the training support.
   group,width,v=[
    ('polynomial',1,a*x**5-b*x**3+c*x-d),
    ('two_poles',1,(a+b*x+c*x*x)/(1+d*x+.24*x*x)),
    ('shifted_log',1,c-b*log(x+a)),
    ('branch',1,a+b*sqrt(2.6+c-x)),
    ('damped',1,d+exp(-a*x)*(b*sin((3+c)*x)+c*cos((3+c)*x))),
    ('two_rates',1,d+a*exp(b*x)-c*exp(-1.3*x)),
    ('log_slope',1,-d*x**a*exp(c*x*x-b*x)),
    ('quadratic',3,a+b*x*y-c*y*z+d*z*z),
    ('log_curvature',3,-a*exp(b*x*y-c*x*z+d*y*y)),
    ('power_coupling',3,a*x**b*y**(-c)*exp(d*z)),
    ('spectral',1,a*cos((4+c)*x)+b*sin((4+c)*x)),
    ('decoys',4,exp(-b*x)*sin((2+a)*x)+d),
    ('composition',2,sin(a*log(x)+sqrt(y+b))+d),
    ('rational_mix',2,(a+b*x+c*y)/(1+d*x*y)),
    ('cross_root',2,sqrt(a+b*x*x+c*y*y+d*x*y)),
    ('nested_log',1,log(a+log(2+b*x))*exp(-c*x)),
    ('cusp',1,a*abs(x-b)+c*x),
    ('chirp',1,exp(-a*x)*sin(b*x*x+c)),
    ('additive',3,a*log(x)+b*sin(y)-c*sqrt(z)+d),
    ('four_axes',4,a*x*w+b*y*z+c*x*x-d*w*w)][num]
   if seed==3 and not test:v=v+1e-4*rng.normal(size=n)
   return group,X[:,:width],v
  key=hashlib.sha256(f'panel-20261220-{num}-{seed}'.encode()).hexdigest()[:24]
  info={'seed':seed,'noise':seed==3}
  for label,n in [('train',128),('external',192)]:
   group,X,v=sample(n,label=='external')
   payload=np.array([n,X.shape[1]],dtype='>i4').tobytes()+np.column_stack([X,v]).astype('>f8').tobytes()
   (root/(key+'.'+label)).write_bytes(payload)
   info[label]=hashlib.sha256(payload).hexdigest()
  cases[key]=dict(info,group=group)
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
