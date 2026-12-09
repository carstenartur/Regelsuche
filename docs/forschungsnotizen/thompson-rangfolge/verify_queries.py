#!/usr/bin/env python3
"""Optimal membership queries for Thompson's root test. Python standard library.

Import thompson_qualified and pass a membership predicate for a known finite
admissible set containing zero, e.g. thompson_qualified(offsets.__contains__).
Run the file to check the decision tree, its costs, and both lower bounds.
"""

from collections import Counter
from fractions import Fraction
from itertools import combinations
from typing import Callable


def thompson_qualified(contains: Callable[[int], bool]) -> bool:
    """Return whether x_H <= Thompson's root using at most eight membership queries.

    The caller supplies membership in one fixed, finite, admissible set H of
    nonnegative offsets containing zero. The test only asks about positive even
    offsets through 34. Each call to contains is one query.
    """
    if not contains(4):
        return contains(2)
    if not contains(10):
        return contains(6)
    if not (contains(18) and contains(22)):
        return contains(6) or contains(12) or contains(16)
    if not (contains(30) and contains(34)):
        return contains(12)
    return contains(24) and contains(28)


# For a nonadaptive strategy, inspect the union of the five positive witnesses.
# If 4 is present, 0 and 4 prohibit all offsets congruent to 2 modulo 3.
# With 0,4,10,18,22 present, 6 and 16 would cover the last class modulo 5.
# Adding 30 and 34 to this prefix makes 12 impossible modulo 7.
BOUNDARY = frozenset((4, 10, 18, 22, 24, 28, 30, 34))
WITNESSES = (frozenset((2,)), frozenset((4, 6)), frozenset((4, 10, 12)),
             frozenset((4, 10, 16)), BOUNDARY)
POSITIONS = range(2, 35, 2)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def admissible(offsets):
    # A prefix contains at most 18 offsets, or 19 when trying a continuation.
    for prime in (2, 3, 5, 7, 11, 13, 17, 19):
        if prime > len(offsets):
            break
        if len({h % prime for h in offsets}) == prime:
            return False
    return True


def mass_oracle():
    """Classify every extension of a prefix directly by exact masses and even tails.

    The only input from the accompanying note is the certified bracket (lo, hi)
    for Thompson's root. The oracle uses neither the offset mask nor the tree.
    """
    denominator = 10**12
    lo, hi = 738930257344, 738930257345
    unit = denominator**35
    weights = [{h: a**(h + 1) * denominator**(34 - h) for h in range(0, 35, 2)}
               for a in (lo, hi)]
    upper = Fraction(hi, denominator)
    upper_cutoffs = {}

    def classify(prefix):
        if sum(weights[0][h] for h in prefix) > unit:
            return True

        # No admissible extension can contain any individually forbidden offset.
        # An admissible next offset exists, e.g. a sufficiently large primorial.
        first_possible = 36
        while not admissible(prefix | {first_possible}):
            first_possible += 2
        if first_possible not in upper_cutoffs:
            tail = upper**(first_possible + 1) / (1 - upper**2)
            upper_cutoffs[first_possible] = (1 - tail) * unit
        prefix_mass = sum(weights[1][h] for h in prefix)
        require(prefix_mass < upper_cutoffs[first_possible],
                f"mass interval failed to classify all extensions of {sorted(prefix)}")
        return False

    return classify


def admissible_prefixes():
    for length in range(len(POSITIONS) + 1):
        for selected in combinations(POSITIONS, length):
            prefix = frozenset((0, *selected))
            if admissible(prefix):
                yield prefix


def evaluate(prefix):
    calls = []

    def contains(h):
        require(h not in calls, f"queried {h} twice")
        calls.append(h)
        return h in prefix

    return thompson_qualified(contains), calls


def verify_lower_bounds(oracle):
    # On P, deleting any one of its eight positive positions reverses the result.
    # An algorithm skipping that position receives identical answers, even if it
    # queries arbitrary offsets outside the window. Thus it fails on one input.
    # Repeating this single-position argument over the five minimal witnesses
    # proves the twelve-position lower bound for every fixed nonadaptive list.
    necessary = set()
    for witness in WITNESSES:
        positive = witness | {0}
        require(admissible(positive) and oracle(positive), "invalid positive witness")
        for h in witness:
            negative = positive - {h}
            require(admissible(negative) and not oracle(negative),
                    f"deletion of {h} is not a negative witness")
            necessary.add(h)
    answer, path = evaluate(BOUNDARY | {0})
    require(answer and set(path) == BOUNDARY and len(path) == len(BOUNDARY) == 8,
            "adaptive lower-bound path was not attained")
    require(len(necessary) == 12, "nonadaptive lower witnesses incomplete")
    return sorted(necessary)


def verify():
    oracle = mass_oracle()
    depths = Counter()
    qualified = rejected = 0
    for prefix in admissible_prefixes():
        expected = oracle(prefix)
        actual, path = evaluate(prefix)
        require(actual == expected, f"wrong adaptive decision for {sorted(prefix)}")
        require(any(witness <= prefix for witness in WITNESSES) == expected,
                f"wrong nonadaptive decision for {sorted(prefix)}")
        depths[len(path)] += 1
        if expected:
            qualified += 1
        else:
            rejected += 1

    require((qualified, rejected) == (895, 1587), "incorrect census")
    require(depths == {2: 1926, 3: 284, 4: 68, 5: 72, 6: 88, 7: 42, 8: 2},
            "incorrect short-circuit query counts")
    necessary = verify_lower_bounds(oracle)
    print(f"{qualified + rejected} admissible prefixes: {qualified} qualify and {rejected} fail.")
    print("Queries per prefix:", ", ".join(f"{n}: {depths[n]}" for n in sorted(depths)))
    print("Optimal worst-case cost: 8 adaptive queries or 12 nonadaptive queries.")
    print("Necessary nonadaptive offsets:", ", ".join(map(str, necessary)))


if __name__ == "__main__":
    verify()
