"""Fresh confirmation panel. Run both arms after fixing the final allocation."""
from pathlib import Path
import math,random,struct
from math import sin,cos,log,sqrt,exp
rng=random.Random(921684)
Path('confirm').mkdir(exist_ok=True)
with open('confirm.list','w') as lines:
 for family in ['division','chain','difference','nonlinear','phase','bias','noise','null']:
  for j in range(5):
   key=f'confirm/{family}-{j}'
   perm=list(range(3+j%3))
   rng.shuffle(perm)
   a,b,c=[rng.uniform(.4,2) for _ in range(3)]
   for part,n in [('train',176),('external',144)]:
    rows=[]
    for i in range(n):
     x,y,z,q,r=[rng.uniform(.35,2.1) if part=='train' or i%2 else rng.uniform(2.1,4.5) for _ in range(5)]
     value={
      'division':lambda: (log(y)-z)/(x+exp(y)),
      'chain':lambda: sqrt(exp(z)-cos(x)*sin(y)),
      'difference':lambda: (x-log(z))*cos(y)-z,
      'nonlinear':lambda: log(sin(x/(y+z+4))),
      'phase':lambda: sin(15*x+a*sin(b*z+c*x)),
      'bias':lambda: (log(y)-z+a)/(x+exp(y)),
      'noise':lambda: (x-log(z))*cos(y)-z+(rng.gauss(0,.01) if part=='train' else 0),
      'null':lambda: rng.gauss(0,1)
     }[family]()
     rows.append((*[[x,y,z,q,r][k] for k in perm],value))
    with open(key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,len(perm)))
     for row in rows:out.write(struct.pack('>'+'d'*len(row),*row))
   print(key,key+'.train',key+'.external',sep='\t',file=lines)
