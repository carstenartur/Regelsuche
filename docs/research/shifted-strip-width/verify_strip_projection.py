"""Check the signed matching and the resulting counts independently from a recurrence."""
import sys
from collections import Counter
from functools import cache
from itertools import product
from math import factorial, prod
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from fence_stokes import direct_integral
from strip_source_projection import matching_expansion, project


def pairings(items):
    if not items:
        yield (), 1
        return
    first, *others = items
    for j, partner in enumerate(others):
        for rest, sign in pairings(others[:j] + others[j+1:]):
            yield ((first, partner),) + rest, (-1)**j * sign


def signed_inventory(m):
    """Enumerate both complete labelled Pfaffians without fixing the first matching."""
    result = Counter()
    matchings = list(pairings(tuple(range(m + m % 2))))
    for (xs, eps_x), (ys, eps_y) in product(matchings, repeat=2):
        mates = [{i:j for a,b in pairs for i,j in ((a,b),(b,a))} for pairs in (ys,xs)]
        sign = eps_x * eps_y
        path, cycles, seen = 0, [], set()
        starts = ([mates[1][m]] if m%2 else []) + list(range(m))
        for first in starts:
            if first in seen:
                continue
            current = first
            length = 0
            while current not in seen:
                seen.add(current)
                other = mates[length%2][current]
                length += 1
                if other == m:
                    path = length
                    break
                sign *= 1 if current < other else -1
                current = other
            else:
                cycles.append(length)
        result[path, tuple(sorted(cycles))] += sign
    return dict(result)


def tableau_count(rows, width):
    """Count linear extensions directly by the row-length vector of an order ideal."""
    @cache
    def visit(used):
        if used[-1] == width:
            return 1
        total = 0
        for row, took in enumerate(used):
            if took < width and (row == 0 or used[row-1] >= min(width, took+2)):
                total += visit(used[:row] + (took+1,) + used[row+1:])
        return total
    return visit((0,) * rows)


def replay():
    for m in range(1, 9):
        if signed_inventory(m) != matching_expansion(m):
            raise ArithmeticError(f"signed multiplicities at height {m}")
    comparisons = 0
    for m in range(1, 11):
        for n in range(2, 9):
            q = n-2
            integral = sum(weight * prod(direct_integral((q,)*k) for k in partition)
                           for partition, weight in project(m,q).items())
            actual = integral * factorial(m*n) / (factorial(m) * factorial(q)**m)
            if actual != tableau_count(m,n):
                raise ArithmeticError(f"source count mismatch at height {m}, width {n}")
            comparisons += 1
    print(f"Eight labelled matching expansions and {comparisons} exact tableau counts passed.")


if __name__ == "__main__":
    replay()
