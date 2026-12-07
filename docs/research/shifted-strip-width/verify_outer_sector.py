"""Prove a creative telescoper for the remaining X(4n+s) coefficient over Q(n).

Exact specialization at more integer points than the degree bound of the two
polynomial remainder coefficients is polynomial identity testing without chance.
"""
from math import comb, prod
from pathlib import Path
import csv
import sys

ORDER = 4


def mul(a, b):
    coefficients = [0] * (len(a)+len(b)-1)
    for i, v in enumerate(a):
        for j, w in enumerate(b):
            coefficients[i+j] += v*w
    return coefficients


def linear_factors(factors):
    value = [1]
    for constant, slope in factors:
        value = mul(value, [constant,slope])
    return value


def prefactor_scale(n,j):
    # D(n) times K(n+j)/K(n); D clears all four shift denominators.
    denominator = n*(n-1)*prod(6*n+6*i-1 for i in range(ORDER+1))*prod((n+i)**2 for i in range(1,ORDER+1))
    num = (-1)**j*(n+j)*(n+j-1)*(6*n-1)*prod(6*n+i for i in range(1,6*j+1))
    den = n*(n-1)*(6*n+6*j-1)*prod((n+i)**2 for i in range(1,j+1))
    q,r = divmod(denominator,den)
    if r:
        raise ArithmeticError("uncleared factorial ratio")
    return q*num


def source_columns(n, operator):
    J=ORDER
    columns = []
    for j, pol in enumerate(operator):
        # Divide T(n+j,s) by the common factorial term described in the note.
        factors = [(4*(n+j)+1,2)]
        factors += [(2*n+d,1) for d in range(2*J+2) if d not in (2*j,2*j+1)]
        factors += [(n+j+2+i,1) for i in range(J-j)]
        factors += [(3*n+i,1) for i in range(3*j)]
        factors += [(n+j+i,-1) for i in range(J-j)]
        factors += [(5*n+5*j+1+i,1) for i in range(5*(J-j))]
        coeffs = linear_factors(factors)
        multiplier = prefactor_scale(n,j)*sum(a*n**i for i,a in enumerate(pol))
        columns.append([multiplier*value for value in coeffs])
    return columns


def gosper_image(n, d):
    J = ORDER
    A=linear_factors([(-n-J+1,1),(3*n,1),(2*n,1)])
    B=linear_factors([(5*n+5*J,1),(n+J+1,1),(2*n+2*J+1,1)])
    image = mul(A, [comb(d,i) for i in range(d+1)])
    for i, value in enumerate(B):
        image[d+i] -= value
    if image.pop() != 0:
        raise ArithmeticError("cubic leading terms failed to cancel")
    return image


def prove_at(n, operator, certificate=False):
    initial_degree = 1+9*ORDER
    columns = source_columns(n, operator)
    remainder = [0]*(initial_degree+1)
    for column in columns:
        for i, value in enumerate(column):
            remainder[i] += value
    if certificate:
        from fractions import Fraction
        solution = [Fraction(0)]*(initial_degree-1)
    for d in range(initial_degree-2,-1,-1):
        image = gosper_image(n,d)
        leading=image[-1]
        if leading==0:
            raise ArithmeticError("specialization on a leading-coefficient singularity")
        pivot=remainder.pop()
        if certificate:
            solution[d] = Fraction(pivot,leading)
            remainder = [a-solution[d]*b for a,b in zip(remainder,image[:-1],strict=True)]
        else:
            remainder = [a*leading-pivot*b for a,b in zip(remainder,image[:-1],strict=True)]
    if certificate:
        if any(remainder):
            raise ArithmeticError("certificate requested for a nonzero remainder")
        return solution, columns
    return remainder


def check_normalization():
    # Use the previously derived G_n(s+1) and the one-step H/R difference.
    # Their sign (-1)^(n-1+s) cancels with that of the displayed T(n,s).
    from sympy import Rational, cancel, combsimp, factorial, symbols

    n, s = symbols("n s", integer=True)
    u, k, m = 2*n+s, n-s, n-1
    g = -Rational(32,9)/n*(3*n-k)*factorial(6*n)/(factorial(k)*factorial(6*n-k))
    Gplus = g*k*(6*n+1-2*k)/(2*(6*n-1)*(3*n-k))
    abs_R = 2*factorial(m)**2*factorial(u-m-1)/factorial(u+m)
    delta_X = m/(u*(u+1)*(u-m)*abs_R)
    K = Rational(8,9)*n*(n-1)*factorial(6*n)/((6*n-1)*factorial(n)**2)
    T = K*factorial(3*n+s-1)*(4*n+2*s+1)/(
        factorial(n-s-1)*factorial(n+s+1)*factorial(5*n+s)*(2*n+s)*(2*n+s+1))
    if cancel(combsimp(-Gplus*delta_X/T)-1) != 0:
        raise ArithmeticError("normalized moving-H coefficient differs from the source")


def read_operator(file):
    with file.open() as rows:
        records = [(int(row["lag"]),list(map(int,row["coefficients_constant_first"].split(","))))
                  for row in csv.DictReader(rows,delimiter="\t") if row["rows"]=="6"]
    records.sort()
    if [j for j,_ in records]!=list(range(ORDER+1)):
        raise ValueError("expected the five shifts of the six-row operator")
    return [p for j,p in records]


def prove(file):
    check_normalization()
    coeffs = read_operator(file)
    op_degree=max(len(p)-1 for p in coeffs)
    # Before pseudo-division, total degree <= deg(D) + 4j + (1+9J-4j) + deg(L).
    # Each elimination multiplies by a coefficient of A or B, of n-degree <=3.
    common_degree = 2+(ORDER+1)+2*ORDER
    initial_degree_s=1+9*ORDER
    bound = common_degree + initial_degree_s + op_degree + 3*(initial_degree_s-1)
    for n in range(100,101+bound):
        if any(prove_at(n,coeffs)):
            raise AssertionError(f"Gosper residual at n={n}")
    changed = [row[:] for row in coeffs]
    changed[0][0] += 1
    if not any(prove_at(100,changed)):
        raise AssertionError("changed constant coefficient escaped the negative control")
    print(f"Proved outer moving-H sector telescoper for the complete order-{ORDER} operator:"
          f" {bound+1} exact evaluations for remainder degree <= {bound}.")


if __name__=="__main__":
    prove(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("operators.tsv"))
