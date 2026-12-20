"""Fresh draws for five mechanism probes and negative controls."""
import hashlib,json,numpy as np
from pathlib import Path
from numpy import exp,sin,log,sqrt
root=Path('synthetic')
root.mkdir()
cases={}
for group,f in {
 'two_poles':lambda x,z,a,b,c: a/(2+x)+b/(3-x),
 'gaussian':lambda x,z,a,b,c: a*exp(-b*(x-c)**2),
 'binomial':lambda x,z,a,b,c: a*(1+b*x)**c,
 'geometric_series':lambda x,z,a,b,c: a+b/(1-c*x),
 'logistic':lambda x,z,a,b,c: 1/(1+exp(-a*x-b)),
 'riccati':lambda x,z,a,b,c: np.tanh(a*x+b),
 'outer_log':lambda x,z,a,b,c: log(2+a*x+b*z*x+c*sin(z)),
 'outer_root':lambda x,z,a,b,c: sqrt(3+a*x+b*z*z+c*x*z),
 'quotient':lambda x,z,a,b,c: x*exp(a+b*z+c*x*z),
 'double_exp':lambda x,z,a,b,c: exp(exp(a*x+b*z)),
 'integrated':lambda x,z,a,b,c: a+b*x+c*np.arctan(x),
 'log_product':lambda x,z,a,b,c: log(2+x)*sin(z+b),
 'kink':lambda x,z,a,b,c: abs(x-b)+c*z,
 'nested':lambda x,z,a,b,c: sin(exp(a*x+b*z)),
 'oscillator':lambda x,z,a,b,c: a*sin(4*x*x+b*z)+c,
}.items():
 for seed in range(4):
  key=hashlib.sha256(f'five-v1-{group}-{seed}'.encode()).hexdigest()[:24]
  rng=np.random.default_rng(int(key,16))
  coeff=rng.uniform(.28,.65,3)
  item=dict(group=group,seed=seed,noise=seed==3)
  for part,n in [('train',128),('external',192)]:
   x,z=rng.uniform(-.58,.65,(2,n))
   if part=='external': x=rng.choice([-1,1],n)*rng.uniform(.7,1.18,n)
   y=f(x,z,*coeff)
   if part=='train' and seed==3:y+=rng.normal(0,1e-4,n)
   X=x[:,None] if group in ['two_poles','gaussian','binomial','geometric_series','logistic','riccati','integrated'] else np.column_stack((x,z))
   data=np.array(X.shape,dtype='>i4').tobytes()+np.column_stack((X,y)).astype('>f8').tobytes()
   (root/(key+'.'+part)).write_bytes(data)
   item[part]=hashlib.sha256(data).hexdigest()
  cases[key]=item
(root/'manifest.json').write_text(json.dumps(cases,sort_keys=True,indent=2))
