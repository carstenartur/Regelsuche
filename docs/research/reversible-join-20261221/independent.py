"""New paired families, shuffled axes and nuisance inputs. Includes controls outside the grammar."""
from pathlib import Path
import math,random,struct
from math import sin,cos,log,sqrt,exp
rng=random.Random(921683)
Path('independent').mkdir(exist_ok=True)
with open('independent.list','w') as lines:
 for family in ['skew','quotient','mixed','square','logarithm','root','reciprocal','scaled','interaction','oscillation','affine','noise']:
  for j in range(8):
   key=f'independent/{family}-{j}'
   perm=list(range(3+j%2))
   rng.shuffle(perm)
   a,b,c=[rng.uniform(.4,2) for _ in range(3)]
   for part,n in [('train',160),('external',128)]:
    rows=[]
    for i in range(n):
     x,y,z,q=[rng.uniform(.6,3) if part=='train' or i%2 else rng.uniform(3,5) for _ in range(4)]
     value={
      'skew':lambda: x-sin(y)/sqrt(z),
      'quotient':lambda: (x+cos(z))/(y+sqrt(x)),
      'mixed':lambda: sqrt(x)*sin(y)-log(z)/x,
      'square':lambda: (x+cos(y)/z)**2,
      'logarithm':lambda: log(x+sqrt(z)*y),
      'root':lambda: sqrt(x+exp(y)/z),
      'reciprocal':lambda: 1/(sqrt(x)+y/z),
      'scaled':lambda: (x+a*cos(z))/(y+b*sqrt(x)),
      'interaction':lambda: sin(x*y+z)/(1+x*z),
      'oscillation':lambda: cos(21*x+a*sin(b*x)),
      'affine':lambda: a*x+b*y+c,
      'noise':lambda: x-sin(y)/sqrt(z)+(rng.gauss(0,.01) if part=='train' else 0)
     }[family]()
     rows.append((*[[x,y,z,q][k] for k in perm],value))
    with open(key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,len(perm)))
     for row in rows:out.write(struct.pack('>'+'d'*len(row),*row))
   print(key,key+'.train',key+'.external',sep='\t',file=lines)
