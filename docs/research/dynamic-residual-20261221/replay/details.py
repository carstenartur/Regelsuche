import sys,json,numpy as np,csv,math
from pathlib import Path
from audit import numbers
for folder in ['development','independent','sr','noise','fm']:
 a,b,c=[numbers(folder,arm) for arm in ['replay','improved','robust']]
 assert a.keys()==b.keys()==c.keys()
 if folder in ['development','independent']:
  meta=json.load(open(folder+'/manifest.json'))
  family={}
  for k in a:
   m=meta[k.split('/')[1]]
   family.setdefault(m['group'],[]).append(k)
  delta=[sum(c[k][0]-a[k][0] for k in ks) for ks in family.values()]
  print(folder,'families +/-/tie',sum(x>0 for x in delta),sum(x<0 for x in delta),delta.count(0),'losses',[meta[k.split('/')[1]]['task'] for k in a if a[k][0] and not c[k][0]])
  print('never/sometimes/always',[[sum(sum(d[k][0] for k in ks)==v for ks in family.values()) for v in range(len(next(iter(family.values())))+1)] for d in [a,c]])
 if folder=='sr':print('new hits',[k for k in c if c[k][0] and not a[k][0]])
 if folder=='fm':
  for s in sorted({k.split('-')[0] for k in a}):
   keys=[k for k in a if k.startswith(s+'-')]
   print(s,[(sum(d[k][0] for k in keys),round(np.median([d[k][2] for k in keys]),7)) for d in [a,b,c]])
 print(folder,'robust changes',[(k,b[k][2],c[k][2]) for k in c if b[k][2]!=c[k][2] and math.isfinite(c[k][2])][:10])
 print('max seconds',max(d[k][3] for d in [a,b,c] for k in a))
for name in ['silver','wh','par']:
 f=Path('results/'+name+'-control.txt')
 if not f.exists():continue
 rates={}
 for l in f.read_text().splitlines():
  if l.startswith('TEST'):
   _,_,arm,i,y=l.split()
   rates.setdefault(arm,[]).append(float(y)*1000)
 print(name,rates)
 if 'EXTENDED_LINEAR' in rates:
  for arm in rates:
   print(arm,'gain %',100*(1-np.array(rates['NONLINEAR'])/np.array(rates[arm])))
p=Path('results/symbol.tsv')
for group in ['development','independent']:
 for arm in ['replay','robust']:
  r=[l.split('\t')[-1] for l in p.read_text().splitlines() if l.startswith(group+'/') and l.split('\t')[1]==arm]
  print(group,arm,len(r),r.count('1'),r.count('0'),len(r)-r.count('1')-r.count('0'))
