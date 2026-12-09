"""Cross-check every three-part Stokes coefficient of the selected odd lengths."""
from fractions import Fraction
from itertools import permutations
from math import prod
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from fence_independence import atom, partitions


def rate(k):
    return Fraction((-1)**((k-1)//2), k**k)


def cover_limit(parts):
    k = sum(parts)
    weight = sum(Fraction(1, (a+b)*(b+c)) for a,b,c in set(permutations(parts)))
    return (prod(rate(t) for t in parts) - rate(k)) * weight


def check(maximum_length):
    count = 0
    for k in range(3, maximum_length + 1, 2):
        computed = atom(k)
        for parts in partitions(k):
            if len(parts) != 3:
                continue
            value = computed[parts]
            if value.numer.degree() + 2 != value.denom.degree():
                raise ArithmeticError(f"wrong order at infinity for {parts}")
            leading = value.numer.LC / value.denom.LC
            if Fraction(int(leading.numerator),int(leading.denominator)) != cover_limit(parts):
                raise ArithmeticError(f"leading triple coefficient differs for {parts}")
            count += 1
    print(f"All {count} three-part transitions up to length {maximum_length} match the closed formula.")


if __name__ == "__main__":
    check(int(sys.argv[1]) if len(sys.argv)>1 else 9)
