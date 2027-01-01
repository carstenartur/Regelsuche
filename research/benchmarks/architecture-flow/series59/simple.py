import ast,csv,json,sys
from pathlib import Path
from collections import Counter
sys.setrecursionlimit(10000)
def size(expr):
 seen={}
 def walk(t):
  if isinstance(t,ast.Name):return t.id
  if isinstance(t,ast.Constant):return ('number',float(t.value))
  if isinstance(t,ast.UnaryOp) and isinstance(t.op,ast.USub) and isinstance(t.operand,ast.Constant):return ('number',-float(t.operand.value))
  if isinstance(t,ast.UnaryOp):k=(type(t.op).__name__,walk(t.operand))
  elif isinstance(t,ast.BinOp):k=(type(t.op).__name__,walk(t.left),walk(t.right))
  elif isinstance(t,ast.Call):k=(t.func.id,*(walk(x) for x in t.args))
  else:raise ValueError(t)
  return seen.setdefault(k,len(seen))
 walk(ast.parse(expr.replace('^','**'),mode='eval').body)
 return len(seen)
from witness import refs
import statistics
def floor(pool,b):
 return min(k for e,k in pool if e<=b)
def cmp(a,b):
 return '+' if a<b else '-' if a>b else '='
rows=[]
for r in csv.DictReader(open('details.csv')):
 d=r['dataset'];tol=float(r['tol'])
 new=[(float(e),int(k),expr) for s,e,k,expr in csv.reader(open('new/rs/'+d+'.tsv'),delimiter='\t')]
 ref=[(e,k,expr) for e,k,s,expr in refs(d)[0]]
 target=max(float(r['new']),float(r['ref']))+tol
 o={'dataset':d,'target':target}
 for key,method in [('tree',lambda k,f:k),('shared',lambda k,f:size(f))]:
  a,b=[[(e,method(k,f)) for e,k,f in pool] for pool in (new,ref)]
  x=floor(a,target);y=floor(b,target)
  o[key+'_new']=x;o[key+'_ref']=y;o[key+'_simpler']=cmp(x,y)
  for limit in (30,100,300,500):
   u,v=[min(e for e,k in pool if k<=limit) for pool in (a,b)]
   o[key+str(limit)]='=' if abs(u-v)<=tol else cmp(u,v)
 rows.append(o)
with open('simple.csv','w') as f:
 w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
for k in list(rows[0])[2:]:
 v=[r[k] for r in rows];print(k,statistics.median(v) if type(v[0])==int else dict(Counter(v)))
