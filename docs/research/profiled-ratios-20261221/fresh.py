"""Fixed independent inputs. Generate before evaluating any of the new arms."""
from pathlib import Path
from math import sin,cos,exp,sqrt,tanh
from random import Random
import struct
r=Random(718540212)
Path('trial').mkdir(exist_ok=True)
with open('trial.list','w') as lines:
 for family in ['wave','cosine','growth','third','deep','coupled','gaussian','spikes']:
  for rep in range(6):
   key='trial/'+family+'-'+str(rep)
   a,b,c,d,e,f,g=[r.uniform(.12,.48) for _ in range(7)]
   axes=r.sample(range(3),3)
   w=r.uniform(.68,1.79)
   def ratio(u,v,t=0):return (a+b*u-c*v+d*u*v)/(1+e*u+f*v+g*t)
   for part,n in [('train',108),('external',144)]:
    with open(key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      row=[r.uniform(.3,1.3) for _ in range(3)]
      if part=='external':row[axes[0]]=r.uniform(1.45,2.1)
      x,y,z=[row[j] for j in axes]
      value=dict(wave=ratio(sin(w*x),y),cosine=ratio(cos(w*x),sqrt(y)),
       growth=ratio(exp(w*x),y),third=ratio(x,y,cos(z)),deep=ratio(x,y,sqrt(z+sin(z))),
       coupled=ratio(tanh(x*y),sin(z+x),sqrt(y)),gaussian=ratio(sin(x),y),spikes=ratio(sin(x),y))[family]
      if family in ('gaussian','spikes') and part=='train':
       value+=r.gauss(0,.0001)
       if family=='spikes' and i%19==0:value+=r.choice([-.04,.04])
      out.write(struct.pack('>dddd',*row,value))
   print(key,key+'.train',key+'.external',sep='\t',file=lines)
