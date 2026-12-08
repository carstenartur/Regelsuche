"""Score frozen outputs with the pinned ERBench implementation, then diagnose strict identity and extrapolation."""
import argparse
import csv
import json
import signal
from pathlib import Path

import numpy as np
import sympy as sp

from equations import expression, parse_formula, predict, submission_expression
from external import matrix
from prepare import upstream

def classify(ref, pred):
    if ref == pred:
        return "identity"
    difference = sp.simplify(ref - pred)
    if difference == 0:
        return "identity"
    if not difference.free_symbols and difference.is_real and difference.is_finite:
        return "offset"
    if pred != 0:
        ratio = sp.simplify(ref / pred)
        if not ratio.free_symbols and ratio.is_real and ratio.is_finite and ratio.is_zero is False:
            return "scale"
    return "unconfirmed"


def timeout(_sig, _frame):
    raise TimeoutError()


def score(row, entry, x, y, recovery):
    result = dict(task=entry["task"], family=entry["family"][:16], seed=entry["seed"], **row,
                  recovery=0, relation="unconfirmed", extrapolation=0, diagnostic="")
    if row["status"] != "ok":
        return result
    try:
        text = submission_expression(row["expression"], x.shape[1])
        result["expression"] = text
        pred = sp.sympify(text)
        ref = expression(entry["expression"], x.shape[1])
    except (ValueError, SyntaxError, KeyError, TypeError) as err:
        result.update(status="invalid", diagnostic=str(err))
        return result
    # Evaluate as written, to retain removable singularities in the submitted numeric formula.
    try:
        with np.errstate(all="ignore"):
            yp = predict(text, x)
            result["extrapolation"] = int(np.isrealobj(yp) and np.isfinite(yp).all()
                                          and np.all(np.abs(yp - y) <= 1e-8 + 1e-6*np.abs(y)))
    except (ValueError, TypeError, ArithmeticError) as err:
        result["diagnostic"] = str(err)
    try:
        signal.alarm(10)
        result["recovery"] = int(bool(recovery(ref, pred, x)))
    except Exception as err:
        result.update(diagnostic="official metric: " + type(err).__name__)
    finally:
        signal.alarm(0)
    try:
        signal.alarm(4)
        result["relation"] = classify(expression(entry["expression"], x.shape[1], True),
                                      expression(text, x.shape[1], True))
    except (TimeoutError, MemoryError, ValueError, TypeError, ArithmeticError) as err:
        result["diagnostic"] += " identity: " + type(err).__name__
    finally:
        signal.alarm(0)
    return result


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("source", type=Path)
    p.add_argument("scoring", type=Path)
    p.add_argument("models", type=Path)
    p.add_argument("output", type=Path)
    args = p.parse_args()
    upstream(args.source)
    from metrics import recovery
    manifest = json.loads((args.scoring / "manifest.json").read_text())
    with args.models.open() as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    if len(rows) != len(manifest) or {r["id"] for r in rows} != manifest.keys():
        raise ValueError("missing, duplicate or extraneous frozen prediction")
    signal.signal(signal.SIGALRM, timeout)
    with args.output.open("x", newline="") as file:
        out = None
        for row in rows:
            entry = manifest[row["id"]]
            if entry["train_sha256"] != row["train_sha256"]:
                raise ValueError("input mismatch")
            x, y = matrix(args.scoring / (row["id"] + ".bin"))
            result = score(row, entry, x, y, recovery)
            if out is None:
                out = csv.DictWriter(file, fieldnames=result.keys(), delimiter="\t", lineterminator="\n")
                out.writeheader()
            if not result["diagnostic"]:
                result["diagnostic"] = "-"
            out.writerow(result)
            file.flush()


if __name__ == "__main__":
    main()
