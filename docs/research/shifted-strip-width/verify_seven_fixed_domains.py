"""Verify the univariate denominators of the source-endpoint and static contributions."""
from pathlib import Path
import sys
from math import lcm
from flint import fmpz_poly

sys.path.insert(0, str(Path(__file__).resolve().parent))
import seven_bridge_source_edges as edges
import seven_source_constants as fixed


def verify(source, first_width=257):
    parts = (fixed.coefficients(source), edges.coefficients(source / "seven-from-six.tsv"))
    denominators = {coefficient.denom for part in parts for coefficient in part.values()}
    # A translated polynomial with one coefficient sign and nonzero constant
    # cannot vanish anywhere on the nonnegative real ray.
    for denominator in denominators:
        values = denominator.to_dict()
        scale = lcm(*(int(value.denominator) for value in values.values()))
        dense = [0] * (int(denominator.degree()) + 1)
        for (i,), value in values.items():
            dense[i] = int(scale * value)
        shifted = fmpz_poly(dense)(fmpz_poly([first_width, 1])).coeffs()
        if not shifted[0] or not (all(v >= 0 for v in shifted) or all(v <= 0 for v in shifted)):
            raise ArithmeticError(f"unexcluded denominator root after {first_width}: {denominator}")
    print(f"All {len(denominators)} distinct fixed-source denominators are regular for n >= {first_width}.")


if __name__ == "__main__":
    verify(Path(__file__).resolve().parent)
