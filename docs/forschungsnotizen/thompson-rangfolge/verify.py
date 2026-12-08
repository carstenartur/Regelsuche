#!/usr/bin/env python3
"""Verify the finite rank study. Python 3 standard library; no input or network."""
from fractions import Fraction
from math import isqrt


WINDOW = 60
TOP_BIT = WINDOW // 2
SCALE = 10**12


def require(condition, message):
    if not condition:
        raise ValueError(message)


def primes_at_most(n):
    return [p for p in range(2, n + 1) if all(p % k for k in range(2, isqrt(p) + 1))]


def admissible(offsets):
    return all(len({h % p for h in offsets}) < p for p in primes_at_most(len(offsets)))


def greedy(limit):
    accepted = []
    for h in range(limit + 1):
        if admissible(accepted + [h]):
            accepted.append(h)
    return accepted


def verify_constants():
    # Allow every even offset beyond 232 in the upper tail bound.
    prefix = greedy(232)
    lo, hi = (Fraction(n, SCALE) for n in (738930257344, 738930257345))
    require(sum(lo**(g + 2) for g in prefix) + lo**236 / (1 - lo**2) < 1,
            "lower Thompson endpoint is too large")
    require(sum(hi**(g + 2) for g in prefix) > 1, "upper Thompson endpoint is too small")
    mod3 = [Fraction(n, SCALE) for n in (737352705760, 737352705761)]
    def three(x):
        return x**2 + x**4 + x**6
    require(three(mod3[0]) < 1 < three(mod3[1]), "modulo-three enclosure failed")

    # A finite instance of loss of pointwise order above Thompson's root.
    a, b = [0, 2], [0, 4, 6, 10, 12]
    q = Fraction(3, 4)
    require(admissible(a) and admissible(b) and hi < q, "invalid sharpness example")
    require(sum(q**h for h in a) < sum(q**h for h in b), "example does not reverse")
    return [*mod3, lo, hi]


def encode(offsets):
    return sum(1 << (TOP_BIT - h // 2) for h in offsets)


def census():
    # Bit j encodes offset 2*(30-j). Descending codes are include-first lexicographic order.
    primes = primes_at_most(TOP_BIT + 1)[1:]
    full = tuple((1 << p) - 1 for p in primes)
    occupied = [tuple(1 << (h % p) for p in primes) for h in range(0, WINDOW + 1, 2)]
    def extend(code, first, masks):
        for j in range(first, TOP_BIT + 1):
            updated = tuple(m | b for m, b in zip(masks, occupied[j]))
            if any(m == f for m, f in zip(updated, full)):
                continue
            yield from extend(code | (1 << (TOP_BIT - j)), j + 1, updated)
        yield code
    result = list(extend(1 << TOP_BIT, 1, occupied[0]))
    require(all(a > b for a, b in zip(result, result[1:])), "census ordering failed")
    require(len(result) == 364545, "wrong census count")
    return result


class Mass:
    """Integer numerator of M_H(z) on the denominator of z raised to WINDOW+1."""
    def __init__(self, point):
        a, b = point.numerator, point.denominator
        self.unit = b**(WINDOW + 1)
        weights = [a**(h + 1) * b**(WINDOW - h) for h in range(WINDOW, -1, -2)]
        self.blocks = []
        for start in range(0, TOP_BIT + 1, 8):
            sums = [0]
            for w in weights[start:start + 8]:
                sums += [old + w for old in sums]
            self.blocks.append(sums)

    def evaluate(self, code):
        total = 0
        for sums in self.blocks:
            total += sums[code & 255]
            code >>= 8
        return total


def verify_prefixes(codes, thresholds):
    parity = sum(code**2 > 2**(2 * TOP_BIT + 1) for code in codes)
    require(parity == 70731, "parity prefix differs")
    for point, expected in zip(thresholds, [98057, 98057, 102293, 102293]):
        mass = Mass(point)
        for i, code in enumerate(codes):
            difference = mass.evaluate(code) - mass.unit
            require(difference > 0 if i < expected else difference < 0,
                    "prefix membership or strict endpoint separation failed")


def verify_disagreement(codes):
    prefix_size, challenger_rank = 128290, 136809
    entrant = encode([0, 6, 8, 12, 18, 20, 26, 30, 32, 36, 42, 48, 50, 56, 60])
    displaced = encode([0, 4, 18, 24, 30, 34, 36, 46, 48, 58, 60])
    require(codes[challenger_rank - 1] == entrant and codes[prefix_size] == displaced,
            "lexicographic nominations differ")
    denominator = 1 << 32
    lower = Mass(Fraction(3232981595, denominator))
    upper = Mass(Fraction(3232981596, denominator))
    for i, code in enumerate(codes):
        if i < prefix_size:
            require(lower.evaluate(code) > lower.unit, "prefix does not precede entrant")
        elif code == entrant:
            require(lower.evaluate(code) < lower.unit and upper.evaluate(code) > upper.unit, "entrant enclosure")
        else:
            require(upper.evaluate(code) < upper.unit, "another entrant")

    # Each adjacent pair A,B differs at the last chosen offset d of A. After
    # division by x^(d+1), the mass difference is 1 minus a sum of later powers.
    # It decreases strictly if the sum is nonempty. The preceding test put all
    # prefix roots strictly below the upper point. Start at the last parity rank.
    for i in range(70731 - 1, prefix_size - 1):
        left, right = codes[i:i + 2]
        differing_bit = 1 << ((left ^ right).bit_length() - 1)
        require(left & differing_bit and left & (differing_bit - 1) == 0,
                "unexpected successor shape")
        require(upper.evaluate(left) >= upper.evaluate(right), "adjacent root comparison failed")

    lower = Mass(Fraction(3233001119, denominator))
    upper = Mass(Fraction(3233001120, denominator))
    ahead = behind = 0
    for code in codes:
        if code == displaced:
            require(lower.evaluate(code) < lower.unit and upper.evaluate(code) > upper.unit, "displaced enclosure")
        elif lower.evaluate(code) > lower.unit:
            ahead += 1
        else:
            require(upper.evaluate(code) < upper.unit, "a root still overlaps the displaced root")
            behind += 1
    require((ahead, behind) == (128322, 236222), "incorrect displaced rank")


def main():
    thresholds = verify_constants()
    codes = census()
    verify_prefixes(codes, thresholds)
    verify_disagreement(codes)
    print("Census: 364545. Certified prefixes: parity 70731, modulo three 98057, Thompson 102293.")
    print("First disagreement: 128291. Entrant lex rank: 136809. Displaced global rank: 128323.")
    print("All enclosures, endpoint signs, 57559 adjacent comparisons and the finite reversal passed.")


if __name__ == "__main__":
    main()
