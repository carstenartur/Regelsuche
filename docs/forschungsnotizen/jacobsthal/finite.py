"""Finite coprime counts. Run with Python 3.10+ and no dependencies."""
from bisect import bisect_left
from fractions import Fraction
from functools import cache
from math import gcd, prod, isqrt, ceil
from random import Random
from statistics import median
from time import perf_counter_ns

PRIMES = (2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47)


@cache
def extrema(d, y):
    """Minimum and maximum of C_d over all origins modulo d."""
    period = [int(gcd(i, d) == 1) for i in range(d)]
    cycles, r = divmod(y, d)
    count = cycles * sum(period) + sum(period[:r])
    lo = hi = count
    for i in range(d - 1):
        count += period[(i + r) % d] - period[i]
        lo, hi = min(lo, count), max(hi, count)
    return lo, hi


@cache
def extend(d, tail, y):
    """Enclose all interval counts, taking account of earlier exclusions."""
    if not tail:
        return extrema(d, y)
    p = tail[-1]
    rest = tail[:-1]
    lo, hi = extend(d, rest, y)
    removed_max = extend(d, rest, (y + p - 1) // p)[1]
    removed_min = extend(d, rest, y // p)[0]
    return max(0, lo - removed_max), hi - removed_min


def certificate(primes, y, limit=2310, recursive=True):
    """Distinct primes only. Maximise over wheels with bounded memory."""
    best = (0, 1)
    for k in range(len(primes) + 1):
        d = prod(primes[:k])
        if d > limit:
            break
        if recursive:
            bound = extend(d, primes[k:], y)[0]
        else:
            loss = sum(extrema(d, (y + p - 1) // p)[1] for p in primes[k:])
            bound = extrema(d, y)[0] - loss
        if bound > best[0]:
            best = bound, d
    return best


@cache
def residues(d):
    return [i for i in range(d) if gcd(i, d) == 1]


def rank(x, d):
    """Signed count up to but excluding x, relative to 0."""
    q, r = divmod(x, d)
    allowed = residues(d)
    return q * len(allowed) + bisect_left(allowed, r)


def select(j, d):
    allowed = residues(d)
    q, i = divmod(j, len(allowed))
    return q * d + allowed[i]


def draw(b, y, d, rng):
    """One uniform prefiltered draw, or ValueError if there are no candidates."""
    return select(rng.randrange(rank(b, d), rank(b + y, d)), d)


def trials(y, lower):
    """Smallest t for which (1-lower/y)^t <= 1/100, in exact arithmetic."""
    if lower == 0:
        return None
    t, failure = 0, Fraction(1)
    while failure * 100 > 1:
        failure *= Fraction(y - lower, y)
        t += 1
    return t


def progression(m, h, r):
    """Return (period, translated start), or None for a blocked class."""
    g = gcd(h, m)
    if gcd(g, r) != 1:
        return None
    while g > 1:
        m //= g
        g = gcd(h, m)
    return m, (r * pow(h, -1, m)) % m if m > 1 else 0


def check():
    for m in range(1, 101):
        for h in range(1, 13):
            for r in range(-h, h):
                image = progression(m, h, r)
                for j in range(-15, 16):
                    reduced = image is not None and gcd(j + image[1], image[0]) == 1
                    assert reduced == (gcd(r + h*j, m) == 1)
    for m in range(1, 101):
        for n in range(m, 201):
            if gcd(m, n) == 1:
                assert gcd(2*n + m, 2*m + n) == (3 if (n - m) % 3 == 0 else 1)
    assert all(p > 1 and all(p % q for q in range(2, isqrt(p) + 1)) for p in PRIMES)
    assert len(set(PRIMES)) == len(PRIMES)
    for d in (1, 2, 6, 30, 210, 2310):
        for b in (-5001, -21, 0, 7, 100000):
            for y in (1, 7, 128, 4096):
                assert [select(i, d) for i in range(rank(b, d), rank(b + y, d))] == [
                    x for x in range(b, b + y) if gcd(x, d) == 1]
    for mask in range(32):
        factors = tuple(p for i, p in enumerate(PRIMES[:5]) if mask >> i & 1)
        m = prod(factors)
        for y in (1, 2, 7, 16, 63, 128, 257):
            counts = [sum(gcd(i, m) == 1 for i in range(b, b + y))
                      for b in range(-m, 0)]
            assert (min(counts), max(counts)) == extrema(m, y)
            for cap in (1, 6, 30, 210, 2310):
                lower, d = certificate(factors, y, cap)
                assert certificate(factors, y, cap, False)[0] <= lower <= min(counts)
                assert max(counts) <= extend(1, factors, y)[1]
                if lower:
                    wheel_min = extrema(d, y)[0]
                    for b, c in enumerate(counts, -m):
                        assert c * wheel_min >= lower * (rank(b + y, d) - rank(b, d))


def benchmark(m, y=4096, n=20000):
    """Warm tables, new interval each time. Exact uniform outputs by rejection."""
    origins = Random(1802).sample(range(m), n)
    print("wheel | gcd calls/success | median microseconds/success | min | max")
    wheels = (1, 2, 30, 210, 2310)
    times = {d: [] for d in wheels}
    calls = {d: [] for d in wheels}
    for d in wheels:
        assert m % d == 0
        residues(d)
    for seed in range(10):
        offset = seed % len(wheels)
        for d in wheels[offset:] + wheels[:offset]:
            rng = Random(1000 + seed)
            steps = 0
            start = perf_counter_ns()
            for b in origins:
                if d == 1:
                    left, right = b, b + y
                elif d == 2:
                    left, right = b // 2, (b + y) // 2
                else:
                    left, right = rank(b, d), rank(b + y, d)
                while True:
                    j = rng.randrange(left, right)
                    x = j if d == 1 else (2*j + 1 if d == 2 else select(j, d))
                    steps += 1
                    if gcd(x, m) == 1:
                        break
            times[d].append((perf_counter_ns() - start) / (1000 * n))
            calls[d].append(steps / n)
    for d in wheels:
        stats = median(calls[d]), median(times[d]), min(times[d]), max(times[d])
        print(d, *(round(v, 3) for v in stats), sep=" | ")


if __name__ == "__main__":
    check()
    m = prod(PRIMES)
    density = Fraction(prod(p - 1 for p in PRIMES), m)
    print("m =", m, "density =", density)
    print("Y | inclusion-exclusion | one pass | wheel | lower | count at b=0 | 99% raw | 99% filtered")
    for y in (64, 256, 1024, 4096, 65536):
        ie = max(0, ceil(y * density) - (1 << (len(PRIMES) - 1)))
        lower, d = certificate(PRIMES, y)
        actual = sum(gcd(i, m) == 1 for i in range(y))
        assert lower <= actual
        print(y, ie, certificate(PRIMES, y, recursive=False)[0], d, lower, actual, trials(y, lower), trials(extrema(d, y)[0], lower), sep=" | ")
    benchmark(m)
