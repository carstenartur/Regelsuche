from pathlib import Path
import math,random,struct
rng=random.Random(63101871)
Path('chains').mkdir(exist_ok=True)
with open('chains.list','w') as lines:
 for family in ['fraction','chain','feedback','fork','cascade','log','noise','unseen']:
  for rep in range(6):
   key='chains/'+family+'-'+str(rep)
   axes=rng.sample(range(3),3)
   a,b,c,d,e,f=[rng.uniform(.14,.79) for j in range(6)]
   for phase,n in [('train',108),('external',144)]:
    with open(key+'.'+phase,'wb') as out:
     out.write(struct.pack('>ii',n,3))
     for i in range(n):
      row=[rng.uniform(.35,1.35) for j in range(3)]
      if phase=='external':row[axes[rep%3]]=rng.uniform(1.48,2.1)
      x,v,w=(row[j] for j in axes)
      u=math.log(x)+1 if family=='log' else x+rep%2
      r=1/u
      q=1/(v+r)
      last=dict(chain=r*q,feedback=1/(u+q),fork=1/(w+r),cascade=1/(w+q),log=1/(w+q),
                noise=1/(w+q),unseen=1/(w+math.sin(q)),fraction=r*v)[family]
      y=a+b*r-c*q+d*last
      if family=='fraction':y=(a+b*r-c*v+d*r*v)/(1+e*r+f*v)
      if family=='noise' and phase=='train':y+=rng.gauss(0,.0001)
      out.write(struct.pack('>dddd',*row,y))
   print(key,key+'.train',key+'.external',sep='\t',file=lines)
