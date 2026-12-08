"""Construct the normalized fixed source in Q(n)[H2,H3,H4,H5,R1,...,R5]."""
from functools import cache
from pathlib import Path
import sys
from math import prod
import sympy as sy
from sympy.polys.rings import ring
import re

java_source = Path(__file__).resolve().parents[3] / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java"
ROWS = [tuple(map(int,m.split(","))) for m in re.findall(
    r"new Pole\(([ ,0-9-]+)\)", java_source.read_text(encoding="utf-8"))]
if len(ROWS)!=15:
    raise ValueError("expected all 15 source residues")


n,s=sy.symbols("n s")
m=n-1
domain=sy.QQ.frac_field(n)
ringH,*generators=ring("H2,H3,H4,H5,R1,R2,R3,R4,R5",domain)
@cache
def regular_from_100(v):
    # Same-sign coefficients of v(100+t), including a nonzero constant,
    # certify absence of roots on t>=0; all input polynomial coefficients are exact.
    coeffs=sy.Poly(v,n).shift(100).all_coeffs()
    if not coeffs[-1] or not (all(c>=0 for c in coeffs) or all(c<=0 for c in coeffs)):
        raise ArithmeticError(f"unresolved possible specialization at n>=100: {v}")


def scalar(v):
    value=sy.cancel(v)
    regular_from_100(sy.denom(value))
    return ringH.ground_new(domain.from_sympy(value))
@cache
def basis(k,d):
    t=k*n
    h=scalar(1/(n*(2*n-1))) if k==1 else generators[k-2]
    r=generators[k+3]
    for i in range(max(0,d)):
        rho=scalar((t-m)/(t+m+1)); h=h*rho+scalar(m/(t*(t+1)*(t+m+1))); r*=rho;t+=1
    for i in range(max(0,-d)):
        rho=scalar((t+m)/(t-m-1)); h=h*rho-scalar(m/((t-1)*t*(t-m-1)));r*=rho;t-=1
    return h,r
def point(t):
    p=sy.Poly(t,n)
    k,d=int(p.nth(1)),int(p.nth(0))
    if p.degree()!=1 or k==0 or abs(k)>5 or abs(d)>2 or (abs(k)==1 and d*k<0):
        raise ValueError(f"moment outside the regular affine domain: {t}")
    h,r=basis(abs(k),d if k>0 else -d)
    return (h,r) if k>0 else (h-r,-r)
def H(t):return point(t)[0]
def R(t):return point(t)[1]
def res(expr):
    p,q=sy.fraction(sy.cancel(expr))
    den=sy.Poly(q,s);roots=den.ground_roots()
    if len(roots)!=den.degree() or sy.Poly(p,s).degree()>=den.degree():
        raise ValueError("partial fractions require a proper expression with simple poles")
    regular_from_100(den.LC())
    for i,r in enumerate(roots):
        for t in list(roots)[:i]:
            regular_from_100(sy.expand(r-t))
    return {r:scalar(p.subs(s,r)/den.diff().eval(r)) for r in roots}
def reconstruct():
    y=s/n;u,v,w=2*n+s,4*n+s,2*n-s
    D=(y-3)*(y-1)*(y+1)*(y+3)*(y+5)
    A=320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    B=-320*y/((y-3)*(y-1)*(y+1)*(y+3))
    T=lambda k:k*(6*n+1-2*k)/(2*(6*n-1)*(3*n-k))
    Ju=lambda z:m/(z*(z+1)*(z-m))
    Jd=lambda z:-m/((z-1)*z*(z+m))
    Gv=sy.cancel(A*T(n-s)); Gw=sy.cancel(B*T(3*n-s))
    CU=180*(y+1)**3/D
    au=CU/(n*(2*n-1))-Gv*Ju(v)-Gw*Jd(w)
    aw=-Gw*Ju(u);psi=sy.cancel(aw.subs(s,-s))
    f=sy.cancel(au-psi)
    sharp0=sy.cancel((f.subs(s,0)+f.subs(s,-2*n))/2)
    at=lambda expr,i:scalar(expr.subs(s,i))
    out=ringH.zero
    for a,b,c,d,*coeff in ROWS:
        if b or d:continue
        part=ringH.zero
        for h in (-3,-1,1,3,5):
            val=sum(v*(-h)**i for i,v in enumerate(coeff))
            part+=scalar(n*val/prod(j-h for j in (-3,-1,1,3,5) if j!=h))*H(h*n)
        out+=part*H(a*n)*H(c*n)
    out-=at(CU,0)*H(n)*H(2*n)+at(A,0)*H(2*n)*H(4*n)+at(B,0)*H(2*n)**2+at(A,0)*R(2*n)*H(4*n)
    for outer,G,C in ((True,Gv,A),(False,Gw,B)):
        other0=4*n if outer else 2*n
        othern=5*n if outer else n
        # R(3n-1)/R(3n), then R(otherprev)/R(othern).
        end=scalar((2*n-1)*(3*n+m)/(3*n-m-1))*R(n)*at(G,m)
        end*=scalar((othern+m)/(othern-m-1) if outer else (othern-m)/(othern+m+1))
        start=2*(at(G,0)-at(C,0))
        out+=end*H(3*n)*H(othern)-start*H(2*n)*H(other0)
        if outer:out+=end*R(3*n)*H(othern)-start*R(2*n)*H(other0)
    pure=sy.cancel(-Gv*Ju(u)*Ju(v)-Gw*Ju(u)*Jd(w))
    out+=at(pure,0)+sum((q*H(-p) for p,q in res(pure).items()),ringH.zero)
    out+=(2*at(psi,0)+at(f,0)-scalar(sharp0))*H(2*n)-at(psi,-2*n)*R(2*n)
    out+=sum((q*R(-p)*H(2*n+p) for p,q in res(psi).items()),ringH.zero)
    out+=sum((q*H(-p)*H(2*n+p)*scalar(sy.Rational(1,2)) for p,q in res(f).items()),ringH.zero)
    return out

def coefficient_rows():
    rows=[]
    for powers, value in sorted(reconstruct().items()):
        numerator, denominator=sy.fraction(domain.to_sympy(value))
        coeffs=lambda p: [int(c) for c in reversed(sy.Poly(p,n).all_coeffs())]
        rows.append((powers,coeffs(numerator),coeffs(denominator)))
    return rows
