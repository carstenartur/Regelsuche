"""Certify the full order-four telescoper for the symmetrized inner moving coefficient."""
import csv
from collections import defaultdict
from math import prod, comb
from pathlib import Path
import sys
from sympy import Poly, cancel, factor_list, fraction, symbols

J = 4


def rational_coefficient():
    n,s = symbols("n s")
    u,v,w = 2*n+s,4*n+s,2*n-s
    y=s/n
    shared=(y-3)*(y-1)*(y+1)*(y+3)*(y+5)
    A=320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    B=-320*y/((y-3)*(y-1)*(y+1)*(y+3))
    def G(k):
        return k*(6*n+1-2*k)/(2*(6*n-1)*(3*n-k))
    def up(t):
        return (n-1)/(t*(t+1)*(t-n+1))
    def down(t):
        return -(n-1)/((t-1)*t*(t+n-1))
    positive=(180*(y+1)**3/(shared*n*(2*n-1))
              -A*G(n-s)*up(v)-B*G(3*n-s)*down(w))
    negative=-B*G(3*n-s)*up(u)
    f=cancel(positive-negative.subs(s,-s))
    sym=cancel((n+s)*(f+f.subs(s,-2*n-s))/2)
    num,den=fraction(sym)
    P=Poly(num,n,s)
    if any(not c.is_Integer for c in P.coeffs()): raise ArithmeticError("unexpected rational numerator")
    constant,factors=factor_list(den)
    if constant!=1:
        raise ValueError("expected monic denominator factors")
    data=[]
    for factor,e in factors:
        a,b,c=map(int,(factor.coeff(n),factor.coeff(s),factor.subs({n:0,s:0})))
        if factor!=a*n+b*s+c or e!=1 or b not in (0,1):
            raise ValueError("expected simple affine denominator")
        data.append((a,b,c))
    return [(i,j,int(k)) for (i,j),k in P.terms()], data


def linear_product(poly, const, slope=1):
    out=[0]*(len(poly)+1)
    for i,k in enumerate(poly):
        out[i] += k*const
        out[i+1] += k*slope
    return out


def monic_product(constants):
    out=[1]
    for c in constants: out=linear_product(out,c)
    return out


def prove_at(n, rows, terms, factors, intervals, initial):
    D=prod((n+k)**4*(2*(n+k)-1)*(6*(n+k)-1) for k in range(J+1))
    R=[0]*(initial+1)
    for j,op in enumerate(rows):
        nj=n+j
        top=(-1)**j*n**2*prod(6*n+k for k in range(1,6*j+1))
        bottom=nj**2*prod((n+k)**2 for k in range(1,j+1))*prod(a*nj+c for a,b,c in factors if not b)
        scale,rem=divmod(D,bottom)
        if rem: raise AssertionError("uncleared denominator")
        factor=top*scale*sum(c*n**i for i,c in enumerate(op))
        P=[0]*(1+max(jj for i,jj,k in terms))
        for i,jj,k in terms: P[jj]+=k*nj**i
        mask={(a,a*j+c) for a,b,c in factors if b}
        for a,(lo,hi) in intervals.items():
            for c in range(lo,hi+1):
                if (a,c) not in mask: P=linear_product(P,a*n+c)
        for c in range(J-j): P=linear_product(P,n+j+c,-1)
        for c in range(3*(J-j)): P=linear_product(P,3*n+3*j+c)
        for i,value in enumerate(P): R[i]+=value*factor

    A=monic_product([-n-J+1]+[a*n+lo for a,(lo,hi) in intervals.items()])
    B=monic_product([3*n+3*J-1]+[a*n+hi for a,(lo,hi) in intervals.items()])
    degree=len(A)-1
    for d in range(initial-degree+1,-1,-1):
        I=[0]*(d+degree+1)
        binomial=[comb(d,k) for k in range(d+1)]
        for i,a in enumerate(A):
            for k,v in enumerate(binomial):
                I[i+k]+=a*v
            I[i+d]-=B[i]
        if I.pop()!=0 or I[-1]==0: raise AssertionError("singular specialization")
        lead=R.pop()
        R=[I[-1]*v-lead*w for v,w in zip(R,I[:-1],strict=True)]
    return R


def prove(file):
    with file.open() as handle:
        rows=sorted((int(row["lag"]),list(map(int,row["coefficients_constant_first"].split(","))))
                    for row in csv.DictReader(handle,delimiter="\t") if row["rows"]=="6")
    if [j for j,_ in rows]!=list(range(J+1)): raise ValueError("bad six-row operator")
    rows=[r for j,r in rows]
    terms,factors=rational_coefficient()
    roots=defaultdict(set)
    for j in range(J+1):
        for a,b,c in factors:
            if b: roots[a].add(a*j+c)
    intervals={a:(min(v),max(v)) for a,v in roots.items()}
    excess=sum(hi-lo+1 for lo,hi in intervals.values())-sum(bool(b) for a,b,c in factors)
    degree_s=max(j for i,j,k in terms)+excess+4*J
    source_degree=max(i+j for i,j,k in terms)+excess+4*J
    # D has total degree 6(J+1). The remaining prefactor has numerator
    # degree 2+6j and denominator degree 4+2j; its 4j cancels -4j in P.
    initial_degree=6*(J+1)-2+source_degree+max(len(r)-1 for r in rows)
    degree_AB=len(intervals)+1
    steps=degree_s-degree_AB+2
    bound=initial_degree+steps
    for n in range(100,101+bound):
        if any(prove_at(n,rows,terms,factors,intervals,degree_s)):
            raise AssertionError(f"nonzero Gosper remainder at n={n}")
    print(f"Proved the inner moving sector: all {degree_AB-1} remainders vanish at "
          f"{bound+1} exact widths, proving identities of degree at most {bound}.")


if __name__=="__main__":
    prove(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("operators.tsv"))
