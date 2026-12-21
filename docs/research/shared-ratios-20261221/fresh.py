"""Fresh draws with two on-grammar controls, shifted scales, products and structural counterexamples."""
from pathlib import Path
from math import sin,cos,log,sqrt,exp,tanh
from random import Random
import struct
r=Random(47192031)
Path('bonus').mkdir(exist_ok=True)
with open('bonus.list','w') as lines:
 for family in ['shared','scaled','offgrid','nested','root','product','cascade','noise']:
  for rep in range(6):
   key=family+'-'+str(rep)
   a,b,c,d,e,f=[r.uniform(.12,.48) for _ in range(6)]
   axes=r.sample(range(3),3)
   def ratio(u,v):return (a+b*u-c*v+d*u*v)/(1+e*u+f*v)
   for part,n in [('train',108),('external',144)]:
    with open('bonus/'+key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      row=[r.uniform(.3,1.3) for _ in range(3)]
      if part=='external':row[axes[0]]=r.uniform(1.45,2.1)
      x,y,z=[row[j] for j in axes]
      value=dict(shared=ratio(sin(x),sqrt(y)),scaled=ratio(cos(2*x),y),
       offgrid=ratio(sin((1+a)*x),y),nested=ratio(sin(log(x)),cos(y)),
       root=(x+sin(x))*sqrt(a+b*x),product=(a+x*y)/(1+b*cos(x)+c*z),
       cascade=tanh(sin(a*x+y)/(1+c*z)),noise=ratio(sin(x),sqrt(y)))[family]
      if family=='noise' and part=='train':value+=r.gauss(0,.0001)
      out.write(struct.pack('>dddd',*row,value))
   print(key,'bonus/'+key+'.train','bonus/'+key+'.external',sep='\t',file=lines)
