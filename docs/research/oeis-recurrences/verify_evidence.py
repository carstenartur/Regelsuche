"""Recompute the forecasts from published model coefficients, then rescore the entire panel."""
import argparse
import csv
from fractions import Fraction
from itertools import takewhile
import json
from math import comb
from pathlib import Path

from prepare_panel import HERE, ROOT


def records(file):
    with file.open() as source:
        return list(csv.DictReader(source, delimiter="\t"))


def numbers(text):
    return list(map(int, text.split(","))) if text != "-" else []


def extend(arm, model, start, prefix):
    if model in ("NO_MATCH", "LIMIT_REACHED"):
        return []
    fields = dict(item.split("=", 1) for item in model.split(";"))
    terms = list(prefix)
    if arm == "differences":
        row = terms
        first = []
        for _ in range(int(fields["degree"]) + 1):
            first.append(row[0])
            row = [b - a for a, b in zip(row, row[1:])]
        assert not any(row)
        return [sum(comb(n, j) * c for j, c in enumerate(first))
                for n in range(len(prefix), len(prefix) + 6)]
    order = int(fields["order"])
    for _ in range(6):
        window = terms[-order:]
        if arm == "constant":
            factors = [Fraction(c) for c in fields["coefficients"].strip("[]").split(",")]
            next_value = sum(c * v for c, v in zip(factors, reversed(window), strict=True))
        elif arm == "polynomial":
            rows = json.loads("[" + fields["rows"] + "]")
            assert len(rows) == order + 1
            n = start + len(terms) - order
            coefficients = [sum(c * n**k for k, c in enumerate(row)) for row in rows]
            if coefficients[-1] == 0:
                break
            next_value = Fraction(-sum(c * v for c, v in zip(coefficients[:-1], window, strict=True)),
                                  coefficients[-1])
        else:
            raise ValueError(arm)
        if next_value.denominator != 1:
            break
        terms.append(int(next_value))
    return terms[len(prefix):]


def verify(evidence, inputs):
    prefixes = {r["case"]: (int(r["first_index"]), numbers(r["prefix"])) for r in records(inputs / "prefixes.tsv")}
    forecasts = {}
    for row in records(evidence / "forecasts.tsv"):
        key = row["case"], row["arm"]
        assert key not in forecasts
        predicted = extend(row["arm"], row["model"], *prefixes[row["case"]])
        assert predicted == numbers(row["predicted"]), key
        forecasts[key] = predicted
    answers = {r["case"]: numbers(r["suffix"]) for r in records(inputs / "answers.tsv")}
    observed = {}
    for row in records(evidence / "scores.tsv"):
        key = row["case"], row["arm"]
        assert key not in observed
        observed[key] = row["status"], int(row["correct_initial_steps"])
    arms = ("constant", "differences", "polynomial")
    assert {(case, arm) for case in prefixes for arm in arms} == forecasts.keys() == observed.keys()
    assert answers.keys() == prefixes.keys() and len(answers) == 16
    for key, values in forecasts.items():
        suffix = answers[key[0]]
        correct = sum(1 for _ in takewhile(lambda pair: pair[0] == pair[1], zip(values, suffix)))
        status = "ABSTAIN" if len(values) < len(suffix) else "EXACT" if values == suffix else "WRONG"
        assert observed[key] == (status, correct), key
    print(f"Verified {len(forecasts)} forecasts and scores over {len(answers)} cases.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=HERE)
    parser.add_argument("--inputs", type=Path, default=ROOT / "regelsuche-discovery-sdk/src/test/resources/oeis-recurrences")
    args = parser.parse_args()
    verify(args.evidence, args.inputs)
