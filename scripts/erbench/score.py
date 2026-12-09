"""Score frozen outputs with the pinned ERBench implementation, then diagnose strict identity and extrapolation."""
import argparse
import ast
import csv
import json
import operator
import signal
from pathlib import Path

import numpy as np
import sympy as sp

from external import matrix
from prepare import upstream

FUNCTIONS = {k: getattr(sp, k) for k in ("sin", "cos", "tan", "log", "exp", "sqrt", "tanh",
                                          "sinh", "cosh", "asinh", "acosh", "atan", "Abs", "cot", "sign")}
FUNCTIONS.update(abs=sp.Abs, log1p=lambda x: sp.log(1+x), expm1=lambda x: sp.exp(x)-1)


OPS = {ast.Add: operator.add, ast.Sub: operator.sub, ast.Mult: operator.mul,
       ast.Div: operator.truediv, ast.Pow: operator.pow}


def parse_formula(text, names, functions, number):
    text = text.strip().replace("^", "**")

    def read(node):
        if isinstance(node, ast.Constant) and type(node.value) in (int, float):
            return number(ast.get_source_segment(text, node))
        if isinstance(node, ast.Name) and node.id in names:
            return names[node.id]
        if isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.USub, ast.UAdd)):
            value = read(node.operand)
            return -value if isinstance(node.op, ast.USub) else value
        if isinstance(node, ast.BinOp) and type(node.op) in OPS:
            return OPS[type(node.op)](read(node.left), read(node.right))
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name) and not node.keywords:
            if node.func.id in functions and 1 <= len(node.args) <= 2:
                return functions[node.func.id](*(read(arg) for arg in node.args))
        raise ValueError("unsupported operation, literal or column")

    return read(ast.parse(text, mode="eval").body)


def expression(text, width, exact=False):
    names = {f"x_{i}": sp.Symbol(f"x_{i}") for i in range(width)}
    names.update(pi=sp.pi, E=sp.E)
    value = parse_formula(text, names, FUNCTIONS, sp.Rational if exact else sp.sympify)
    if not isinstance(value, sp.Expr) or value.has(sp.nan, sp.zoo, sp.oo, -sp.oo) or value.is_real is False:
        raise ValueError("expression is not a finite real scalar on any valid input")
    return value


def submission_expression(text, width):
    """Expand SDK function aliases without cancelling any factors or domain restrictions."""
    expression(text, width)
    original = text.strip().replace("^", "**")
    def emit(node):
        if isinstance(node, (ast.Name, ast.Constant)):
            return ast.get_source_segment(original, node)
        if isinstance(node, ast.UnaryOp):
            return "(" + ("-" if isinstance(node.op, ast.USub) else "+") + emit(node.operand) + ")"
        if isinstance(node, ast.BinOp):
            op = {ast.Add:"+", ast.Sub:"-", ast.Mult:"*", ast.Div:"/", ast.Pow:"**"}[type(node.op)]
            return "(" + emit(node.left) + op + emit(node.right) + ")"
        args = [emit(a) for a in node.args]
        if node.func.id == "log1p":
            return "log(1+(" + args[0] + "))"
        if node.func.id == "expm1":
            return "(exp(" + args[0] + ")-1)"
        name = "Abs" if node.func.id == "abs" else node.func.id
        return name + "(" + ",".join(args) + ")"
    return emit(ast.parse(original, mode="eval").body)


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


def strict_extrapolation(text, x, y):
    # Evaluate as written, to retain removable singularities in the submitted numeric formula.
    variables = {f"x_{i}": x[:, i] for i in range(x.shape[1])}
    functions = {k: getattr(np, k) for k in ("sin","cos","tan","log","exp","sqrt","tanh","sinh","cosh",
                                               "arcsinh","arccosh","arctan","abs","sign","log1p","expm1")}
    functions.update(Abs=np.abs, asinh=np.arcsinh, acosh=np.arccosh, atan=np.arctan,
                     cot=lambda a: 1 / np.tan(a),
                     log=lambda a, base=None: np.log(a) if base is None else np.log(a)/np.log(base))
    variables.update(pi=np.pi, E=np.e)
    with np.errstate(all="ignore"):
        yp = np.broadcast_to(parse_formula(text, variables, functions, np.float64), y.shape)
        return bool(np.isrealobj(yp) and np.isfinite(yp).all() and np.all(np.abs(yp - y) <= 1e-8 + 1e-6*np.abs(y)))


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
    try:
        result["extrapolation"] = int(strict_extrapolation(text, x, y))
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
