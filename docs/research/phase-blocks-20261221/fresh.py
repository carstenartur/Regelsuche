from random import Random
from math import sin,cos,exp
from pathlib import Path
import struct
r=Random(9187231)
Path('fresh').mkdir(exist_ok=True)
with open('fresh.list','w') as lines:
 for family in ['cosine','sine','nested','ratio','transformed','unseen','noise','control']:
  for rep in range(8):
   key=family+'-'+str(rep)
   a,b,c,d,e=[r.uniform(.35,1.2) for _ in range(5)]
   def target(x,y,z):
    return {'cosine':cos(5*a+4*b*x-4*c*y),'sine':sin(4*a-4*b*x+4*c*y),
     'nested':cos(4*a+5*b*sin(x)+4*c*cos(y)),
     'ratio':(a+b*x)*(c-d*y)/(1+.16*e*z),
     'transformed':(a+b*sin(x))*(c-d*y)/(1+.16*e*z),
     'unseen':sin(3*a*x*y+b*exp(c*z)),
     'noise':cos(4*a*x+b*y)+r.gauss(0,.002),
     'control':a+b*x+c*y*y}[family]
   for part,n in [('train',100),('external',128)]:
    with open('fresh/'+key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      x,y,z=[r.uniform(-1.3,1.3) for _ in range(3)]
      if part=='external': x=r.choice([-1,1])*r.uniform(1.35,2.1)
      out.write(struct.pack('>dddd',x,y,z,target(x,y,z)))
   print(key,'fresh/'+key+'.train','fresh/'+key+'.external',sep='\t',file=lines)
