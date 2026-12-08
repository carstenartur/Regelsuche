"""Finite-field rank obstruction for a bounded telescoping ansatz on the signed sum."""
from functools import cache
from itertools import product
from math import factorial
from random import Random
import numpy as np
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from pfaffian_replay import matchings,numerator_coefficients,operator,evaluate
P=1000000007
structure=list(matchings())
@cache
def weights(n):
    a=numerator_coefficients(n)
    d=(factorial(n)**6)*720*a[0]**3
    return tuple(v%P for v in a),factorial(6*n)*pow(d,-1,P)%P
@cache
def denominator(k,s,n):
    return k*n*pow(k*n+s,-1,P)%P
@cache
def summand(n,v):
    w,c=weights(n)
    sums=(0,v[0],v[1],v[0]+v[1],v[2],v[0]+v[2],v[1]+v[2],sum(v))
    u=0
    for sign,masks in structure:
        term=sign
        for k,mask in enumerate(masks,1):term=term*denominator(k,sums[mask],n)%P
        u+=term
    return (u*c%P)*w[v[0]]%P*w[v[1]]%P*w[v[2]]%P
def basis(v,exponents):
    return np.array([pow(v[0],i,P)*pow(v[1],j,P)%P*pow(v[2],k,P)%P for i,j,k in exponents],dtype=np.int64)
def rank(m):
    m=m.copy();pivots=[];orig=np.arange(len(m));det=1
    for j in range(m.shape[1]):
        k=len(pivots);nz=np.flatnonzero(m[k:,j])
        if not len(nz):continue
        chosen=k+nz[0]
        if chosen!=k:m[[k,chosen]]=m[[chosen,k]];orig[[k,chosen]]=orig[[chosen,k]]
        pivots.append(int(orig[k]));a=int(m[k,j]);det=det*a%P
        m[k,j:]=m[k,j:]*pow(a,-1,P)%P
        m[k+1:,j:]=(m[k+1:,j:]-m[k+1:,j:j+1]*m[k,j:])%P
    return len(pivots),det
def test(n,d):
    exponents=[v for v in product(range(d+1),repeat=3) if sum(v)<=d]
    cols=6*len(exponents)
    points=list(product(range(1,n-1),repeat=3));Random(181196+n+d).shuffle(points)
    matrix=[];op=operator(); law=[evaluate(row,n)%P for row in op]
    for v in points[:cols+50]:
        v0=basis(v,exponents)
        line=[]
        for k in (n,n+4):
            left=summand(k,v)*v0%P
            for i in range(3):
                vp=tuple(x+(i==j) for j,x in enumerate(v))
                right=summand(k,vp)*basis(vp,exponents)%P
                line.extend((right-left)%P)
        line.append(sum(c*summand(n+j,v) for j,c in enumerate(law))%P)
        matrix.append(line)
    m=np.array(matrix,dtype=np.int64)
    a, aug = rank(m[:, :-1]), rank(m)
    if a[0] != cols or aug[0] != cols + 1:
        raise ArithmeticError("expected full column rank and inconsistent augmented column")
    print(f"width={n} degree={d} coefficient_rank={a[0]} augmented_rank={aug[0]}")

def diagonal_specialization():
    from sympy import Symbol, cancel, factor
    from math import comb
    t = Symbol("t")

    @cache
    def skeleton(opened, closed):
        if closed == 63:
            return 1
        active = ((1 << opened) - 1) ^ closed
        choices = [(1, opened + 1, closed)] if opened < 6 else []
        for h in range(opened):
            if active & (1 << h):
                sign = (-1) ** ((closed >> (h + 1)).bit_count())
                choices.append((sign, opened, closed | (1 << h)))
        return cancel(sum(sign * skeleton(f, c) / (1 - (f-c.bit_count()) * t)
                          for sign, f, c in choices))

    specialization = factor(t**12 * skeleton(0, 0))
    if cancel(specialization - t**12/(1-t)**6) != 0:
        raise ArithmeticError("skeletal rational specialization mismatch")
    op = operator()
    value = sum(evaluate(row, 20) * comb(120+6*j-7,5) for j, row in enumerate(op))
    if value % P != 688251670:
        raise ArithmeticError("unexpected diagonal-residual specialization")
    print("R(t,...,t)=", specialization, "; [t^120] specialized residual mod p=", value % P)

if __name__ == "__main__":
    test(17, 4)
    test(19, 4)
    diagonal_specialization()
