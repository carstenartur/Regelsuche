"""Reproduce the exact rank probabilities with Python's standard library."""

import argparse
import csv
import json
from decimal import Decimal, localcontext
from fractions import Fraction
from functools import cache
from itertools import combinations
from math import comb, factorial, prod
from pathlib import Path


def word_count(m, n):
    return factorial(m * n) // factorial(n) ** m


def small_census(m, n):
    """Enumerate all pooled label words and inspect their intervals and permutations."""
    positions = [[] for _ in range(m)]
    pairs = tuple(combinations(range(m), 2))
    hits = dict(words=0, disjoint=0, identity=0, even=0, odd=0,
                two_pairs_at_row_0=0, pair_count_sum=0, pair_count_square_sum=0)

    def visit(step):
        if step == m * n:
            hits["words"] += 1
            by_min = sorted(range(m), key=lambda a: positions[a][0])
            inversions = sum(positions[by_min[i]][-1] > positions[by_min[j]][-1]
                             for i, j in pairs)
            hits["identity"] += inversions == 0
            hits["odd" if inversions % 2 else "even"] += 1
            separated = [all(positions[i][k + 1] < positions[j][k]
                             or positions[j][k + 1] < positions[i][k]
                             for k in range(n - 1)) for i, j in pairs]
            good = sum(separated)
            hits["disjoint"] += good == len(pairs)
            hits["two_pairs_at_row_0"] += separated[0] and separated[1]
            hits["pair_count_sum"] += good
            hits["pair_count_square_sum"] += good * good
            return
        for row in positions:
            if len(row) < n:
                row.append(step)
                visit(step + 1)
                row.pop()

    visit(0)
    assert hits["words"] == word_count(m, n)
    assert hits["disjoint"] == hits["even"] - hits["odd"]
    return hits


def canonical_tableaux(m, n):
    """Place pooled ranks one at a time subject to the shifted-column inequalities."""
    layer = {(0,) * m: 1}
    for _ in range(m * n):
        next_layer = {}
        for state, count in layer.items():
            for i, seen in enumerate(state):
                if seen == n or (i and state[i - 1] < min(seen + 2, n)):
                    continue
                new = state[:i] + (seen + 1,) + state[i + 1:]
                next_layer[new] = next_layer.get(new, 0) + count
        layer = next_layer
    return layer[(n,) * m]


def fixed_identity_words(m, n):
    """Count words with both first and last occurrences in prescribed label order."""
    @cache
    def tails(state):
        if state[-1] == n:
            return 1
        total = 0
        for i, seen in enumerate(state):
            if seen == n:
                continue
            if i and ((seen == 0 and state[i - 1] == 0)
                      or (seen == n - 1 and state[i - 1] != n)):
                continue
            total += tails(state[:i] + (seen + 1,) + state[i + 1:])
        return total

    return tails((0,) * m)


def oriented_three_words(n, edges):
    """Count pooled words on three labels with the specified ordered separations."""
    @cache
    def tails(state):
        if state == (n, n, n):
            return 1
        total = 0
        for i, seen in enumerate(state):
            if seen == n or any(state[a] < min(seen + 2, n)
                               for a, b in edges if b == i):
                continue
            total += tails(state[:i] + (seen + 1,) + state[i + 1:])
        return total

    return tails((0, 0, 0))


@cache
def shared_pair_joint(n):
    word_hits = sum(oriented_three_words(n, (e, f))
                    for e in ((0, 1), (1, 0))
                    for f in ((0, 2), (2, 0)))
    return Fraction(word_hits, word_count(3, n))


def pair_count_moments(m, n):
    marginal = Fraction(1, 2 * n - 1)
    mean = comb(m, 2) * marginal
    binomial_variance = mean * (1 - marginal)
    variance = binomial_variance + 6 * comb(m, 3) * (shared_pair_joint(n) - marginal**2)
    return mean, variance, binomial_variance


def evalpoly(coefficients, n):
    value = 0
    for coefficient in reversed(coefficients):
        value = n * value + coefficient
    return value


def eight_row_recurrence(path, last):
    with path.open() as file:
        records = list(csv.DictReader(file, delimiter="\t"))
    assert [int(r["lag"]) for r in records] == list(range(7))
    polys = [[int(c) for c in r["coefficients_constant_first"].split(",")]
             for r in records]
    assert all(len(polynomial) == 148 for polynomial in polys)
    a = [0, 1, 1, 128, 195025, 1546100352, 40820345224064]
    for n in range(1, last - 5):
        row = [evalpoly(p, n) for p in polys]
        term, remainder = divmod(-sum(row[i] * a[n + i] for i in range(6)),
                                 row[6])
        assert remainder == 0 and term > 0
        a.append(term)
    return a


def fmt(x):
    with localcontext() as ctx:
        ctx.prec = 50
        approx = Decimal(x.numerator) / Decimal(x.denominator)
        return {"exact": str(x), "decimal": str(approx)}


def run(operator):
    data = {"pooled_word_census_m3_n4": small_census(3, 4), "rank_probabilities": {}}
    raw = data["pooled_word_census_m3_n4"]
    assert fixed_identity_words(3, 4) * factorial(3) == raw["identity"]
    assert canonical_tableaux(3, 4) * factorial(3) == raw["disjoint"]
    check = small_census(4, 3)
    data["pooled_word_census_m4_n3"] = check
    for m, n, census in ((3, 4, raw), (4, 3, check)):
        total = census["words"]
        exact_mean = Fraction(census["pair_count_sum"], total)
        exact_variance = Fraction(census["pair_count_square_sum"], total) - exact_mean ** 2
        assert pair_count_moments(m, n)[:2] == (exact_mean, exact_variance)
        assert Fraction(census["two_pairs_at_row_0"], total) == shared_pair_joint(n)
    counts = eight_row_recurrence(operator, 24)
    for m, n in [(3, 4), (8, 4), (8, 24)]:
        a = canonical_tableaux(m, n)
        if m == 8:
            assert counts[n] == a
        probability = Fraction(factorial(m) * a, word_count(m, n))
        pair = Fraction(1, 2 * n - 1)
        comparison = pair ** comb(m, 2)
        record = dict(tableaux=a, disjoint=fmt(probability), even=fmt((1 + probability) / 2),
                      pair=fmt(pair), product_of_pair_marginals=fmt(comparison),
                      factor_above_product=fmt(probability / comparison))
        mean, variance, binomial_variance = pair_count_moments(m, n)
        record["pair_count"] = dict(mean=fmt(mean), variance=fmt(variance),
                                    binomial_variance=fmt(binomial_variance),
                                    joint_probability_shared_label=fmt(shared_pair_joint(n)))
        if n == 4:
            identity = Fraction(factorial(m) * fixed_identity_words(m, n), word_count(m, n))
            record["identity"] = fmt(identity)
        data["rank_probabilities"][f"m{m}_n{n}"] = record
    m = 8
    limiting_factor = Fraction(factorial(m) * prod(factorial(j) for j in range(m)),
                               2 ** comb(m, 2))
    data["limiting_factor_m8"] = fmt(limiting_factor)
    return data


if __name__ == "__main__":
    default = (Path(__file__).resolve().parents[2] /
               "research" / "shifted-strip-width" / "eight-operator.tsv")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--operator", type=Path, default=default)
    print(json.dumps(run(parser.parse_args().operator), indent=2))
