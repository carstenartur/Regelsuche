"""Reproduce the extrapolation side of the seven-row source comparison."""
import csv
import hashlib
import sys
from pathlib import Path


def polynomials():
    path = Path(__file__).with_name("seven-operator.tsv")
    with path.open(encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    if [int(row["lag"]) for row in rows] != list(range(6)):
        raise ValueError("expected six consecutive coefficient polynomials")
    return [list(map(int, row["coefficients_constant_first"].split(","))) for row in rows]


def continue_at_sites(operator, sites, modulus=None):
    if modulus:
        operator = [[c % modulus for c in row] for row in operator]
    window = [1, 1, 64, 33461, 69705920]
    results = {}
    for n in range(1, max(sites) - 4):
        coefficients = []
        for polynomial in operator:
            value = 0
            for coefficient in reversed(polynomial):
                value = value * n + coefficient
                if modulus:
                    value %= modulus
            coefficients.append(value)
        total = -sum(c * a for c, a in zip(coefficients, window))
        if modulus:
            value = total * pow(coefficients[-1], -1, modulus) % modulus
        else:
            value, remainder = divmod(total, coefficients[-1])
            if remainder:
                raise ArithmeticError(f"nonintegral continuation at width {n+5}")
        window = window[1:] + [value]
        if n + 5 in sites:
            results[n+5] = value
    return results


def main():
    if hasattr(sys, "set_int_max_str_digits"):
        sys.set_int_max_str_digits(30000)
    operator = polynomials()
    decimal = str(continue_at_sites(operator, {4093})[4093])
    digest = hashlib.sha256((decimal + "\n").encode("ascii")).hexdigest()
    if len(decimal) != 24119 or digest != "0d48e0aadebe067a507c7c081b64992b86a2313374853bc9c8792dcd3977ba01":
        raise ArithmeticError("complete integer differs from the direct source at 4093")
    for prime, expected in ((998244353, [558648145,195790338,861181315,628378011]),
                            (1004535809, [62686219,57422555,290555252,843250774])):
        sites = [701, 1009, 65521, 65536]
        predicted = continue_at_sites(operator, sites, prime)
        if [predicted[n] for n in sites] != expected:
            raise ArithmeticError(f"source mismatch modulo {prime}")
    print("Width 4093 agrees in all 24119 digits; the eight prime-field comparisons agree.")


if __name__ == "__main__":
    main()
