from random import Random
from math import sin,cos,log
import struct
r=Random(3457935)
with open('extra.list','w') as lines:
 for family in ['shift','quotient','outside','cross']:
  for rep in range(8):
   key=family+'-'+str(rep)
   a,b,c,d,e=[r.uniform(.4,1.3) for _ in range(5)]
   for part,n in [('train',93),('external',121)]:
    with open('fresh/'+key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      x,y,z=[r.uniform(.2,2.1) for _ in range(3)]
      if part=='external':z=r.uniform(2.2,3.2)
      target={'shift':sin(2*a+3*b*sin(z)-3*c*x*x),
       'quotient':(a-b*cos(x))*(c+d*z)/(1+.3*e*y),
       'outside':cos(a+b*log(z)-c*sin(x*y)),
       'cross':(a+b*sin(y))*(c-d*cos(z))/(1+.2*e*x)}[family]
      out.write(struct.pack('>dddd',x,y,z,target))
   print(key,'fresh/'+key+'.train','fresh/'+key+'.external',sep='\t',file=lines)
