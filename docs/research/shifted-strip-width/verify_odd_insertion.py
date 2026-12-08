"""Odd-height tableau counts from the weighted Pfaffian at the preceding even height."""
import argparse
from functools import lru_cache
from itertools import product
from math import comb, factorial, lcm, prod


def signed_pairs(vertices):
    if not vertices:
        yield 1, ()
        return
    first, *others = vertices
    for j, partner in enumerate(others):
        for sign, rest in signed_pairs(others[:j]+others[j+1:]):
            yield (-1)**j*sign, ((first, partner),) + rest


def count(rows, n):
    if rows < 3 or rows % 2 == 0 or n < 1:
        raise ValueError("use an odd height at least three and a positive width")
    if n == 1:
        return 1
    even = rows - 1
    pairs = even // 2
    centre = comb(2*n-2, n-1)
    weights = [centre] + [2*(-1)**r*comb(2*n-2,n-1-r) for r in range(1,n)]
    max_power = pairs*(n-1)
    scales, base, inserted = [], [], []
    for h in range(1, even+1):
        highest = 0 if h == even else max_power
        scale = lcm(*(h*n+r for r in range(highest+1)),
                    *((h+1)*n+r for r in range(highest+1)))
        scales.append(scale)
        base.append([h*n*scale//(h*n+r) for r in range(highest+1)])
        inserted.append([h*n*scale//((h+1)*n+r) for r in range(highest+1)])
    total = 0
    for sign, edges in signed_pairs(list(range(even))):
        cuts = [[j for j,(a,b) in enumerate(edges) if a <= h < b] for h in range(even)]
        for powers in product(range(n), repeat=pairs):
            prefix, alternate, direction = 1, 0, 1
            for cut, normal, shifted in zip(cuts, base, inserted):
                exponent = sum(powers[j] for j in cut)
                alternate = shifted[exponent]*(alternate + direction*prefix)
                prefix *= normal[exponent]
                direction = -direction
            total += sign*prod(weights[r] for r in powers)*(prefix+2*alternate)
    integer, remainder = divmod(factorial(rows*n)*total,
            factorial(even)*factorial(n)**rows*centre**pairs*prod(scales))
    if remainder:
        raise ArithmeticError("weighted source yielded a noninteger")
    return integer


def literal(rows, width):
    """Count topological sorts by directly appending the next legal row entry."""
    @lru_cache(maxsize=None)
    def visit(filled):
        if all(x == width for x in filled):
            return 1
        total = 0
        for row, number in enumerate(filled):
            if number < width and (row == 0 or filled[row-1] >= min(width, number+2)):
                total += visit(filled[:row]+(number+1,)+filled[row+1:])
        return total
    return visit((0,)*rows)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("rows", type=int, nargs="?")
    cli.add_argument("width", type=int, nargs="?")
    args = cli.parse_args()
    if args.rows is None and args.width is None:
        for rows in (3,5,7,9):
            for width in range(1,7):
                if count(rows,width) != literal(rows,width):
                    raise ArithmeticError(f"mismatch at {rows} rows and width {width}")
        print("All 24 exact odd-height counts agree with the direct tableau enumeration.")
    elif args.rows is not None and args.width is not None:
        print(count(args.rows,args.width))
    else:
        cli.error("specify both rows and width, or neither")
