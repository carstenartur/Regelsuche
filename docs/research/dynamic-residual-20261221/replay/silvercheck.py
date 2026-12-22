"""Independent scalar inverse via sinh and a vectorized correction design."""
import re,ast,math,json,numpy as np
from pathlib import Path
from scipy.io import loadmat
from scipy.signal import lfilter
r=Path('results/silver-control.txt').read_text().splitlines()
c=ast.literal_eval(r[0].split(' [')[1].join(['[','']))
v2=json.load(open('repo/docs/research/silverbox/refinement-20261212/frozen-candidates.json'))['models']
assert any(m['model']['coefficients']==c for m in v2.values())
f=next(l for l in r if l.startswith('FREEZE NONLINEAR'))
assert 'variant=8 ' in f
w=np.array(ast.literal_eval(f.split('weights=')[1].split(' filter=')[0]))
data=loadmat('data/SNLS80mV.mat')
for j,(lo,hi) in enumerate([(105712,127400),(100,40575),(100,32100)]):
 u,y=[data[k].ravel()[lo:hi] for k in ['V1','V2']]
 v=np.zeros(len(u));v[:50]=y[:50]
 g=c[-1]
 for t in range(50,len(u)):
  q=c[0]+sum(c[i+1]*u[t-i] for i in range(9))
  q+=sum(c[10+i*3+d]*v[t-i-1]**(d+1) for i in range(3) for d in range(3))
  v[t]=2/math.sqrt(3*g)*math.sinh(math.asinh(1.5*math.sqrt(3*g)*q)/3)
 z=w[0]+lfilter(w[1:25],[1],u)+w[25]*v+w[26]*np.roll(v,1)
 for lag in range(3):
  x=np.roll(np.diff(v,prepend=0),lag)
  z+=w[28+2*lag]*np.tanh(x)+w[29+2*lag]*x/(1+x*x)
 p=v[50:]+lfilter([1],[1,-w[27]],z[50:])
 for tag,pred in [('v2',v[50:]),('NONLINEAR',p)]:
  err=np.sqrt(np.mean((pred-y[50:])**2))
  measured=float(next(l for l in r if l.startswith(f'TEST silver {tag} {j} ')).split()[-1])
  print(tag,j,err,abs(err-measured))
  assert abs(err-measured)<1e-13
