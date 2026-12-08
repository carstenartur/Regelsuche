"""Enumerate pooled row orders for Kendall's tau of the second and last ranks."""
from fractions import Fraction
from itertools import combinations
from math import comb


def kendall_second_last(n):
    count = 0
    positions = set(range(2*n))
    for first in combinations(range(2*n), n):
        second = sorted(positions.difference(first))
        concordant = (first[1] < second[1]) == (first[-1] < second[-1])
        count += 1 if concordant else -1
    return Fraction(count, comb(2*n, n))


if __name__ == "__main__":
    for n in range(3, 11):
        prediction = Fraction(3*(n-1), (2*n-3)*(2*n-1))
        if kendall_second_last(n) != prediction:
            raise ArithmeticError(f"pooled rank order mismatch at sample size {n}")
    print("All eight second/last Kendall coefficients agree with exact pooled-word counts.")
