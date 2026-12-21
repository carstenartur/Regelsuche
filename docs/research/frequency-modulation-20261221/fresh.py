"""Generate shuffled time samples with external future points. No reference parameters enter fitting."""
import random,struct,math
from pathlib import Path
from math import sin,cos,tau
def generate(folder,seed,reps):
 rng=random.Random(seed)
 Path(folder).mkdir(exist_ok=True)
 with open(folder+'.list','w') as lines:
  for family in ['periodic','irregular','chirp','fast','nested','dual','stationary','twofm','projected','noise','unseen','null']:
   for j in range(reps):
    key=f'{folder}/{family}-{j}'
    d=2 if family=='projected' else 1
    fc=rng.uniform(4.5,6.1)
    fm=rng.uniform(.68,1.24) if family!='fast' else rng.uniform(2.1,2.7)
    freq=rng.uniform(.44,.9)
    rate=fc+rng.uniform(2.3,3.8)
    beta=rng.uniform(.86,1.7)
    p,q,r,h=[rng.uniform(-math.pi,math.pi) for _ in range(4)]
    for phase,n in [('train',224),('external',128)]:
     rows=[]
     for i in range(n):
      t=i*4/n if phase=='train' else 4+i/n
      if family in ('irregular','projected','twofm') and phase=='train':t+=rng.uniform(-.42,.42)*4/n
      z=rng.uniform(-.7,.7)
      x=[t] if d==1 else ([z,t-z] if j%2==0 else [t+z,z])
      carrier=tau*fc*t+p
      mod=tau*fm*t+q
      extra=tau*freq*t+r
      if family=='nested':mod+=.55*sin(extra)
      y=.17+1.12*cos(carrier+beta*sin(mod))
      if family=='chirp':y=.4+cos(carrier+.9*t*t)
      if family=='dual':y=cos(carrier+beta*sin(mod)+.46*sin(1.87*mod+h))
      if family=='stationary':y+=.85*cos(tau*rate*t+h)
      if family=='twofm':y+=.67*cos(tau*rate*t+h+.84*sin(extra))
      if family=='unseen':y=cos(carrier+beta*sin(mod+.75*sin(extra+.42*cos(2.55*t))))
      if family=='noise' and phase=='train':y+=rng.gauss(0,.035)
      if family=='null':y=rng.gauss(0,1)
      rows.append((*x,y))
     if phase=='train':rng.shuffle(rows)
     with open(key+'.'+phase,'wb') as out:
      out.write(struct.pack('>ii',n,d))
      for row in rows:out.write(struct.pack('>'+'d'*(d+1),*row))
    print(key,key+'.train',key+'.external',sep='\t',file=lines)
if __name__=='__main__':
 generate('pilotfm',518811,2)
 generate('freshfm',7638301,5)
