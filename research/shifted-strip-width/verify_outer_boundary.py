"""Evaluate the entire outer component after applying the frozen operator by fixed moments."""
from fractions import Fraction as Q
from functools import cache
from math import comb, factorial, prod
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from verify_outer_sector import ORDER, prove_at, read_operator


def polynomial(coefficients, s):
    value = 0
    for c in reversed(coefficients):
        value = value*s+c
    return value


def rising(start, count):
    return prod(range(start,start+count))


def prefactor(n):
    return Q(8*(-1)**(n-1)*n*(n-1)*factorial(6*n),9*(6*n-1)*factorial(n)**2)


def R(m, t):
    return Q(2*(-1)**m*factorial(m)**2*factorial(t-m-1),factorial(t+m))


@cache
def H(m, t):
    weights = [1] + [Q(2*(-1)**s*comb(2*m,m-s),comb(2*m,m)) for s in range(1,m+1)]
    return sum(Q(w,t+s) for s,w in enumerate(weights))


def direct_outer(n):
    total = 0
    for s in range(n):
        T = Q((-1)**s*factorial(3*n+s-1)*(4*n+2*s+1),
              factorial(n-s-1)*factorial(n+s+1)*factorial(5*n+s)*(2*n+s)*(2*n+s+1))
        total += T*H(n-1,4*n+s)/R(n-1,4*n+s)
    return prefactor(n)*total


def x_steps(m, t):
    # R(m,t)*(X(m+j,t+4j)-X(m,t)) for all j, with rho = R(current)/R(initial).
    increments = [Q(0)]
    rho = Q(1)
    value = Q(0)
    for _ in range(ORDER):
        value -= 1/((m+1)*(2*m+1)*rho)
        rho *= Q(-(m+1)**2,t*t-(m+1)**2)
        m += 1
        for _ in range(4):
            value += Q(m,t*(t+1)*(t-m))/rho
            rho *= Q(t-m,t+m+1)
            t += 1
        increments.append(value)
    return increments


def fixed_moment(n, k, offset):
    """H_(n+3)(kn+offset) as constant + coefficient*H_(n-1)(kn)."""
    m, M = n-1,n+ORDER-1
    t = k*n
    if k == 1:
        t = M+1
        constant, coefficient = Q(1,t*(2*M+1)), Q(0)
    else:
        constant, coefficient = Q(0), Q(1)
        for j in range(m,M):
            den = t*t-(j+1)**2
            factor = Q(-(j+1)**2,den)
            constant = factor*constant+Q(j+1,(2*j+1)*den)
            coefficient *= factor
    for t in range(t,k*n+offset):
        factor = Q(t-M,M+t+1)
        constant = factor*constant+Q(M,t*(t+1)*(M+t+1))
        coefficient *= factor
    return constant, coefficient


def fixed_outer(n, operator):
    J=ORDER
    m, M = n-1,n+J-1
    if n < 17:
        raise ValueError("use n>=17 for the distinct-pole formula")
    Z, columns = prove_at(n,operator,certificate=True)
    D = n*(n-1)*prod(6*n+6*i-1 for i in range(J+1))*rising(n+1,J)**2
    base_scale = prefactor(n)/(2*(-1)**m*factorial(M)**2*factorial(m)**2)

    def rational(s):
        t=4*n+s
        inner = sum(polynomial(P,s)*dx for P,dx in zip(columns,x_steps(m,t),strict=True))
        a = (s-n-J+1)*(s+3*n)*(s+2*n)
        inner -= a*polynomial(Z,s+1)*Q(m,t*(t+1)*(t-m))
        den = (3*n+s)*(n+J+s)*(n+J+s+1)*rising(5*n+s,5*J+1)*rising(2*n+s,2*J+2)
        return inner/den

    offsets = [(1,[J,J+1]), (2,range(2*J+2)), (3,range(3*J+1)),
               (4,range(4*J+1)), (5,range(5*J+1))]
    knots = [(k,d) for k,values in offsets for d in values]
    poles = [k*n+d for k,d in knots]
    if len(set(poles)) != len(poles):
        raise ArithmeticError("overlapping affine pole intervals")
    # Interpolate numerator of Q(s) after multiplying by all possible poles.
    # It has degree at most 1+len(poles), including a possible affine part.
    column = [rational(s)*prod(s+a for a in poles) for s in range(len(poles)+2)]
    newton = []
    while column:
        newton.append(column[0])
        column = [y-x for x,y in zip(column,column[1:])]
    linear_part = newton[-1]/factorial(len(newton)-1)
    residues={}
    for a in poles:
        numerator=sum(v*(-1)**i*comb(a+i-1,i) for i,v in enumerate(newton))
        residues[a]=numerator/prod(b-a for b in poles if b!=a)
    # Include the half-weight at zero and the first polynomial moment.
    reduced = [Q(0)]*6
    reduced[0] = (rational(0)-linear_part*Q(M,2*M-1))/2
    for k,d in knots:
        residue = residues[k*n+d]
        if residue:
            constant, coefficient = fixed_moment(n,k,d)
            reduced[0] += residue*constant/2
            reduced[k] += residue*coefficient/2
    # The lower term -C(n,0)*X_m(4n) has the same factorial prefactor.
    B0 = (5*n+5*J)*(n+J+1)*(2*n+2*J+1)
    den0 = 3*n*(n+J)*(n+J+1)*rising(5*n,5*J+1)*rising(2*n,2*J+2)
    reduced[4] -= Q(B0,den0)*Z[0]
    value = reduced[0]+sum(reduced[k]*H(m,k*n) for k in range(2,6))
    return base_scale*value/D, sum(bool(q) for q in residues.values()), reduced



def check(n,operator):
    actual, active, reduced = fixed_outer(n,operator)
    direct = sum(polynomial(p,n)*direct_outer(n+j) for j,p in enumerate(operator))
    if actual != direct or direct == 0:
        raise AssertionError(f"incorrect outer boundary or moment residual at n={n}")
    print(f"n={n}: complete nonzero outer residual equals its fixed-moment formula ({active} active simple poles; base indices {[k for k,v in enumerate(reduced) if v]}).")


if __name__=="__main__":
    operator=read_operator(Path(__file__).with_name("operators.tsv"))
    for width in map(int,sys.argv[1:] or [17,23,51]):
        check(width,operator)
