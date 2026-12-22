"""Fixed public protocol. Independent synthetic waveforms and extrapolation-only scoring."""
import numpy as np,struct
from pathlib import Path
out=Path('fm')
out.mkdir(exist_ok=True)
for label in ['single','nested','dual','noise','outliers','chirp','reciprocal','control']:
 for j in range(12):
  r=np.random.default_rng(991721+j)
  w,m,h=r.uniform([4,.65,.25],[7,1.42,.52])*2*np.pi
  a,b,c=r.uniform(-np.pi,np.pi,3)
  k=r.uniform(.55,1.6)
  for part,n in [('train',224),('external',144)]:
   t=(np.arange(n)+r.uniform(-.28,.28,n))*4/n if part=='train' else 4+np.arange(n)/n
   y=np.cos(w*t+a+k*np.sin(m*t+b))
   if label=='nested':y=np.cos(w*t+a+k*np.sin(m*t+b+.32*np.sin(h*t+c)))
   if label=='dual':y+=.56*np.cos((w+21)*t+c+.71*np.sin((m+1.6)*t+b))
   if label=='chirp':y=np.cos(w*t+1.2*t**2+a)
   if label=='reciprocal':y=1/(2.4+.91*np.sin(t))
   if label=='control':y=a+.52*t-.22*t*t
   if part=='train':
    if label in ['noise','reciprocal']:y+=r.normal(0,.01,n)
    if label=='outliers':y[r.choice(n,7,replace=False)]+=r.normal(0,1.2,7)
   x=np.column_stack([t,y])
   if part=='train':r.shuffle(x)
   (out/f'{label}-{j:02}.{part}').write_bytes(struct.pack('>ii',n,1)+x.astype('>f8').tobytes())
