import gzip,subprocess,concurrent.futures as cf,numpy as np,io,struct,hashlib
from pathlib import Path
def run(k):
 p=Path("sr/"+k+".data.gz")
 if not p.exists() or p.stat().st_size<1000:
  subprocess.run(['curl','-fLsS','--retry','2','--max-time','90','https://media.githubusercontent.com/media/EpistasisLab/pmlb/master/datasets/'+k+'/'+k+'.tsv.gz','-o',p])
 try:
  with gzip.open(p) as g:
   cols=g.readline().decode().strip().split()
   a=np.loadtxt(g,delimiter='\t')
  y=cols.index('target')
  a=a[:,[i for i in range(len(cols)) if i!=y]+[y]]
  rows=np.random.default_rng(20261221).permutation(len(a))
  assert np.isfinite(a).all() and len(a)>=320
  for s,r in [('train',rows[:128]),('external',rows[128:640])]:
   Path('sr/'+k+'.'+s).write_bytes(struct.pack('>ii',len(r),len(cols)-1)+a[r].astype('>f8').tobytes())
  print(k,len(a),hashlib.sha256(p.read_bytes()).hexdigest(),flush=True)
 except Exception as e:print('BAD',k,str(e)[:80],flush=True)
with cf.ThreadPoolExecutor(6) as pool:list(pool.map(run,[x.split()[0] for x in open('datasets.txt') if x.strip()]))
