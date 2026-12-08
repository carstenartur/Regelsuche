"""Generate the primitive width recurrence for a shifted strip of any positive height.

The default uses the signed rank-integral projection. Pass --chambers for the
independent ordinary-chamber source. The computation is exact over Q(n) and
requires Python-FLINT. Polynomial degrees and runtime grow with height.

    python3 -I chamber_ore_operator.py 3 --emit
    python3 -I chamber_ore_operator.py 8 --write eight.tsv
    python3 -I chamber_ore_operator.py 9 --chambers --check nine-operator.tsv
"""

import argparse
from functools import cache, reduce
from itertools import zip_longest
from math import prod
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from fence_stokes import shift
from ratpoly import Rat, pol, x
from strip_source_projection import multiply, project


def next_value(value):
    """Shift a rational function in the width from n to n+1."""
    return Rat(value.p(x + 1), value.q(x + 1))


def primitive(row):
    denominator = pol(1)
    for coefficient in row:
        denominator = (denominator // denominator.gcd(coefficient.q)) * coefficient.q
    polys = [c.p * (denominator // c.q) for c in row]
    common = reduce(lambda a, b: a.gcd(b), polys)
    polys = [p // common for p in polys]
    if polys[-1].leading_coefficient() < 0:
        polys = [-p for p in polys]
    return polys


def make(m, *, chambers=False, verbose=False):
    """Return primitive lag polynomials and rational factors in elimination order."""
    if not isinstance(m, int) or m < 1:
        raise ValueError("the height must be a positive integer")
    q = Rat(x - 2)
    if chambers:
        from ordinary_chambers import source

        residual = {p: Rat(c.p(x - 2), c.q(x - 2)) for p, c in source(m).items() if c}
    else:
        residual = {p: c for p, c in project(m, q).items() if c}
    if not residual:
        raise ArithmeticError("the counting source vanished")

    # The ratio of successive (mn)! / [m! ((n-2)!)^m] restores the counting source.
    scale = prod(m * Rat(x) + j for j in range(1, m + 1)) / (Rat(x) - 1) ** m

    @cache
    def atomic_shift(length):
        return shift(length, q)

    @cache
    def product_shift(parts):
        if not parts:
            return {(): Rat(1)}
        return multiply(atomic_shift(parts[0]), product_shift(parts[1:]))

    @cache
    def counting_shift(parts):
        row = product_shift(parts)
        if not row.get(parts) or any(
            sum(target) != m or (target != parts and len(target) <= len(parts))
            for target in row
        ):
            raise ArithmeticError(f"invalid triangular shift from {parts}")
        return {target: coefficient * scale for target, coefficient in row.items()}

    operator = [Rat(1)]
    factors = []
    while residual:
        # A missing coordinate can appear later by refinement. Choose the first
        # nonzero coordinate of the current row, including any newly reached parts.
        pivot = min(residual, key=lambda parts: (len(parts), parts))
        shifted = {}
        for parts, coefficient in residual.items():
            shifted_coefficient = next_value(coefficient)
            for target, weight in counting_shift(parts).items():
                shifted[target] = shifted.get(target, 0) + shifted_coefficient * weight
        alpha = shifted[pivot] / residual[pivot]
        factors.append(alpha)
        for parts, coefficient in residual.items():
            shifted[parts] = shifted.get(parts, 0) - alpha * coefficient
        residual = {parts: c for parts, c in shifted.items() if c}
        if pivot in residual:
            raise ArithmeticError(f"failed to eliminate {pivot}")

        # Left multiplication by E - alpha, where E c(n) = c(n+1) E.
        operator = [
            after - alpha * before
            for after, before in zip(
                [Rat()] + [next_value(c) for c in operator], operator + [Rat()]
            )
        ]
        if verbose:
            print(f"eliminated {pivot}, factor degrees {alpha.p.degree()}/{alpha.q.degree()}",
                  file=sys.stderr, flush=True)
    return primitive(operator), factors


def tsv_lines(polys):
    yield "lag\tcoefficients_constant_first\n"
    for lag, p in enumerate(polys):
        coefficients = ",".join(map(str, p.coeffs())) or "0"
        yield f"{lag}\t{coefficients}\n"


def check_file(height, path, *, chambers=False, verbose=False):
    polys, _ = make(height, chambers=chambers, verbose=verbose)
    with path.open(encoding="ascii") as stream:
        for index, (expected, observed) in enumerate(zip_longest(tsv_lines(polys), stream)):
            if expected != observed:
                raise ArithmeticError(f"{path} differs at TSV line {index + 1}")
    print(f"All {len(polys)} primitive operator polynomials agree at height {height}.")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("height", type=int)
    parser.add_argument("path", nargs="?", type=Path, help="existing operator TSV to check")
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--chambers", action="store_true", help="use the independent ordinary chambers")
    source.add_argument("--projected", action="store_false", dest="chambers",
                        help="use the signed rank-integral projection (default)")
    parser.set_defaults(chambers=False)
    output = parser.add_mutually_exclusive_group()
    output.add_argument("--check", type=Path, metavar="TSV", help="verify an existing operator")
    output.add_argument("--write", type=Path, metavar="TSV", help="write the primitive operator")
    output.add_argument("--emit", nargs="?", const="-", metavar="TSV", help="emit TSV to stdout or a file")
    parser.add_argument("--verbose", action="store_true", help="show factor degrees on stderr")
    args = parser.parse_args()
    if args.height < 1:
        parser.error("the height must be positive")
    if args.path is not None and any(v is not None for v in (args.check, args.write, args.emit)):
        parser.error("use the positional check path or one output option")
    check = args.path or args.check
    if check is not None:
        check_file(args.height, check, chambers=args.chambers, verbose=args.verbose)
        return
    polys, _ = make(args.height, chambers=args.chambers, verbose=args.verbose)
    if args.write is None and args.emit in (None, "-"):
        sys.stdout.writelines(tsv_lines(polys))
    else:
        path = args.write if args.write is not None else Path(args.emit)
        with path.open("w", encoding="ascii", newline="\n") as stream:
            stream.writelines(tsv_lines(polys))


if __name__ == "__main__":
    main()
