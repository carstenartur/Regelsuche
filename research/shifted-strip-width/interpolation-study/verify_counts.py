"""Check the characteristic polynomial and one exact count against winding residues."""
import argparse
import csv
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
from math import gcd, prod
from pathlib import Path
import subprocess
import sys

import sympy


DENOMINATORS = {
    8: (1, -27, 729, 3125, -84375, -823543),
    9: (1, -27, 729, 3125, -84375, -823543, -19683, 9**9),
}
INITIAL = {
    8: (1, 1, 128, 195025, 1546100352, 40820345224064),
    9: (1, 1, 256, 1136689, 34293030016, 4243729567634176,
        1562998915785444034816, 1370391973012218579798432209),
}


def load_operator(path, height):
    order = len(INITIAL[height])
    degree = {8: 147, 9: 305}[height]
    with path.open(encoding="utf-8") as source:
        rows = list(csv.DictReader(source, delimiter="\t"))
    if [int(row["lag"]) for row in rows] != list(range(order + 1)):
        raise ValueError("unexpected lag sequence")
    coefficients = [list(map(int, row["coefficients_constant_first"].split(","))) for row in rows]
    if any(len(row) != degree + 1 or not all(row) for row in coefficients):
        raise ValueError("unexpected coefficient count or a vanishing coefficient")
    if gcd(*(v for row in coefficients for v in row)) != 1:
        raise ValueError("operator is not primitive")

    x = sympy.symbols("X")
    leading = sum(row[-1] * x**j for j, row in enumerate(coefficients))
    predicted = prod(den * x - height**height for den in DENOMINATORS[height])
    if sympy.Poly(leading, x).monic() != sympy.Poly(predicted, x).monic():
        raise ValueError("predicted characteristic polynomial differs")
    return coefficients


def evaluate(polynomial, n):
    value = 0
    for coefficient in reversed(polynomial):
        value = value * n + coefficient
    return value


def continue_to_width(coefficients, width, height):
    initial = INITIAL[height]
    order = len(initial)
    # Position zero aligns the sequence indices with the physical widths.
    terms = [0, *initial]
    while len(terms) <= width:
        n = len(terms) - order
        weights = [evaluate(row, n) for row in coefficients]
        numerator = -sum(a * b for a, b in zip(weights[:-1], terms[-order:]))
        term, remainder = divmod(numerator, weights[-1])
        if remainder or term <= 0:
            raise ValueError(f"nonpositive or nonintegral continuation at width {n + order}")
        terms.append(term)
    return terms[width]


def check_exact(height, width, number, counter, workers):
    bound = height**(height * width)
    if not 0 < number <= bound:
        raise ValueError("continuation exceeds the row-word bound")
    step = 1 << (2 * width - 2).bit_length()
    primes = []
    modulus = 1
    # The factorial arguments must lie strictly below the selected prime.
    minimum_prime = (height + 3) * width + 10
    for k in range(1_000_000_000 // step, 0, -1):
        p = step * k + 1
        if p <= minimum_prime:
            break
        if sympy.isprime(p):
            primes.append(p)
            modulus *= p
            if modulus > bound:
                break
    if modulus <= bound:
        raise ValueError("insufficient admissible NTT primes for the requested width")

    def check(p):
        command = [str(counter), str(width), str(height), str(p),
                   str(sympy.primitive_root(p)), str(width)]
        row = list(map(int, subprocess.check_output(command, text=True).split()))
        if len(row) != height - 2 or row[0] != width or row[-1] != number % p:
            raise ValueError(f"incorrect direct count modulo {p}")

    with ThreadPoolExecutor(max_workers=workers) as executor:
        list(executor.map(check, primes))
    print(f"{len(primes)} direct images. Product {modulus.bit_length()} bits; "
          f"row-word bound {height}^({height}n) has {bound.bit_length()} bits.")
    data = (str(number) + "\n").encode()
    print(f"Width {width}: {len(data) - 1} digits; SHA-256 with LF {sha256(data).hexdigest()}.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--height", type=int, choices=(8, 9), default=8)
    parser.add_argument("--operator", type=Path)
    parser.add_argument("--counter", type=Path, default=Path(__file__).with_name("widths"))
    parser.add_argument("--width", type=int)
    parser.add_argument("--workers", type=int, default=3)
    args = parser.parse_args()
    if hasattr(sys, "set_int_max_str_digits"):
        sys.set_int_max_str_digits(0)
    width = args.width if args.width is not None else {8: 2003, 9: 3001}[args.height]
    if width < 1 or args.workers < 1:
        parser.error("positive width and worker count required")
    name = {8: "eight-operator.tsv", 9: "nine-operator.tsv"}[args.height]
    path = args.operator or Path(__file__).resolve().parents[1] / name
    coefficients = load_operator(path, args.height)
    print("All characteristic factors agree over Q, maximal bit length",
          max(abs(v).bit_length() for row in coefficients for v in row), flush=True)
    number = continue_to_width(coefficients, width, args.height)
    check_exact(args.height, width, number, args.counter.resolve(), args.workers)


if __name__ == "__main__":
    main()
