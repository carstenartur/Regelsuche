"""Rebuild the ten-row operator over Q(n) and test seven windows by counting tableaux."""

from functools import reduce
from hashlib import sha256
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from chamber_ore_operator import make, tsv_lines
from ratpoly import x
from verify_strip_projection import tableau_count


EXPECTED_SHA256 = "d6d1aa5429fd64113bf305c5bf4d18532a3463bcf3db87d3ac331bdda551667a"


def verify():
    operator, factors = make(10)
    if len(factors) != 10 or len(operator) != 11 or any(p.degree() != 504 for p in operator):
        raise ArithmeticError("unexpected order or degree in the ten-row operator")
    if reduce(lambda a, b: a.gcd(b), operator) != 1:
        raise ArithmeticError("the lag polynomials have a common divisor")

    digest = sha256()
    for line in tsv_lines(operator):
        digest.update(line.encode("ascii"))
    if digest.hexdigest() != EXPECTED_SHA256:
        raise ArithmeticError(f"unexpected SHA-256 of the canonical TSV: {digest.hexdigest()}")

    shifted_leader = operator[-1](x + 1)
    if not all(c > 0 for c in shifted_leader.coeffs()):
        raise ArithmeticError("strict positivity of the leading polynomial at n >= 1 failed")

    # Width one is the A181196 convention. The other widths are independently
    # counted as linear extensions of the tableau poset, without applying a recurrence.
    counts = [1] + [tableau_count(10, n) for n in range(2, 18)]
    for n in range(1, 8):
        if sum(p(n) * counts[n + lag - 1] for lag, p in enumerate(operator)):
            raise ArithmeticError(f"nonzero ten-row recurrence residual at n={n}")

    print(f"Order 10, eleven primitive lag polynomials of degree 504. SHA-256: {EXPECTED_SHA256}.")
    print("All 505 coefficients of p_10(t+1) are positive. Tableau windows n=1..7 passed.")


if __name__ == "__main__":
    verify()
