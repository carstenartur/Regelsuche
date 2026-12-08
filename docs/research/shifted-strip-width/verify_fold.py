"""Prove source folding and the half-binomial Cauchy transform reduction."""
from fractions import Fraction as Q
from math import comb, prod
from sympy import symbols, cancel


def symbolic():
    n, s, t = symbols("n s t")
    y = s/n
    B = -320*y/((y-3)*(y-1)*(y+1)*(y+3))
    k = 3*n-s
    g_ratio = k*(6*n+1-2*k)/(2*(6*n-1)*(3*n-k))
    u = 2*n+s
    incr = (n-1)/(u*(u+1)*(u-n+1))
    aw = cancel(-B*g_ratio*incr)
    poles = (-n,n,n+1,2*n,2*n+1,3*n)
    q = 160*n**3*(n-1)*(2*s-1)/((6*n-1)*prod(s-p for p in poles))
    if cancel(q-aw.subs(s,-s)) != 0:
        raise AssertionError("reflected coefficient differs from the source")
    # Lagrange interpolation of the proper, simple-pole rational function q.
    def h(p):
        return 160*n**3*(n-1)*(2*p-1)/((6*n-1)*prod(p-d for d in poles if p!=d))
    # Check q in Q(n,s). For each pole use the elementary partial fractions
    # 1/((s-p)(s+2n+t))=[1/(s-p)-1/(s+2n+t)]/(2n+t+p).
    if cancel(q-sum(h(p)/(s-p) for p in poles)) != 0:
        raise AssertionError("incorrect residues")
    p = symbols("p")
    if cancel(1/((s-p)*(s+2*n+t)) -
              (1/(s-p)-1/(s+2*n+t))/(2*n+t+p)) != 0:
        raise AssertionError("Cauchy decomposition")
    # Exchange of the two original Cauchy indices separates the discarded part.
    if cancel((1/(t-p)-1/(-2*n-s-p))/(2*n+s+t)-1/((t-p)*(2*n+s+p))) != 0:
        raise AssertionError("exchanged Cauchy correction")
    A=320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    k=n-s
    ratio=k*(6*n+1-2*k)/(2*(6*n-1)*(3*n-k))
    v=4*n+s
    increment=(n-1)/(v*(v+1)*(v-n+1))
    if cancel(q.subs(s,-2*n-s)-A*ratio*increment) != 0:
        raise AssertionError("remaining homogeneous scalar sum failed to cancel")


def verify_width(n):
    m=n-1
    poles=(-n,n,n+1,2*n,2*n+1,3*n)
    c=lambda j: Q((1 if j==0 else 2)*(-1)**j*comb(2*m,m-j),comb(2*m,m))
    b=lambda j: Q((-1)**abs(j)*comb(2*m,m-abs(j)),comb(2*m,m))
    H=lambda t: sum(c(j)/(t+j) for j in range(n))
    R=lambda t: 2*Q((-1)**m*prod(range(1,m+1))**2,prod(t+j for j in range(-m,m+1)))
    psi=lambda z: Q(160*n**3*(n-1)*(2*z-1),(6*n-1)*prod(z-p for p in poles))
    res=lambda p: Q(160*n**3*(n-1)*(2*p-1),
                    (6*n-1)*prod(p-q for q in poles if q!=p))
    negative=sum(b(j)*psi(-j)*H(2*n-j) for j in range(n))
    positive=sum(b(j)*psi(j)*H(2*n+j) for j in range(n))
    bilateral=sum(b(j)*psi(j)*H(2*n+j) for j in range(-m,m+1))
    hypergeom=sum(c(j)*psi(-2*n-j)*R(2*n+j) for j in range(n))/2
    constants=sum(res(p)*R(-p)*H(2*n+p) for p in poles)/2
    endpoint=psi(0)*H(2*n)
    if bilateral!=hypergeom+constants or negative!=hypergeom+constants-positive+endpoint:
        raise AssertionError(f"moving-sector folding at width {n}")
    if negative==hypergeom+constants-positive:
        raise AssertionError("missing-origin perturbation did not register")


if __name__=="__main__":
    symbolic()
    for n in range(2,24):
        verify_width(n)
    print("Proved reflected rational coefficient and Cauchy decomposition; checked 22 "
          "exact finite sums with both endpoints and rejected all missing-origin controls.")
