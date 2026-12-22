from pathlib import Path
import numpy as np,struct,hashlib
def read(p):
 b=p.read_bytes()
 n,d=struct.unpack('>ii',b[:8])
 return np.frombuffer(b[8:],'>f8').reshape((n,d+1)).astype(float)
def write(p,x):
 p.write_bytes(struct.pack('>ii',len(x),x.shape[1]-1)+x.astype('>f8').tobytes())
Path('noise').mkdir(exist_ok=True)
for p in sorted(Path('sr').glob('*.train')):
 x=read(p)
 if x.shape[1]>9:
  r=np.abs(np.corrcoef(x.T)[-1,:-1])
  i=r.argmin()
  print(p,i,r)
  for q in [p,p.with_suffix('.external')]:write(q,np.delete(read(q),i,axis=1))
  x=read(p)
 seed=int(hashlib.sha256(p.stem.encode()).hexdigest()[:8],16)
 x[:,-1]+=np.random.default_rng(seed).normal(size=len(x))*.01*np.sqrt(np.mean(x[:,-1]**2))
 write(Path('noise')/p.name,x)
 write(Path('noise')/p.with_suffix('.external').name,read(p.with_suffix('.external')))
