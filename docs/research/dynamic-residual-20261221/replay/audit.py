import numpy as np,csv,sys,gzip,json,struct
from pathlib import Path
def numbers(folder,arm):
 rows={}
 for f in sorted(Path('results',folder).glob('*.'+arm)):
  for l in f.read_text().splitlines():
   r=l.split('\t')
   assert r[0] not in rows
   k=r[0]
   if arm=='replay':
    rows[k]=[int(r[1])==0,int(r[2]),float(r[3]),int(r[4])*1e-9]
   else:
    assert r[1]=='COMPLETED' and int(r[2])<=20000000 and int(r[3])<=20000000,r[:4]
    rows[k]=[int(r[13])==0,int(r[12]),float(r[14]),int(r[25])*1e-9,int(r[2]),int(r[3]),int(r[-2])]
 return rows
for folder in sys.argv[1:]:
 a,b,c=[numbers(folder,arm) for arm in ['replay','improved','robust']]
 assert a.keys()==b.keys()==c.keys() and len(c)==len(list(Path(folder).glob('*.train')))
 if folder=='development':
  meta=json.load(open('development/manifest.json'))
  hist=[i for i in csv.DictReader(gzip.open('repo/docs/research/erbench/confirmation-20261212/completed/native-results.tsv.gz','rt'),delimiter='\t') if i['solver']=='submitted-joint']
  assert len(hist)==768 and all(meta[i['id']]['train']==i['train_sha256'] and int(i['numerical'])==a[folder+'/'+i['id']][0] for i in hist)
 for group in (['feynman','strogatz'] if folder in ('sr','noise') else ['']):
  keys=sorted(k for k in c if group in k)
  print(folder,group,len(keys))
  for arm,d in zip(['joint','affine','robust'],[a,b,c]):
   err=np.array([d[k][2] for k in keys]);err[~np.isfinite(err)]=np.inf
   t=np.array([d[k][3] for k in keys])
   r2=[]
   for k,e in zip(keys,err):
    data=Path(k+'.external').read_bytes()
    n,m=struct.unpack('>ii',data[:8])
    y=np.frombuffer(data[8:],'>f8').reshape(n,m+1)[:,-1]
    if np.var(y)>0:r2.append(1-np.longdouble(e)**2*np.mean(y*y)/np.var(y))
   print(arm,'hits',sum(d[k][0] for k in keys),'invalid',sum(d[k][1]>0 for k in keys),'med',np.median(err),'R2',np.median(r2),'R2>.99',sum(x>.99 for x in r2),'seconds',round(t.sum(),1),round(t.max(),2),'robust work',sum(len(d[k])>4 and d[k][-1]>0 for k in keys))
  for ref in [a,b]:
   print('robust +/-',sum(c[k][0] and not ref[k][0] for k in keys),sum(ref[k][0] and not c[k][0] for k in keys),'lower/higher',sum(c[k][2]<ref[k][2] for k in keys),sum(c[k][2]>ref[k][2] for k in keys))
