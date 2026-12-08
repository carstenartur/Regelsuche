"""Verify the factorization and minimality for the sequence defined by the eight-row candidate."""
import argparse
from functools import reduce
from math import prod
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import verify_seven_structure as algebra


INITIAL = (1, 1, 128, 195025, 1546100352, 40820345224064)


def factor(row):
    """Shift quotient of sign^n (8n)! / product((a n)!) times a rational gauge."""
    sign = int(row["sign"])
    parts = tuple(map(int, row["partition"].split(",")))
    algebra.require(sign in (-1, 1) and sum(parts) == 8 and all(a > 0 for a in parts), "signed partition")
    def rising(k):
        return prod((k * algebra.X + j for j in range(1, k + 1)), start=algebra.ONE)
    hypergeometric = algebra.ratio(sign * rising(8), prod(map(rising, parts), start=algebra.ONE))
    u = algebra.polynomial(row["gauge_numerator_constant_first"])
    v = algebra.polynomial(row["gauge_denominator_constant_first"])
    return algebra.times(hypergeometric, algebra.ratio(u.shift(1)*v, v.shift(1)*u))


def second_elementary_solution(operator):
    """The gauge vanishes at n=2; divide only by the unsigned, nonzero multinomial."""
    x = algebra.X
    rising = lambda k: prod((k*x+j for j in range(1, k+1)), start=algebra.ONE)
    step = algebra.ratio(-rising(8), rising(5)*rising(3))
    weight = (algebra.ONE, algebra.ONE)
    result = (algebra.ZERO, algebra.ONE)
    for i, p in enumerate(operator):
        gauge = algebra.ratio(x+i-2, 8*(x+i)-1)
        a, b = algebra.times(weight, gauge)
        result = algebra.minus(result, (-p*a, b))
        weight = algebra.times(weight, algebra.forward(step, i))
    algebra.require(result[0].is_zero, "second elementary solution")


def obstruction_table(factors):
    """Try to express each layer in the later layers. Record each exact rational obstruction."""
    evidence = []
    for i in reversed(range(len(factors) - 1)):
        target = (algebra.ONE, algebra.ONE)
        for j in range(i + 1, len(factors)):
            solution, den_degree, residual_degree = algebra.rational_solution(factors[i], factors[j], target)
            evidence.append((i+1, j+1, den_degree, None if solution else int(residual_degree)))
            if solution is None:
                break
            numerator, denominator = algebra.forward(solution)
            target = (-numerator, denominator)
        else:
            raise ArithmeticError(f"all rational equations were soluble for layer {i}")
    return evidence


def verify(directory):
    rows = algebra.table(directory, "eight-operator.tsv")
    algebra.require([int(row["lag"]) for row in rows] == list(range(7)), "operator shifts")
    operator = [algebra.polynomial(row["coefficients_constant_first"]) for row in rows]
    stored = algebra.table(directory, "eight-factors.tsv")
    algebra.require([int(row["factor_right_to_left"]) for row in stored] == list(range(1, 7)), "factor order")
    factors = list(map(factor, stored))
    algebra.require([p.degree() for p in operator] == [147]*7, "polynomial degrees")
    algebra.require(reduce(algebra.sp.Poly.gcd, operator).is_one, "common polynomial factor")
    algebra.require(algebra.constant_sign_on_positive_integers(operator[-1]), "leading coefficient root")
    algebra.require(all(algebra.constant_sign_on_positive_integers(p) for q in factors for p in q),
                    "factor singularities on positive widths")
    product = algebra.ore_product(factors)
    algebra.require(algebra.normalizes_to(operator, product), "noncommutative factorization")
    algebra.require(not algebra.normalizes_to([operator[0]+algebra.ONE, *operator[1:]], product),
                    "unit change of the operator escaped detection")

    second_elementary_solution(operator)

    values = list(map(algebra.sp.Integer, INITIAL))
    for q in factors[:-1]:
        values = [values[j+1] - algebra.at(q, j+1)*values[j] for j in range(len(values)-1)]
    algebra.require(values == [algebra.sp.Rational(60736450288609757910156431141649956, 17495671335533426099)],
                    "terminal layer initial value")
    expected = [(5,6,184,534), (4,5,128,370), (3,4,77,None), (3,5,121,325),
                (2,3,35,103), (1,2,15,None), (1,3,35,96)]
    algebra.require(obstruction_table(factors) == expected, "incomplete rational independence certificate")
    print("Six exact Ore factors. The initialized formal sequence has minimal order 6 and degree 147 at order 6.")
    print("The nonzero terminal layer and five exact obstructions prove independence. The operator mutation was rejected.")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("directory", type=Path, nargs="?", default=HERE)
    verify(cli.parse_args().directory)
