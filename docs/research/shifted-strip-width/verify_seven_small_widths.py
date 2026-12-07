"""Verify every initial seven/six bridge window by direct integer Pfaffian sums."""
import argparse
import csv
from hashlib import sha256
from math import comb, factorial, lcm, prod
from pathlib import Path
import re
import sys


def exact(a, b):
    q, remainder = divmod(a, b)
    if remainder:
        raise ArithmeticError("nonintegral scaled moment or count")
    return q


def horner(coeffs, x):
    result = 0
    for v in reversed(coeffs):
        result = result*x + v
    return result


def read_tables(root):
    study = root / "docs/research/shifted-strip-width"
    def table(name):
        with (study / name).open(encoding="utf-8", newline="") as stream:
            return list(csv.DictReader(stream, delimiter="\t"))
    def numbers(value):
        return tuple(map(int, value.split(",")))
    java = root / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java"
    rows = [numbers(s) for s in re.findall(r"new Pole\(([ ,0-9-]+)\)", java.read_text(encoding="utf-8"))]
    six = [(a,b,c,d,tuple(coeff)) for a,b,c,d,*coeff in rows]
    seven = [(int(r["a"]),int(r["b"]),int(r["c"]),int(r["d"]),numbers(r["numerator_constant_first"]))
             for r in table("seven-poles.tsv")]
    if len(six) != 15 or len(seven) != 32:
        raise ArithmeticError("expected 15 and 32 Pfaffian pole terms")
    bridge = table("seven-from-six.tsv")
    if [r["coefficient"] for r in bridge] != ["D","P0","P1","P2","P3"]:
        raise ArithmeticError("unexpected bridge coefficient order")
    op = table("seven-operator.tsv")
    if [int(r["lag"]) for r in op] != list(range(6)):
        raise ArithmeticError("unexpected seven-row operator")
    return six,seven,[numbers(r["coefficients_constant_first"]) for r in bridge], [numbers(r["coefficients_constant_first"]) for r in op]


def source(rows, n, terms):
    if n == 1:
        return 1
    # Multiply H(t) by centre*L, making the entire positive and negative moment tables integral.
    m = n-1
    centre = comb(2*m,m)
    L = lcm(*range(1,rows*n+1))
    weights = [centre] + [2*(-1)**r*comb(2*m,m-r) for r in range(1,n)]
    scale = centre*L
    rhs = m*scale
    H = {n: exact(scale,n*(2*n-1)), -n: -sum(w*exact(L,n-r) for r,w in enumerate(weights))}
    for t in range(n, (rows-1)*n):
        H[t+1] = exact(exact(rhs,t*(t+1))+(t-m)*H[t], m+t+1)
    for t in range(-n-1,-(rows-3)*n-1,-1):
        H[t] = exact(exact(rhs,t*(t+1))-(m+t+1)*H[t+1],m-t)
    shifts = (-3,-1,1,3,5) if rows == 6 else (-4,-3,-2,-1,1,2,3,4,5,6)
    den = [prod(s+j*n for j in shifts) for s in range(n)]
    common = lcm(*den)
    powers = [n**(len(shifts)-j) for j in range(len(shifts)+1)]
    scaled = [(a,b,c,d,[v*powers[j] for j,v in enumerate(cs)]) for a,b,c,d,cs in terms]
    total = 0
    for s, weight in enumerate(weights):
        term = sum(horner(cs,s)*H[a*n+b*s]*H[c*n+d*s] for a,b,c,d,cs in scaled)
        total += weight*exact(common,den[s])*term
    return exact(factorial(rows*n)*n*n*total,
                 factorial(rows)*factorial(n)**rows*centre*scale*scale*common)


def check(root, through):
    six, seven, bridge, operator = read_tables(root)
    a = [0] + [source(6,n,six) for n in range(1,through+4)]
    b = [0] + [source(7,n,seven) for n in range(1,through+6)]
    digest = sha256()
    for n in range(1,through+1):
        D, *P = [horner(row,n) for row in bridge]
        if D*(b[n+1]+b[n]) != comb(7*n,n)*sum(c*a[n+j] for j,c in enumerate(P)):
            raise ArithmeticError(f"source bridge fails at {n}")
        if sum(horner(row,n)*b[n+j] for j,row in enumerate(operator)):
            raise ArithmeticError(f"source recurrence fails at {n}")
        digest.update(f"{n},{a[n]},{b[n]}\n".encode("ascii"))
    # These are mutated residuals at the first positive width.
    n = 1
    bad_bridge = [horner(row, n) for row in bridge]
    bad_bridge[1] += 1
    if bad_bridge[0]*(b[2]+b[1]) == comb(7,1)*sum(c*a[n+j] for j,c in enumerate(bad_bridge[1:])):
        raise ArithmeticError("unit change in bridge P0 went undetected")
    bad_op = [horner(row, n) for row in operator]
    bad_op[0] += 1
    if sum(c*b[n+j] for j,c in enumerate(bad_op)) == 0:
        raise ArithmeticError("unit change in operator p0 went undetected")
    print(f"Verified both identities at every start width 1..{through}, from two direct integer sums.")
    print(f"Six-row widths 1..{through+3}, seven-row widths 1..{through+5}.")
    print(f"SHA256 of n,a6(n),a7(n) with LF through {through}: {digest.hexdigest()}")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("through", type=int, nargs="?", default=256, help="inclusive positive final start width")
    cli.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[3])
    args = cli.parse_args()
    if args.through < 1:
        cli.error("the inclusive final start width must be positive")
    if hasattr(sys, "set_int_max_str_digits"):
        # The digest explicitly uses decimals, including for large optional cutoffs.
        sys.set_int_max_str_digits(0)
    check(args.root,args.through)
