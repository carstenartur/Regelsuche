"""Fresh extrapolation and control families. No coefficients are passed to the search."""
import random,struct
from math import sin,cos,log,sqrt,exp
from pathlib import Path
rng=random.Random(8269247)
Path("unseen").mkdir(exist_ok=True)
with open("unseen.list","w") as out:
 for family in ["difference","ratio","root","log","inverse","sine","free2","noise","poly","null"]:
  for j in range(6):
   key=f"unseen/{family}-{j}"
   a=(-1)**j*rng.uniform(.25,1.3)
   b=rng.uniform(-1.5,1.5)
   perm=list(range(3+j%3))
   rng.shuffle(perm)
   for part,n in [("train",144),("external",120)]:
    with open(key+"."+part,"wb") as file:
     file.write(struct.pack(">ii",n,len(perm)))
     for i in range(n):
      row=[rng.uniform(.5,2.4) if part=="train" or i%2 else rng.uniform(2.4,4) for _ in perm]
      x,y,z=row[:3]
      v={
       "difference":lambda:x-(a*cos(y)*log(z)+b),
       "ratio":lambda:(a*(log(x)-z)+b)/sqrt(y),
       "root":lambda:sqrt(exp(z)+abs(a)*x*y+b+2),
       "log":lambda:log(x+abs(a)*sqrt(y)*z+b+2),
       "inverse":lambda:1/(z+abs(a)*sin(x)*cos(y)+b+4),
       "sine":lambda:sin(.17*(a*x/y+b)),
       "free2":lambda:(a*x+sin(y))/(b*z+8),
       "noise":lambda:x-(a*cos(y)*log(z)+b)+(rng.gauss(0,.01) if part=="train" else 0),
       "poly":lambda:a*x*x+b*y+1,
       "null":lambda:rng.gauss(0,1)
      }[family]()
      file.write(struct.pack(">"+"d"*(len(row)+1),*[row[k] for k in perm],v))
   print(key,key+".train",key+".external",sep="\t",file=out)
