"""Independent exact rank-event counts and minimal-order source witnesses."""

from fractions import Fraction
from functools import cache
from itertools import product
from math import factorial, prod
from pathlib import Path
import sys

# Isolated Python deliberately omits the script directory; admit only this
# checked source directory, without depending on PYTHONPATH or the caller's cwd.
sys.path.insert(0, str(Path(__file__).resolve().parent))

from fence_stokes import direct_integral
from strip_source_projection import project
from weighted_rank_projection import project_rank, refinement_closure


def rank_event_count(height, size, lower_rank, upper_distance):
    """Count pooled words for one fixed row order on the specified rank window.

    This is an order-ideal recursion, independent of all integral/projector code.
    The event probability is height! times this count divided by the number
    of equally likely multiset words.
    """
    upper_rank = size-upper_distance+1
    if lower_rank >= upper_rank:
        raise ValueError("a nonempty interval of ranks is required")

    @cache
    def count(state):
        if all(value == size for value in state):
            return 1
        result = 0
        for row, value in enumerate(state):
            if value == size:
                continue
            following = value+1
            if (row and lower_rank <= following < upper_rank
                    and state[row-1] < following+1):
                continue
            next_state = state[:row] + (following,) + state[row+1:]
            result += count(next_state)
        return result

    return count((0,)*height)


def from_projection(height, lower_rank, upper_distance, q, coefficients=None):
    if coefficients is None:
        coefficients = project_rank(height, lower_rank, upper_distance, q)
    size = q+lower_rank+upper_distance
    normalizer = Fraction(factorial(size), factorial(lower_rank-1)
                          * factorial(q) * factorial(upper_distance-1))
    integral = sum(value * prod(direct_integral((q,)*part) for part in parts)
                   for parts, value in coefficients.items())
    return normalizer**height * integral


def from_event(height, lower_rank, upper_distance, q):
    size = q+lower_rank+upper_distance
    count = rank_event_count(height, size, lower_rank, upper_distance)
    return Fraction(factorial(height)*count*factorial(size)**height,
                    factorial(height*size))


def minimality_witness(height, lower_rank, upper_distance, max_q=2):
    """Nonzero regular evaluation of every coarsest source coefficient.

    A witness proves that the coefficient is a nonzero rational FUNCTION;
    this is not a rank inferred from a finite sample of the counted sequence.
    """
    coarse = ([(height,)] if height % 2 else
              [(a, height-a) for a in range(1, height//2+1, 2)])
    pending = set(coarse)
    witnesses = {}
    for q in range(max_q+1):
        coefficients = project_rank(height, lower_rank, upper_distance, q)
        for parts in list(pending):
            value = coefficients.get(parts, Fraction(0))
            if value:
                witnesses[parts] = (q, value)
                pending.remove(parts)
        if not pending:
            return witnesses
    raise ArithmeticError(f"missing coarse source witnesses: {sorted(pending)}")


def verify():
    ordinary = 0
    for height, q in product(range(1,7), range(3)):
        actual = project_rank(height, 1, 1, q)
        if actual != project(height, q):
            raise ArithmeticError("the unweighted source changed")
        ordinary += 1

    cases = 0
    negatives = 0
    for height in range(1,5):
        for lower_rank, upper_distance in ((1,1),(2,1),(1,2),(2,2),(3,1),(1,3)):
            for q in range(3):
                coefficients = project_rank(height, lower_rank, upper_distance, q)
                exact = from_projection(height, lower_rank, upper_distance, q, coefficients)
                independent = from_event(height, lower_rank, upper_distance, q)
                if exact != independent:
                    raise ArithmeticError((height,lower_rank,upper_distance,q,
                                           exact,independent,coefficients))
                reflected = project_rank(height, upper_distance, lower_rank, q)
                if coefficients != reflected:
                    raise ArithmeticError("reflection changes the unique basis coefficients")
                altered = dict(coefficients)
                key = (1,)*height
                altered[key] = altered.get(key,Fraction(0)) + 1
                if from_projection(height, lower_rank, upper_distance, q, altered) == independent:
                    raise ArithmeticError("a unit coefficient mutation escaped the independent check")
                cases += 1
                negatives += 1
    print(f"{ordinary} unweighted projections agree with the original projector.")
    print(f"{cases} weighted rank integrals agree with independent order-ideal counts.")
    print(f"{cases} reflected source vectors agree exactly; {negatives} altered vectors rejected.")

    # These are finite certificates for statements about ALL sample sizes.
    for lower_rank, upper_distance in ((2,1),(2,2),(3,1)):
        for height in range(2,7):
            witnesses = minimality_witness(height,lower_rank,upper_distance)
            order = len(refinement_closure(witnesses))
            values = "; ".join(f"{','.join(map(str,p))}@{q}:{value}"
                               for p,(q,value) in sorted(witnesses.items()))
            print(f"height={height} a={lower_rank} b={upper_distance} order={order} {values}")


if __name__ == "__main__":
    verify()
