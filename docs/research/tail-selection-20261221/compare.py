from pathlib import Path
import sys,re,numpy as np,struct,csv
sys.path.insert(0,'repo/scripts/erbench')
from equations import submission_expression,predict
def matrix(path):
 b=Path(path).read_bytes()
 n,d=struct.unpack('>ii',b[:8])
 return np.frombuffer(b[8:],'>f8').reshape((n,d+1)).astype(float)
def audit(r,old):
 k=r[0]; y=matrix(k+'.train')[:,-1]; a=matrix(k+'.external')
 w=a.shape[1]-1
 model=re.sub(r'\bx(\d+)\b',r'x_\1',r[16 if old else 21])
 native=int(r[13 if old else 18])==0
 try:
  text=submission_expression(model,w)
  yhat=predict(text,a[:,:-1])
  test=a[:,-1]
  scale=max(np.longdouble(1e-12),np.max(np.abs(y-np.median(y))))
  with np.errstate(all='ignore'):
   err=np.sqrt(np.mean(((yhat.astype(np.longdouble)-test)/scale)**2))
   hit=np.isrealobj(yhat) and np.isfinite(yhat).all() and (np.abs(yhat-test)<=1e-8+1e-6*np.abs(test)).all()
  return k,int(native),int(hit),float(err) if np.isfinite(err) else np.inf,'ok'
 except Exception as e:return k,int(native),-1,np.inf,type(e).__name__
import math
folder=Path(sys.argv[1])
rows=sorted(l.split('\t') for f in folder.glob('part??.tsv') for l in f.read_text().splitlines())
assert len(set(r[0] for r in rows))==len(rows)==896
assert all(r[1]=='COMPLETED' and max(map(int,r[2:4]))<=20000000 and int(r[5])<=100000 for r in rows)
def clean(v):
 return float(v) if math.isfinite(float(v)) else math.inf
def summary(arm,entries):
 a,b,c,d=map(np.array,zip(*entries))
 print(arm,'hits/lost/new',sum(a),sum(b),sum(a&~b),sum(b&~a),'extreme/removed/new',sum(c>1e6),sum(d>1e6),sum((c>1e6)&(d<=1e6)),sum((c<=1e6)&(d>1e6)),'nonfinite',sum(~np.isfinite(c)),sum(~np.isfinite(d)),'better/worse',sum(d<c),sum(d>c),'quantiles',*[np.quantile(v,[.5,.95,.99],method='inverted_cdf') for v in [c,d]],flush=True)
with (folder/'export.tsv').open('w') as f:
 for panel in ['development','independent']:
  data=[r for r in rows if r[0].startswith(panel+'/')]
  print(panel,len(data),'changed',sum(r[8]=='true' for r in data),'checks/times',[(sum(int(r[i]) for r in data),max(int(r[i]) for r in data)) for i in [4,5,9,10,11]])
  summary('native',[(r[13]=='0',r[18]=='0',clean(r[14]),clean(r[19])) for r in data])
  if len(data[0])==28:
   print('extensions',sum(int(r[22]) for r in data),[sum(int(r[i]) for r in data) for i in [23,24,25]])
   summary('extended',[(r[13]=='0',r[26]=='0',clean(r[14]),clean(r[27])) for r in data])
  entries=[]
  for r in data:
   a,b=audit(r,True),audit(r,False)
   print(*a,*b[1:],sep='\t',file=f)
   entries.append((a[2]==1,b[2]==1,clean(a[3]),clean(b[3])))
  summary('export',entries)
