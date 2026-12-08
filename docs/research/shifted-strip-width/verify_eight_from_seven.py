"""Verify the eight-to-seven bridge on the two certified width operators."""
import csv
from math import comb, prod
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
from ratpoly import Rat, pol, x, one


def load(directory, name, first_column, keys):
    with (directory/name).open(encoding="utf-8",newline="") as stream:
        rows=list(csv.DictReader(stream,delimiter="\t"))
    if [r[first_column] for r in rows] != keys:
        raise ArithmeticError(f"unexpected coefficients in {name}")
    return [pol(list(map(int,r["coefficients_constant_first"].split(",")))) for r in rows]


def shift(r, steps=1):
    return Rat(r.p(x+steps),r.q(x+steps))


def rising(k):
    return prod((k*x+j for j in range(1,k+1)),start=one)


def quotient(operator, q):
    """Polynomial division on the right by E-q, performed from highest shift to lowest."""
    result=[None]*(len(operator)-1)
    carry=Rat(operator[-1])
    for j in reversed(range(len(result))):
        result[j]=carry
        carry=Rat(operator[j])+carry*shift(q,j)
    if carry:
        raise ArithmeticError("nonzero right-division remainder")
    return result


def reduce_bridge(weights, seven, reduced):
    """Compute each coefficient after reduction to the five shifted A7 values."""
    terms=list(weights)
    residues=[Rat() for _ in terms]
    binomial_step=Rat(rising(8),rising(7)*(x+1))
    for k,f in enumerate(reduced):
        residues=[r+f*t for r,t in zip(residues,terms,strict=True)]
        if k+1<len(reduced):
            shifted=[Rat()]+[binomial_step*shift(t) for t in terms]
            last=shifted.pop()
            terms=[t-last*Rat(a,seven[-1]) for t,a in zip(shifted,seven[:-1],strict=True)]
    return residues


def regular(poly, start):
    c=poly(x+start).coeffs()
    return bool(c[0]) and (all(v>=0 for v in c) or all(v<=0 for v in c))


def initial(operator,values,last):
    values=[0,*values]
    while len(values)<=last:
        n=len(values)-len(operator)+1
        z,r=divmod(-sum(int(a(n))*b for a,b in zip(operator[:-1],values[n:])),int(operator[-1](n)))
        if r:
            raise ArithmeticError("nonintegral starting value")
        values.append(z)
    return values


def verify(directory):
    seven=load(directory,"seven-operator.tsv","lag",list(map(str,range(6))))
    eight=load(directory,"eight-operator.tsv","lag",list(map(str,range(7))))
    D,*weights=load(directory,"eight-from-seven.tsv","coefficient",["D","P0","P1","P2","P3","P4"])
    # Reduced quotient of (-1)^n binom(8n,3n)(n-2)/(8n-1). The integer normalization
    # (positive leading denominator, coprime integer coefficient content) fixes r and s.
    q=Rat(-rising(8)*(x-1)*(8*x-1),rising(5)*rising(3)*(x-2)*(8*x+7))
    r,s=q.p,q.q
    if not all(regular(poly,3) for poly in (D,s,eight[-1],seven[-1])):
        raise ArithmeticError("unexcluded pole for n >= 3")
    reduced=quotient(eight,q)
    w=[Rat(a,s*D) for a in weights]
    if any(reduce_bridge(w,seven,reduced)):
        raise ArithmeticError("bridge does not give a solution of the reduced operator")
    # Multiplication by D(n)s(n) removes the apparent singularity at n=2.
    a=initial(seven,[1,1,64,33461,69705920],11)
    u=initial(eight,[1,1,128,195025,1546100352,40820345224064],8)
    for n in range(1,8):
        if D(n)*(s(n)*u[n+1]-r(n)*u[n])!=comb(8*n,n)*sum(P(n)*a[n+j] for j,P in enumerate(weights)):
            raise ArithmeticError(f"bridge fails at width {n}")
    changed=w.copy()
    changed[0] += Rat(one,s*D)
    if not any(reduce_bridge(changed,seven,reduced)):
        raise ArithmeticError("unit change in P0 was not detected")
    print("All five rational bridge coefficients vanish. Five initial windows agree, both early widths agree.")
    print("Unit perturbation detected. The bridge holds at every positive width for the certified operators and initial values.")


if __name__=="__main__":
    verify(HERE)
