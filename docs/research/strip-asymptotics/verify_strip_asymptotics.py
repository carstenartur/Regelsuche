"""Finite asymptotic expansion for fixed-height strip counts, with exact arithmetic."""
import argparse
import csv
import hashlib
from fractions import Fraction
from functools import lru_cache
from itertools import combinations
from math import comb, factorial, prod
from pathlib import Path


def require(condition, message):
    if not condition:
        raise ArithmeticError(message)


def multiply(left, right, degree):
    """Multiply ascending Taylor coefficients and retain degrees through degree."""
    out = [0] * (degree + 1)
    for i, a in enumerate(left):
        for j, b in enumerate(right[:degree + 1 - i]):
            out[i + j] += a * b
    return out


def divide_linear(series, a, b):
    """Divide by a-b*t as a truncated Taylor series."""
    out = []
    previous = 0
    for value in series:
        previous = Fraction(value + b * previous, a)
        out.append(previous)
    return out


def binomial_minor(lower, upper):
    """Positive minor of the Pascal matrix, computed by fraction-free elimination."""
    matrix = [[comb(j, i) if i <= j else 0 for j in upper] for i in lower]
    size = len(upper)
    previous = 1
    for k in range(size - 1):
        pivot = matrix[k][k]
        require(pivot != 0, "zero pivot in a supported Pascal minor")
        for i in range(k + 1, size):
            for j in range(k + 1, size):
                numerator = matrix[i][j] * pivot - matrix[k][j] * matrix[i][k]
                value, remainder = divmod(numerator, previous)
                require(remainder == 0, "inexact Bareiss division")
                matrix[i][j] = value
        previous = pivot
    return matrix[-1][-1]


@lru_cache(maxsize=None)
def chamber(indices, degree):
    """Ordered moments J_h, excluding the common leading power t^(m+M)."""
    pairs = list(combinations(indices, 2))
    ans = [prod(j - i for i, j in pairs)] + [0] * degree
    for i in indices:
        ans = divide_linear(ans, 1, 1 + i)
    for i, j in pairs:
        ans = divide_linear(ans, 2, 2 + i + j)
    return ans


def subindices(upper):
    """Strictly increasing h with h_i <= k_i."""
    def extend(chosen):
        if len(chosen) == len(upper):
            yield tuple(chosen)
            return
        start = chosen[-1] + 1 if chosen else 0
        for index in range(start, upper[len(chosen)] + 1):
            yield from extend(chosen + [index])
    return extend([])


def moment(indices, degree):
    """Ordered moments I_k from the binomial basis change in (2)."""
    out = [0] * (degree + 1)
    for lower in subindices(indices):
        weight = (-1) ** (sum(indices) - sum(lower)) * binomial_minor(lower, indices)
        for i, value in enumerate(chamber(lower, degree)):
            out[i] += weight * value
    return out


def index_sets(height, degree):
    """Increasing index sets with excess over 0, ..., m-1 at most degree."""
    def extend(previous, budget, increments):
        if len(increments) == height:
            yield tuple(i + shift for i, shift in enumerate(increments))
            return
        largest = budget // (height - len(increments))
        for shift in range(previous, largest + 1):
            yield from extend(shift, budget - shift, increments + [shift])
    return extend(0, degree, [])


def stirling_ratio(height, degree):
    """Series of (mn)!/(n!)^m after division by its leading term."""
    bernoulli = [Fraction(1)]
    for k in range(1, degree + 2):
        bernoulli.append(-sum(comb(k + 1, i) * b for i, b in enumerate(bernoulli))
                         / Fraction(k + 1))
    logarithm = [0] * (degree + 1)
    for k in range(1, degree + 1, 2):
        logarithm[k] = (bernoulli[k + 1] * (Fraction(1, height) ** k - height)
                        / (k * (k + 1)))
    out = [Fraction(1)]
    for j in range(1, degree + 1):
        out.append(sum(i * logarithm[i] * out[j-i] for i in range(1, j + 1)) / j)
    return out


def source(height, degree):
    minimum = height * (height - 1) // 2
    total = [Fraction(0)] * (degree + 1)
    for indices in index_sets(height, degree):
        excess = sum(indices) - minimum
        expansion = moment(indices, degree)
        require(not any(expansion[:excess]), f"unexpected moment order at {indices}")
        remaining = degree - excess
        term = multiply(expansion[excess:], expansion[excess:], remaining)
        for k in indices:
            for h in range(2, k + 2):
                term = multiply(term, [1, -h], remaining)
        scale = Fraction((-1) ** excess, prod(factorial(i) for i in indices))
        for i, value in enumerate(term):
            total[i + excess] += scale * value
    for _ in range(height):
        total = multiply(total, [1, -1], degree)
    leading = Fraction(prod(factorial(i) for i in range(height)), 4 ** minimum)
    require(total[0] == leading, "incorrect determinant normalization")
    return multiply([v / leading for v in total], stirling_ratio(height, degree), degree)


def binomial(exponent, k):
    return prod(exponent - i for i in range(k)) / Fraction(factorial(k))


def residual(operator, base, exponent, corrections):
    """Coefficients of the formal operator residual, one past the input depth."""
    degree = max(len(poly) - 1 for poly in operator)
    out = [Fraction(0)] * (len(corrections) + 1)
    for shift, poly in enumerate(operator):
        for i, weight in enumerate(poly):
            loss = degree - i
            for r, value in enumerate(corrections):
                for power in range(len(out) - loss - r):
                    out[loss + r + power] += (weight * base ** shift * value
                                              * binomial(exponent - r, power) * shift ** power)
    return out


def seven_rows(path, corrections):
    expected_sha = "65b102ce1e65acba51e533d4785555f8072f0c8b776a28192cb70786e43347c5"
    require(hashlib.sha256(path.read_bytes()).hexdigest() == expected_sha, "operator hash mismatch")
    with path.open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    require([int(row["lag"]) for row in rows] == list(range(6)), "incorrect lag ordering")
    operator = [list(map(int, row["coefficients_constant_first"].split(","))) for row in rows]
    require(all(len(row) == 95 for row in operator), "incorrect polynomial length")
    require(not any(residual(operator, 7 ** 7, -24, corrections)), "formal source/target mismatch")
    operator[0][-1] += 1
    require(residual(operator, 7 ** 7, -24, corrections)[0] == 1, "damaged operator accepted")
    print("Seven-row frozen operator: twelve zero residuals and mutation rejected")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--seven-operator", type=Path, help="Pinned optional seven-row operator TSV")
    args = parser.parse_args()
    for height in range(2, 11):
        first = Fraction((height**2 - 1)**2, 12 * height)
        second = Fraction((height**2 - 1) * (height**6 + 3 * height**2 - 1), 288 * height**2)
        require(source(height, 2) == [1, first, second], f"closed formula at height {height}")
    # For two rows g_n = Catalan(n-1) has exact ratio (4n-2)/(n+1).
    catalan = source(2, 10)
    require(not any(residual([[2, -4], [1, 1]], 4, Fraction(-3, 2), catalan)), "Catalan control")
    print("Leading and two correction coefficients: heights 2..10; Catalan through degree 10")
    coefficients = source(7, 10)
    for power, value in enumerate(coefficients):
        print(f"c[{power}] = {value}")
    if args.seven_operator:
        seven_rows(args.seven_operator, coefficients)


if __name__ == "__main__":
    main()
