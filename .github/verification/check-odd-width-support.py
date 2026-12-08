from pathlib import Path
from tempfile import TemporaryDirectory
import shutil
import subprocess
src='regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/combinatorics/IntegerPartitions.java'
jdk=Path(shutil.which('javac')).resolve().parent
heights=list(range(401))+[450,500,600,750,900,1000,1250,1500,1750,2000]
limit=max(heights)
# Euler's pentagonal recurrence yields unrestricted partition counts. Multiplying
# by the even pentagonal series gives the distinct-part product, also the odd-part product.
g=sorted([(z*(3*z-1)//2,(-1)**abs(z)) for z in range(-40,41) if z and z*(3*z-1)//2<=limit])
p=[1]
for n in range(1,limit+1):
 p.append(-sum(sign*p[n-k] for k,sign in g if k<=n))
expect={n:p[n]+sum(sign*p[n-2*k] for k,sign in g if 2*k<=n) for n in heights}
with TemporaryDirectory() as td:
 d=Path(td)
 (d/'IntegerPartitions.java').write_bytes(subprocess.check_output(['git','show','47da16e34873612b399b508aa7701b1c5fc0e932:'+src]))
 (d/'CheckCounts.java').write_text("""import de.regelsuche.math.algorithms.combinatorics.IntegerPartitions;
public class CheckCounts {
    public static void main(String[] heights) {
        for (String input : heights) {
            int n = Integer.parseInt(input);
            System.out.println(n + " " + IntegerPartitions.countIntoOddParts(n));
        }
    }
}
""")
 subprocess.run([jdk/'javac','-d',td,str(d/'IntegerPartitions.java'),str(d/'CheckCounts.java')],check=True)
 result=subprocess.check_output([jdk/'java','-Xmx256m','-cp',td,'CheckCounts',*map(str,heights)],text=True)
 got={int(k):int(v) for line in result.splitlines() for k,v in [line.split()]}
 assert got==expect
 print('IntegerPartitions.countIntoOddParts agrees with the independent pentagonal product quotient for',len(got),'heights through',limit,'including',got[limit],'at height 2000.')

from fractions import Fraction as F
from itertools import permutations
from collections import Counter
from math import prod
import subprocess
from types import ModuleType

oid = '47da16e34873612b399b508aa7701b1c5fc0e932'
path='docs/research/shifted-strip-width/fence_stokes.py'
module=ModuleType('stokes')
exec(compile(subprocess.check_output(['git','show',oid+':'+path]),path,'exec'),module.__dict__)

class Laurent:
    """Terms through (1/q)^2. Every Stokes divisor is linear in q.

    A diagonal reduction multiplies by at most q before dividing by a linear
    polynomial, so dropping (1/q)^3 never feeds back into the requested coefficient.
    """
    def __init__(self, value=0):
        if isinstance(value,Laurent):
            self.c=value.c
        elif isinstance(value,dict):
            self.c={i:F(a) for i,a in value.items() if a and -1<=i<=2}
        else:
            self.c={0:F(value)} if value else {}
    def __bool__(self):
        return bool(self.c)
    def __pow__(self, power):
        if power!=0: raise ValueError(power)
        return Laurent(1)
    def __add__(self,other):
        b=Laurent(other).c
        return Laurent({k:self.c.get(k,0)+b.get(k,0) for k in self.c.keys()|b.keys()})
    __radd__=__add__
    def __sub__(self,other):
        return self+(-1)*Laurent(other)
    def __mul__(self,other):
        b=Laurent(other).c
        c=Counter()
        for i,x in self.c.items():
            for j,y in b.items():
                if -1<=i+j<=2: c[i+j]+=x*y
        return Laurent(dict(c))
    __rmul__=__mul__
    def __truediv__(self,other):
        b=Laurent(other).c
        assert b.keys() <= {-1,0} and b[-1]
        out={}
        for exponent in range(0,3):
            out[exponent]=(self.c.get(exponent-1,0)-b.get(0,0)*out.get(exponent-1,0))/b[-1]
        return Laurent(out)

def rate(k):
    return F((-1)**((k-1)//2),k**k)

q=Laurent({-1:1})
cnt=0
for n in range(3,32,2):
    direct=module.shift(n,q)
    other=module.shift(n,q,choose_last=True)
    for a in range(1,n,2):
        for b in range(a,n,2):
            c=n-a-b
            if c<b: continue
            key=(a,b,c)
            want=(rate(a)*rate(b)*rate(c)-rate(n))*sum(F(1,(u+v)*(v+w)) for u,v,w in set(permutations(key)))
            assert direct[key].c=={2:want}==other[key].c,(n,key,direct[key].c,other[key].c,want)
            cnt+=1
print('Exact Laurent expansions from both reduction orders equal the closed rational coefficient for',cnt,'triples at all odd lengths from 3 to',n)
