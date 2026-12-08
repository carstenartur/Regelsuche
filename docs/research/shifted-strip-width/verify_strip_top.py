"""Recompute all coarsest source coefficients by closed formulas and signed reduction."""
from fractions import Fraction
from math import factorial, prod
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from strip_source_projection import project


def top(height, q):
    rising = lambda x, k: prod(x+i for i in range(k))
    if height % 2:
        return {(height,):factorial(height)*2**(height-1)/rising(height*(q+1),height+1)}
    m = height
    scale = factorial(m)*2**(m-2)/(m*(q+2)*(m*(q+2)-1))
    result = {}
    for a in range(1,m//2+1,2):
        b = m-a
        weight = (1/(a*(q+2)) if a == b else
                  (m-(a-b)**2*(q+2))/(a*b*(q+2)))
        result[a,b] = scale*weight/(rising(a*(q+1),a)*rising(b*(q+1),b))
    return result


def check():
    count = 0
    for m in range(1,17):
        for q in map(Fraction,(0,1,3,7)):
            expect = top(m,q)
            actual = project(m,q)
            for key, value in expect.items():
                if actual.get(key,0) != value:
                    raise ArithmeticError(f"source multiplicity mismatch at {m}, {q}, {key}")
                count += 1
    print(f"All {count} coarsest coefficients agree, including equal parts and vanishing special values.")


if __name__ == "__main__":
    check()
