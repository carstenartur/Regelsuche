import numpy as np,scipy.io as io
from pathlib import Path
from struct import pack
def save(k,tr,va,te):
 with open('data/'+k+'.bin','wb') as f:
  for group in [tr,va,te]:
   f.write(pack('>i',len(group)))
   for a in group:
    assert a.shape[1]==2 and np.isfinite(a).all()
    f.write(pack('>i',len(a)));f.write(a.astype('>f8').tobytes())
a=np.fromfile('data/sb.bin',dtype='>f8').reshape(-1,2)
save('silver',[a[40650:88650]],[a[88650:105712]],[a[105712:127400],a[100:40575],a[100:32100]])
w=io.loadmat('data/wh.mat')
a=np.column_stack([w[k].ravel() for k in ('uBenchMark','yBenchMark')])[5200:184000]
save('wh',[a[:80000]],[a[80000:100000]],[a[100000:]])
w=io.loadmat('data/ParWHData.mat')
def records(k,phases):
 a=np.stack([w[v+k].reshape(32768,-1,5) for v in 'uy'],axis=-1)
 return [a[:,p,i] for p in phases for i in range(5)]
save('par',records('Est',range(19)),records('Est',[19]),records('Val',[0]))
