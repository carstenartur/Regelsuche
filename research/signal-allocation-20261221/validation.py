"""Fresh parameter series plus structurally different checks. No evaluation labels in the fit process."""
from pathlib import Path
import math, random, struct
from math import sin, cos, exp, atan, tanh, tau
rng=random.Random(43917112)
Path('validation').mkdir(exist_ok=True)
with open('validation.list','w') as lines:
 for family in ['triple','two','surface','inverse3','ratio','fast','mixed3','irregularNoise']:
  for j in range(6):
   key=f'validation/{family}-{j}'
   w,u,v,h=[tau*rng.uniform(a,b) for a,b in [(4.1,6.8),(.95,1.56),(.52,.94),(.28,.5)]]
   a,b,c,d=[rng.uniform(-1.9,1.9) for _ in range(4)]
   k=rng.uniform(.8,1.5)
   for part,n in [('train',240),('external',144)]:
    rows=[]
    for i in range(n):
     t=(i+rng.uniform(-.26,.26))*4/n if part=='train' else 4+i/n
     z=rng.uniform(-1,1)
     r=rng.uniform(-1,1)
     x=[t]
     y=cos(w*t+a+k*sin(u*t+b))
     if family=='triple': y=cos(w*t+a+k*sin(u*t+b+.47*sin(v*t+c+.39*sin(h*t+d))))
     if family=='two': y+=.64*cos((w+tau*4.4)*t+c+.71*sin(v*t+d))
     if family=='product': x=[t/(2+z),2+z]
     if family=='surface': x=[t,z]; y=cos(w*t+a+.15*t*z+.37*z*z)
     if family=='inverse3': x=[t-2,z]; y=atan(tanh(exp(.12*(t-2)*z+.29*z+.08*a)))
     if family=='decay': y=cos(w*t+a+k*exp(-.27*t)*sin(u*t+b))
     if family=='gaussian' and part=='train':y+=rng.gauss(0,.04)
     if family=='crossing': y=cos(w*t+3*t*t+a)+.68*cos((w+24)*t-3*t*t+b)
     if family=='quadratic': y=.4+a*t+b*t*t
     if family=='null':y=rng.gauss(0,1)
     if family=='ratio':x=[t,z];y=(a+b*t)/(1.3+z*z+.2*t)
     if family=='offset':y=2+cos(w*t+a+.8*sin(u*t+b+.42*sin(v*t+c)))
     if family=='damped':y=exp(-.4*t)*cos(w*t+a)
     if family=='mixed3':x=[t,z,r];y=cos(w*t+a+.23*r*z+.12*z*t)
     if family=='negative':x=[t,z];y=tanh(-exp(.1*t*z+.25*z+.12*a))
     if family=='reciprocal':x=[t,z];y=1/(2.4+.12*t*z+.22*z+.1*a)
     if family=='fast':y=cos((55+2*j)*t+a+.75*sin(u*t+b))
     if family=='irregularNoise':y=sin(13*t+b)+rng.gauss(0,.71)
     rows.append((*x,y))
    if part=='train':rng.shuffle(rows)
    with open(key+'.'+part,'wb') as out:
     out.write(struct.pack('>ii',n,len(x)))
     for row in rows:out.write(struct.pack('>'+'d'*len(row),*row))
   print(key,key+'.train',key+'.external',sep='\t',file=lines)
