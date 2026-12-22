from random import Random
from math import sin,cos,exp,tanh,atan
from pathlib import Path
import struct
r=Random(932150481)
Path('panel').mkdir(exist_ok=True)
with open('panel.list','w') as lines:
 for family in ['wave','decay','mixed','product','ratio','interaction','poly','nested','noise','rational']:
  for rep in range(8):
   key=family+'-'+str(rep)
   a,b,c,d,e=[r.uniform(.35,1.8) for _ in range(5)]
   for part,n in [('train',112),('external',144)]:
    with open('panel/'+key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      x,y,z=[r.uniform(-1.3,1.3) for _ in range(3)]
      if part=='external': x=r.choice([-1,1])*r.uniform(1.35,2.1)
      t=dict(wave=a+b*sin(c*x)+d*cos(e*y),decay=a-b*exp(-c*x)+d*sin(e*z),
       mixed=a+b*tanh(c*y)-d*atan(e*x),product=(a+b*sin(x))*(c+d*cos(y)),
       ratio=(a+b*sin(x))/(3+c*cos(y)),interaction=sin(a*x*y+b*z)+c,
       poly=a+b*x*x+c*z, nested=exp(a*sin(b*x)+c*cos(y)),
       noise=a+b*sin(c*x)+d*cos(e*y),rational=(a+b*x*x+c*sin(y))/(1+d*z*z))[family]
      if family=='noise' and part=='train': t+=r.gauss(0,.002)
      out.write(struct.pack('>dddd',x,y,z,t))
   print(key,'panel/'+key+'.train','panel/'+key+'.external',sep='\t',file=lines)
