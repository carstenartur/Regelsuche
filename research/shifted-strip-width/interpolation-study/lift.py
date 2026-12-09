"""Reconstruct the primitive integer coefficient vector and check two unseen prime images."""
import argparse
from fractions import Fraction
from math import gcd, isqrt
from pathlib import Path


def symmetric_residue(value, modulus):
    return value if value <= modulus // 2 else value - modulus


def reconstruct(residue, modulus, bound):
    """Euclidean rational reconstruction with the symmetric uniqueness bound."""
    centered = symmetric_residue(residue, modulus)
    if abs(centered) <= bound:
        return Fraction(centered)
    r0, r1 = modulus, residue
    t0, t1 = 0, 1
    while r1 > bound:
        quotient, remainder = divmod(r0, r1)
        r0, r1 = r1, remainder
        t0, t1 = t1, t0 - quotient * t1
    if not t1 or abs(t1) > bound or gcd(r1, t1) != 1 or (r1 - t1 * residue) % modulus:
        raise ValueError("insufficient CRT modulus")
    return Fraction(r1, t1)


def read_image(cache, prime, order, degree):
    path = cache / f"{prime}-{order}-{order}.tsv"
    rows = [list(map(int, line.split())) for line in path.read_text().splitlines()]
    if len(rows) != order + 1 or any(len(row) != degree + 1 for row in rows):
        raise ValueError(f"unexpected kernel shape in {path}")
    if any(not 0 <= c < prime for row in rows for c in row):
        raise ValueError(f"noncanonical field residue in {path}")
    inverse_anchor = pow(rows[-1][-1], -1, prime)
    return [c * inverse_anchor % prime for row in rows for c in row]


def fit(primes, cache, order, degree):
    residues = [0] * ((order + 1) * (degree + 1))
    modulus = 1
    for p in primes:
        image = read_image(cache, p, order, degree)
        inverse = pow(modulus, -1, p)
        residues = [a + modulus * ((b - a) * inverse % p) for a, b in zip(residues, image)]
        modulus *= p

    # Start with leading coefficients to find a common denominator early.
    # Reconstruct a further factor only if the scaled residue cannot be an integer
    # within the uniqueness bound. Recheck every integer after the final scaling.
    bound = isqrt(modulus // 2)
    denominator = 1
    leading = list(range(degree, len(residues), degree + 1))
    for k in leading + list(range(len(residues))):
        scaled = residues[k] * denominator % modulus
        if abs(symmetric_residue(scaled, modulus)) > bound:
            denominator *= reconstruct(scaled, modulus, bound).denominator
            if denominator > bound:
                raise ValueError("shared denominator not recovered")
    coefficients = [symmetric_residue(a * denominator % modulus, modulus) for a in residues]
    if max(map(abs, coefficients)) > bound:
        raise ValueError("CRT integer bound")
    if gcd(*coefficients) != 1 or coefficients[-1] != denominator:
        raise ValueError("nonprimitive vector")
    return coefficients


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cache", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--height", type=int, choices=(8, 9), default=8)
    parser.add_argument("--prime-count", type=int)
    args = parser.parse_args()
    order, degree = (6, 147) if args.height == 8 else (8, 305)
    primes = list(map(int, (args.cache / "primes.txt").read_text().split()))
    if args.prime_count is not None:
        if not 3 <= args.prime_count <= len(primes):
            parser.error("--prime-count must select between three and all available fields")
        primes = primes[:args.prime_count]
    if len(primes) < 3 or len(set(primes)) != len(primes):
        parser.error("at least three distinct fields are required for fitting and checks")

    print("CRT", len(primes) - 2, "fit primes,", primes[-2:], "unused primes")
    coefficients = fit(primes[:-2], args.cache, order, degree)
    for p in primes[-2:]:
        image = read_image(args.cache, p, order, degree)
        if any((v - coefficients[-1] * t) % p for v, t in zip(coefficients, image)):
            raise ValueError(f"independent prime image mismatch at {p}")
    with args.output.open("w", encoding="utf-8", newline="\n") as output:
        print("lag\tcoefficients_constant_first", file=output)
        for j in range(order + 1):
            values = coefficients[(degree + 1) * j:(degree + 1) * (j + 1)]
            print(j, ",".join(map(str, values)), sep="\t", file=output)
    print("bits", max(abs(x).bit_length() for x in coefficients), "zero", coefficients.count(0))


if __name__ == "__main__":
    main()
