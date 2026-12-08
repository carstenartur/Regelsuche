"""Certify a telescoper for the X(2n) X(2n+s) component of (E+1)a_7.

The degree argument in seven-fixed-moment.md upgrades the finite polynomial
checks to a rational identity over Q(n). Requires python-flint and SymPy.
"""
import csv
from fractions import Fraction
from math import comb, factorial, prod
from pathlib import Path

from flint import fmpq_poly
from sympy import cancel, symbols


def read_c2():
    y = symbols("y")
    common = prod(y + j for j in (-4, -3, -2, -1, 1, 2, 3, 4, 5, 6))
    numerator = 0
    with Path(__file__).with_name("seven-poles.tsv").open(encoding="utf-8") as handle:
        reader = csv.DictReader(handle, delimiter="\t")
        for row in reader:
            args = tuple(map(int, (row["a"], row["b"], row["c"], row["d"])))
            if args in ((2, 0, 2, 1), (2, 1, 2, 0)):
                numerator += sum(int(c)*y**j for j, c in enumerate(row["numerator_constant_first"].split(",")))
    expected = 1680*y*(y+2) / ((y-4)*(y-1)*(y+3)*(y+6))
    if cancel(numerator/common - expected) != 0:
        raise ArithmeticError("the fixed moment coefficient differs from the Pfaffian table")


def primitive(n, *, perturb=False):
    """Fraction-free elimination in Q[s] at one specialization; return the residual."""
    s = fmpq_poly([0, 1])
    a = (s-n-1)*(s-4*n-4)*(s+6*n)
    b = (s+3*n+3)*(s-4*n)*(s+6*n+6)
    common = prod(s-4*n-i for i in range(5))*prod(s+6*n+i for i in range(7))
    ratio_den = (n+1)**2 * prod(3*n+i for i in range(3))
    ratio_num = n*n * prod(7*n+i for i in range(1,8))
    p0 = ((s+n)*s*(s+2*n)*(n+1-s) * prod(3*n+s+i for i in range(1,4))
          * (common // ((s-4*n)*(s+6*n))))
    p1 = (s+n+1)*s*(s+2*n+2) * (common // ((s-4*n-4)*(s+6*n+6)))
    residual = ratio_den*p0 + ratio_num*p1 + int(perturb)
    for degree in reversed(range(16)):
        image = a*(s+1)**degree - b*s**degree
        if image.degree() != degree + 2 or image[degree+2] != degree-4*n-14:
            raise ArithmeticError("leading-degree prediction failed")
        residual = image[degree+2]*residual - residual[degree+2]*image
    return residual


def direct(n, s):
    m = n-1
    y = Fraction(s, n)
    leading = Fraction(factorial(7*n)*n*n, factorial(7)*factorial(n)**7)
    weight = Fraction(2*(-1)**s*comb(2*m,m-s), comb(2*m,m))
    def bilateral(t):
        return Fraction(2*(-1)**m*factorial(m)**2*factorial(t-n), factorial(t+n-1))
    c2 = 1680*y*(y+2) / ((y-4)*(y-1)*(y+3)*(y+6))
    return leading*weight*c2*bilateral(2*n)*bilateral(2*n+s)


def source_coefficient(n, s):
    k = Fraction(-8*factorial(7*n), 3*n*n*factorial(3*n-1))
    return k * Fraction((-1)**s*(s+n)*s*(s+2*n),
                        (s-4*n)*(s+6*n)*factorial(n-s)*factorial(3*n+s))


def run():
    read_c2()
    for n in range(2, 12):
        if any(direct(n, s) != source_coefficient(n, s) for s in range(n)):
            raise ArithmeticError(f"source normalization failed at width {n}")
    for n in range(20, 90):
        if primitive(n):
            raise ArithmeticError(f"nonzero remainder at width {n}")
    if not primitive(20, perturb=True):
        raise ArithmeticError("a change in the constant term escaped detection")
    print("Both residual coefficients vanish identically by degree <=69 and 70 exact specializations.")
    print("The highest fixed-times-moving moment coefficient is a difference for every n >= 2.")


if __name__ == "__main__":
    run()
