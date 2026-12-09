"""Cross-check the maximum/minimum formulas against the full half-chamber projection."""
from math import factorial, prod
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from ordinary_chambers import source
from ratpoly import Rat,x


def rising(base, count):
    return prod(base+i for i in range(count))


def coefficients(m, q):
    if m % 2:
        return {(m,): factorial(m)*2**(m-1)/rising(m*(q+1),m+1)}
    result = {}
    for a in range(1, m//2+1, 2):
        b = m-a
        prefactor = factorial(m)*2**(m-2)/(m*(q+2)*(m*(q+2)-1))
        prefactor /= rising(a*(q+1),a)*rising(b*(q+1),b)
        if a == b:
            result[a,b] = prefactor/(a*(q+2))
        else:
            result[a,b] = prefactor*(m-(a-b)**2*(q+2))/(a*b*(q+2))
    return result


def check():
    for m in range(2, 10):
        row = source(m)
        length = 1 if m % 2 else 2
        coarse = {p:c for p,c in row.items() if len(p)==length}
        if coarse != coefficients(m,Rat(x)):
            raise ArithmeticError(f"source and extremum formulas disagree at height {m}")
    if coefficients(12, Rat(1))[5,7]:
        raise ArithmeticError("expected the (5,7) coefficient to vanish specifically at q=1")
    print("All coarsest source coefficients at heights 2 through 9 agree in Q(q).")


if __name__ == "__main__":
    check()
