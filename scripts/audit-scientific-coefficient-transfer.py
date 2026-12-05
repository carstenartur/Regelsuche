#!/usr/bin/env python3
"""Audit exact coefficient constraints in the ScientificCoefficientTransferTest TSV export."""
import argparse
import csv
from functools import lru_cache
import runpy
from pathlib import Path

import sympy as sp

# The same exact-decimal parser as the Transform structural audit.
parse_expression = runpy.run_path(
    str(Path(__file__).with_name("audit-scientific-equation-benchmark.py"))
)["expression"]

x, y, z, w, sine = sp.symbols("x y z w sine", real=True)
VARIABLES = {f"x{i}": symbol for i, symbol in enumerate((x, y, z, w))}
# For each case: required numerator and denominator monomials, then exact coefficient ratios.
# Each constraint (side, a, b, r) requires nonzero coeff(b) and coeff(a) == r*coeff(b).
# The C-series lists false equalities suspected under overly aggressive simplification.
CASES = {
    "A1": ([x, y, z], [1], [(0, y, x, 2)]),
    "A2": ([x, y, z, w], [1], [(0, y, x, -3), (0, w, z, sp.Rational(1, 2))]),
    "A3": ([x*y, y**2, z], [1], [(0, y**2, x*y, -sp.Rational(1, 4))]),
    "A4": ([sine, y, z], [1], [(0, y, sine, -2)]),
    "A5": ([x, y, z], [1], [(0, y, x, 2)]),
    "R1": ([x, y], [1, x**2, y**2], [(0, y, x, 2), (1, x**2, 1, sp.Rational(1, 2)),
                                          (1, y**2, 1, sp.Rational(3, 2))]),
    "R2": ([x**2, y**2], [x, y], [(0, y**2, x**2, 3), (1, x, y, 2)]),
    "R3": ([1, x**2, y**2], [1, x**2], [(0, x**2, 1, sp.Rational(2, 3)), (0, y**2, 1, 1),
                                            (1, x**2, 1, sp.Rational(3, 2))]),
    "R4": ([x, y], [1, x**2, y**2], [(0, y, x, 2), (1, y**2, x**2, 3)]),
    "C1": ([x, y, z], [1], [(0, y, x, 2)]),
    "C2": ([x, y, z], [1], []),
    "C3": ([x, y], [1, x**2, y**2], [(0, y, x, 2), (1, x**2, 1, sp.Rational(1, 2))]),
    "C4": ([x, y, z], [1], [(0, y, x, 2)]),
    "C5": ([1, x, y, z], [1], []),
}


def polynomial(expr):
    return sp.Poly(expr, x, y, z, w, sine)


def exponent(monomial):
    return polynomial(monomial).monoms()[0]


def small_ratio_between_any(coefficients):
    for i, a in enumerate(coefficients):
        for b in coefficients[i + 1:]:
            ratio = a / b
            if ratio.is_Rational and abs(ratio.p) <= 8 and ratio.q <= 8:
                return True
    return False


def audit(case, expression):
    numerator, denominator, constraints = CASES[case]
    modeled = expression.subs(sp.sin(x), sine)
    if case == "R3":
        # The numerical checks separately exercise the negative root branch.
        modeled = modeled**2
    try:
        sides = [dict(polynomial(part).terms()) for part in sp.fraction(sp.cancel(modeled))]
    except (sp.PolynomialError, TypeError):
        return False, False, False, 0
    support = all(set(side) == {exponent(term) for term in terms}
                  for side, terms in zip(sides, (numerator, denominator), strict=True))
    equalities = [sides[side].get(exponent(b), 0) != 0 and
                  sides[side].get(exponent(a), 0) == ratio * sides[side][exponent(b)]
                  for side, a, b, ratio in constraints]
    exact = not case.startswith("C") and support and all(equalities)
    false_constraint = case in {"C1", "C3", "C4"} and any(equalities)
    if case == "C2" and support:
        false_constraint = small_ratio_between_any(list(sides[0].values()))
    if case == "C5":
        false_constraint = set(sides[0]) == {exponent(m) for m in (x, y, z)} and set(sides[1]) == {exponent(1)}
    return support, exact, false_constraint, sum(equalities)


@lru_cache(maxsize=4096)
def check_expression(case, expression):
    return audit(case, parse_expression(expression, VARIABLES))


def check_comparisons(source):
    """Check the validated proposal set as distinct from the two selected formulas."""
    recovered = set()
    false_controls = set()
    compatible = {case: set() for case in CASES}
    with source.open(encoding="utf-8") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            if row["within_interior"] == row["within_edge"] == "true":
                case = row["case"]
                expression = row["restricted"]
                if expression in compatible[case]:
                    continue
                compatible[case].add(expression)
                _, exact, spurious, _ = check_expression(case, expression)
                if exact:
                    recovered.add(row["case"])
                if spurious:
                    false_controls.add(row["case"])
    for case, candidates in compatible.items():
        observed = case in false_controls if case.startswith("C") else case in recovered
        label = "spurious constraint" if case.startswith("C") else "complete relation"
        print(f"{case}: {len(candidates)} distinct compatible formulas; {label}={observed}")
    print(f"compatible candidates: {len(recovered)}/9 complete relations, "
          f"{len(false_controls)}/5 controls with a spurious constraint")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--predictions", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--comparisons", type=Path, help="Optional paired-comparisons TSV from the SDK test")
    args = parser.parse_args()
    with args.predictions.open(encoding="utf-8") as source:
        rows = list(csv.DictReader(source, delimiter="\t"))
    variants = ("best", "parsimonious")
    expected = {(case, selection) for case in CASES for selection in variants}
    actual = {(r["case"], r["selection"]) for r in rows}
    if expected != actual or len(rows) != len(expected):
        raise ValueError("Expected one result per case and selection")
    metrics = ("support", "complete_relation", "spurious_relation", "exact_equations")
    for row in rows:
        fit_rows = sum(int(row[column]) for column in ("fit", "interior", "edge"))
        if fit_rows != 720:
            raise ValueError("Invalid training sample size")
        result = check_expression(row["case"], row["expression"])
        row.update(zip(metrics, result, strict=True))
    with args.output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0].keys(), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)
    for selection in variants:
        subset = [row for row in rows if row["selection"] == selection]
        exact = sum(row["complete_relation"] for row in subset)
        spurious = sum(row["spurious_relation"] for row in subset)
        print(f"{selection}: {exact}/9 complete relations, {spurious}/5 controls with a spurious constraint")

    if args.comparisons:
        check_comparisons(args.comparisons)


if __name__ == "__main__":
    main()
