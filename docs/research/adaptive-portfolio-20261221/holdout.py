"""Additional families fixed after developing the original-preservation option."""
from random import Random
from math import exp,log,sin,cos,sqrt
import struct
from pathlib import Path
r=Random(902641837)
Path('holdout').mkdir(exist_ok=True)
with open('holdout.list','w') as lines:
 for family in ['radical','saturated','shiftlog','envelope','composed']:
  for rep in range(8):
   key=family+'-'+str(rep)
   a,b,c,d,e=[r.uniform(.35,1.65) for _ in range(5)]
   for part,n in [('train',128),('external',144)]:
    with open('holdout/'+key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,2))
     for i in range(n):
      x,y=[r.uniform(.3,1.7) for _ in range(2)]
      if part=='external': x=r.choice([r.uniform(.08,.27),r.uniform(1.8,2.4)])
      value=dict(radical=a+b*sqrt(x)+c*y/x,saturated=a*x/(b+x)+c*y/(d+y),
         shiftlog=a*log(x+b)+c*y*y,envelope=exp(-a*x)*sin(b*y+c*x),
         composed=cos(a+b*log(x)+c*sqrt(y)))[family]
      out.write(struct.pack('>ddd',x,y,value))
   print(key,'holdout/'+key+'.train','holdout/'+key+'.external',sep='\t',file=lines)
