"""Cross-check diagonal multiplier orbit valuations and the first repeated leading root."""

from fractions import Fraction
from math import prod
from collections import Counter


def odd_partitions(size, least=1):
    if size == 0:
        yield ()
    for k in range(least, size + 1, 2):
        for tail in odd_partitions(size - k, k):
            yield (k,) + tail


def signature(parts, width):
    """Enumerate all denominator roots with multiplicity modulo integer shifts."""
    residue = Counter(Fraction(-j, k) % 1 for k in parts for j in range(1, k))
    return {d: -residue[Fraction(-1, d) % 1] for d in range(3, width + 1, 2)}


def decode(signature, width):
    multiplicity = {}
    for d, val in sorted(signature.items(), reverse=True):
        multiplicity[d] = -val - sum(count for k, count in multiplicity.items() if k % d == 0)
    multiplicity[1] = width - sum(k * b for k, b in multiplicity.items())
    return tuple(sorted(k for k, b in multiplicity.items() for _ in range(b)))


def check():
    first = None
    for m in range(1, 19):
        roots = {}
        for parts in odd_partitions(m):
            if decode(signature(parts, m), m) != parts:
                raise ArithmeticError(f"orbit signature failed to recover {parts}")
            signed_denominator = (-1) ** ((m - len(parts)) // 2) * prod(k**k for k in parts)
            if signed_denominator in roots and first is None:
                first = (m, roots[signed_denominator], parts)
            roots[signed_denominator] = parts
    if first is None or first[0] != 18 or set(first[1:]) != {(1,) * 9 + (9,), (3,) * 6}:
        raise ArithmeticError(f"unexpected first repeated root: {first}")
    print("All signatures recovered their partitions. First repeated leading root at height 18.")


if __name__ == "__main__":
    check()
