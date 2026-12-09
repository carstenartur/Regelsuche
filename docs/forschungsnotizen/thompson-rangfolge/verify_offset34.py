#!/usr/bin/env python3
"""Verify the offset-34 classifier for every finite admissible set containing 0.

The only numerical input is the rational bracket for Thompson's root a, proved
separately by verify.py. Here we use exact masses and all possible continuations,
without using a lexicographic dominance theorem or the window-60 census.
"""
from fractions import Fraction


LOW = Fraction(738930257344, 10**12)
HIGH = Fraction(738930257345, 10**12)
CUT = 168301
P = (0, 4, 10, 18, 22, 24, 28, 30, 34)
POWERS = {x: {h: x**(h + 1) for h in range(0, 39, 2)} for x in (LOW, HIGH)}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def admissible(offsets):
    # A fully occupied composite modulus would also fill each prime divisor.
    # Larger moduli than the number of offsets cannot be fully occupied.
    return all(len({h % d for h in offsets}) < d for d in range(2, len(offsets) + 1))


def mass(offsets, x):
    return sum(POWERS[x][h] for h in offsets)


def classify(offsets, through):
    """Return +1 for x_H < a, -1 for x_H > a, or 0 if a finer bound is needed."""
    if mass(offsets, LOW) > 1:
        return 1
    # Once all even offsets through m are decided, the next is at least m+2.
    # Allowing every later even offset bounds the missing mass for every extension.
    tail = HIGH**(through + 3) / (1 - HIGH**2)
    if mass(offsets, HIGH) + tail < 1:
        return -1
    return 0


def verify():
    roots_below, roots_above, pending = 0, 0, []
    # Bit 17 represents offset 0. Vary all 17 remaining indicators, even if the
    # resulting prefix will be inadmissible. Since 0 is present, admissibility modulo 2 forces even offsets.
    for key in range(1 << 17, 1 << 18):
        prefix = tuple(h for h in range(0, 35, 2) if key & (1 << (17 - h // 2)))
        if not admissible(prefix):
            continue
        side = classify(prefix, 34)
        if side == 0:
            pending.append((key, prefix))
        else:
            require((side > 0) == (key >= CUT), f"wrong classification for {prefix}")
            roots_below += side > 0
            roots_above += side < 0

    short = P[:-1]
    require((roots_below, roots_above) == (895, 1586), "unexpected counts at offset 34")
    require(pending == [(CUT - 1, short)], "unexpected undecided prefixes")
    # Split the only undecided branch. Inclusion is impossible at both steps.
    for h, modulus in ((36, 5), (38, 3)):
        require(classify(short, h - 2) == 0, f"unexpected earlier decision at {h - 2}")
        require({n % modulus for n in short + (h,)} == set(range(modulus)),
                f"missing obstruction at {h}")
    require(classify(short, 38) == -1, "tail after offset 38 is too large")

    # The two finite sets agree through offset 32 and lie on opposite sides.
    require(sum(1 << (17 - h // 2) for h in P) == CUT, "incorrect cutoff code")
    require(admissible(P) and admissible(short), "inadmissible boundary examples")
    require(mass(short, HIGH) < 1 < mass(P, LOW), "boundary masses are not separated")
    print(f"{roots_below + roots_above + 1} admissible prefixes through 34; "
          f"{roots_below} with root below a, {roots_above + 1} above.")
    print(f"Only code {CUT - 1} needs a tail bound beyond 34; "
          "it is certified at 38. Offset 34 is necessary for classification.")


if __name__ == "__main__":
    verify()
