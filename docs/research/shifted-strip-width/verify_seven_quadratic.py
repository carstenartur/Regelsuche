"""Exact certificates for the two highest moving-moment products after E+1."""
from fractions import Fraction as Q
from math import comb, factorial
from pathlib import Path
import csv
import sympy as sy


def require(condition, message):
    if not condition:
        raise ArithmeticError(message)


def exact_identity(expression):
    if sy.cancel(expression) != 0:
        raise ArithmeticError(f"nonzero rational residual: {expression}")


def symbolic_check(pole_file):
    n, k, a, b, y = sy.symbols("n k a b y")
    # Read the reduced seven-row Pfaffian coefficients, including the reflected term.
    poles = {}
    common = sy.prod(y + j for j in (-4, -3, -2, -1, 1, 2, 3, 4, 5, 6))
    with pole_file.open(encoding="utf-8") as inp:
        for i, row in enumerate(csv.reader(inp, delimiter="\t")):
            if i == 0:
                continue
            if int(row[1]) and int(row[3]):
                poles[tuple(map(int, row[:4]))] = sum(int(c)*y**j for j, c in enumerate(row[4].split(","))) / common
    expected = {(2,1,2,-1), (2,1,4,1), (4,1,-2,-1), (4,1,2,1)}
    require(poles.keys() == expected, "unexpected moving products")
    A = poles[(2,1,4,1)] + poles[(4,1,-2,-1)] + poles[(4,1,2,1)]
    B = poles[(2,1,2,-1)]
    A6 = 320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    B6 = -320*y/((y-3)*(y-1)*(y+1)*(y+3))
    reduced = (n-k)*(5*n-k)/((-n-k)*(7*n-k))
    exact_identity(sy.cancel(A/(7*A6)).subs(y,1-k/n) - reduced)
    exact_identity(sy.cancel(B/(7*B6)).subs(y,3-k/n) - reduced)
    exact_identity((3*n-k)*reduced - (3*n-k - 6*n**2/(n+k) + 6*n**2/(7*n-k)))
    # Divide the elementary shift identities by V(a,b,k). All are rational in a,b,k.
    prev = -k/(b-k+1)
    w = a/(a+k)
    w_a = (a+b+1)/(a+k+1)
    w_b = a*(a+b+1)/((a+k)*(b+1-k))
    D_a = w_a-1
    D_b = a/(b+1)
    exact_identity(w_a-w - (D_a - prev*D_a.subs(k,k-1)))
    exact_identity(w_b-w - (D_b - prev*D_b))
    # Antidifference for (3n-k)V(n,6n,k)/n.
    b = 6*n
    g = 3*(b-k)/b - 6*k*(b-k)/(b*(b-1))
    exact_identity(g + k/(b-k+1)*g.subs(k,k-1) - (3*n-k)/n)


def signed_binomial(b, k):
    return (-1)**k*comb(b,k) if 0 <= k <= b else 0


def V(a, b, k):
    return comb(a+b,a)*signed_binomial(b,k)


def W(a, b, k):
    if k < 0 or k > b:
        return Q(0)
    return Q(a*V(a,b,k),a+k)


def W_certificate(n,k,h):
    b = 6*n
    c = W(n+1,b,k)-V(n,b,k)
    for j in range(6):
        c += Q((n+1)*V(n+1,b+j,k),b+j+1)
    return c+sum(W(n+1,b+6,k+i) for i in range(1,h+1))


def F(n,k):
    b = 6*n
    return Q(3*n-k,n)*V(n,b,k)-6*W(n,b,k)+6*W(n,b,b-k)


def polynomial_certificate(n,k):
    b = 6*n
    # The shifted binomial carries the sign (-1)^(k-1).
    return comb(7*n,n)*(3*signed_binomial(b-1,k)+6*signed_binomial(b-2,k-1))


def primitive(n,k,h):
    return (polynomial_certificate(n+1,k+h)-polynomial_certificate(n,k)
            -6*W_certificate(n,k,h)-6*W_certificate(n,6*n-k-1,6-h))


def G(n,s,h):
    return Q(-32,9)*(-1)**n*primitive(n,h*n-s,h)


def reduced_weight(n,s,h):
    return Q(-32,9)*(-1)**n*F(n,h*n-s)


def transformed_moment(n,t):
    m = n-1
    centre = comb(2*m,m)
    H = sum(Q((-1)**r*(2 if r else 1)*comb(2*m,m-r), centre*(t+r)) for r in range(n))
    R = Q(2*(-1)**m*factorial(m)**2*factorial(t-m-1),factorial(t+m))
    return H/R


def pair(n,s,h):
    right = (4*n+s) if h==1 else (2*n-s)
    return transformed_moment(n,2*n+s)*transformed_moment(n,right)


def run(pole_file):
    symbolic_check(pole_file)
    count = 0
    for n in range(2,20):
        for h in (1,3):
            for k in range(-h,6*n+7):
                require(primitive(n,k,h)-primitive(n,k-1,h) == F(n+1,k+h)-F(n,k),
                        f"boundary or sign mismatch for {n=}, {k=}, {h=}")
                count += 1
            lhs = sum((Q(1,2) if s==0 else 1) * (reduced_weight(n,s,h)*pair(n,s,h)
                      + reduced_weight(n+1,s,h)*pair(n+1,s,h)) for s in range(n))
            lhs += reduced_weight(n+1,n,h)*pair(n+1,n,h)
            interior = sum((Q(1,2) if s==0 else 1)*reduced_weight(n+1,s,h)
                           *(pair(n+1,s,h)-pair(n,s,h)) for s in range(n))
            edge = (reduced_weight(n+1,n,h)*pair(n+1,n,h)
                    + G(n,n,h)*pair(n,n,h) - G(n,0,h)*pair(n,0,h)
                    - (G(n,1,h)-G(n,0,h))*pair(n,0,h)/2)
            differences = sum(G(n,s+1,h)*(pair(n,s+1,h)-pair(n,s,h)) for s in range(n))
            require(lhs == interior+edge-differences, "summation-by-parts residual")
    print(f"Two symbolic pole reductions and three rational antidifferences proved; {count} lattice checks and 36 exact endpoint replays passed.")


if __name__ == "__main__":
    import sys
    table = Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("seven-poles.tsv")
    run(table)
