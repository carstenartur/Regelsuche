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
 model=re.sub(r'\bx(\d+)\b',r'x_\1',r[5 if old else 16])
 native=int(r[1 if old else 13])==0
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
for folder in ['development','independent']:
 for arm in ['replay','robust']:
  rows=[audit(l.split('\t'),arm=='replay') for f in sorted(Path('results',folder).glob('*.'+arm)) for l in f.read_text().splitlines()]
  with open('results/'+folder+'-'+arm+'-export.tsv','w') as f:csv.writer(f,delimiter='\t').writerows(rows)
  print(folder,arm,len(rows),sum(x[2]==1 for x in rows),sum(x[1]!=x[2] for x in rows),sum(x[2]<0 for x in rows),sum(x[3]>1e6 for x in rows),np.quantile([x[3] for x in rows],[.5,.95,.99],method='inverted_cdf'),flush=True)
