#!/usr/bin/env python3
"""Forecast six unseen terms per input with SageMath and ore_algebra.guess.

Reproduce with SageMath 10.10 and ore_algebra commit
a9bce94221c11ae142a0e95e26baa8987783d246 (release metadata 0.5).
Install the package in the Sage environment or put its src directory on
PYTHONPATH, then run: sage -python scripts/sequence_transfer_ore.py inputs.tsv outputs.tsv
"""
import argparse
import csv
import signal
from pathlib import Path

from sage.all import PolynomialRing, QQ, ZZ
from ore_algebra import OreAlgebra, guess


def forecast(terms, algebra):
    # The Ore operator acts on relative positions 0,1,... in this sample.
    # Translating a polynomial by the known first index preserves its degree.
    path = [(r, d) for r in (1, 2) for d in range(3) if (r + 1) * (d + 2) <= len(terms)]
    if not path:
        return "insufficient_terms", []
    try:
        operator = guess(terms, algebra, path=path, order=2, degree=2, ncpus=1, ensure=0, cut=None)
    except ValueError as exc:
        if str(exc) not in {"No relations found.", "not enough terms", "not enough data"}:
            raise
        return "no_relation", []
    order = int(operator.order())
    coefficients = operator.list()
    if not 0 <= order <= 2 or any(p.degree() > 2 for p in coefficients):
        return "outside_bounds", []
    for n in range(len(terms) - order):
        if sum(p(n) * terms[n + j] for j, p in enumerate(coefficients)) != 0:
            return "prefix_mismatch", []
    values = terms.copy()
    for _ in range(6):
        n = len(values) - order
        leading = coefficients[order](n)
        if leading == 0:
            return "singular", []
        residual = sum(coefficients[j](n) * values[n + j] for j in range(order))
        prediction = -QQ(residual) / leading
        if prediction.denominator() != 1:
            return "noninteger", []
        values.append(ZZ(prediction))
    return "forecast", values[-6:]


def timeout(signum, frame):
    raise TimeoutError("ore_algebra guess timed out")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inputs", type=Path)
    parser.add_argument("outputs", type=Path)
    parser.add_argument("--timeout", type=int, default=60, help="wall seconds per case, including rollout")
    args = parser.parse_args()
    if args.timeout < 1:
        parser.error("timeout must be positive")
    signal.signal(signal.SIGALRM, timeout)
    algebra = OreAlgebra(PolynomialRing(QQ, "n"), "Sn")
    with args.inputs.open(encoding="utf-8", newline="") as source, args.outputs.open("w", encoding="utf-8", newline="") as output:
        rows = csv.DictReader(source, delimiter="\t")
        if rows.fieldnames != ["case", "first_index", "prefix"]:
            raise ValueError("expected case, first_index, prefix")
        writer = csv.writer(output, delimiter="\t", lineterminator="\n")
        writer.writerow(("case", "reason", "prediction"))
        for row in rows:
            int(row["first_index"])  # validate the declared relative origin
            terms = [ZZ(value) for value in row["prefix"].split(",")]
            signal.alarm(args.timeout)
            try:
                reason, prediction = forecast(terms, algebra)
            except TimeoutError:
                reason, prediction = "timeout", []
            finally:
                signal.alarm(0)
            writer.writerow((row["case"], reason, ",".join(map(str, prediction)) or "-"))


if __name__ == "__main__":
    main()
