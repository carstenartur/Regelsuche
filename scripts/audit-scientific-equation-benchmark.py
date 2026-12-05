#!/usr/bin/env python3
"""Independently certify frozen LSR-Transform predictions, on the observed input sign domains."""
import argparse
import ast
import csv
import operator
import re
import runpy
import signal
from collections import Counter
from pathlib import Path

import numpy as np
import pyarrow.parquet as pq
import sympy as sp


OPERATIONS = {ast.Add: operator.add, ast.Sub: operator.sub, ast.Mult: operator.mul,
              ast.Div: operator.truediv, ast.Pow: operator.pow}
FUNCTIONS = {name: getattr(sp, name) for name in
             ("sin", "cos", "tan", "tanh", "asin", "acos", "atan", "sqrt", "exp", "log", "Abs", "sign")}


def expression(text, symbols):
    # Substitute identifiers before parsing (source names can collide with language keywords).
    keys = {name: f"column_{i}" for i, name in enumerate(symbols)}
    text = re.sub(r"\b\w+\b", lambda m: keys.get(m.group(), m.group()), text.replace("^", "**"))
    names = {keys[key]: value for key, value in symbols.items()}
    names.update(pi=sp.pi, e=sp.E)

    def convert(node):
        if isinstance(node, ast.Name):
            return names[node.id]
        if isinstance(node, ast.Constant) and type(node.value) in (int, float):
            return sp.Rational(ast.get_source_segment(text, node))
        if isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.UAdd, ast.USub)):
            value = convert(node.operand)
            return -value if isinstance(node.op, ast.USub) else value
        if isinstance(node, ast.BinOp) and type(node.op) in OPERATIONS:
            return OPERATIONS[type(node.op)](convert(node.left), convert(node.right))
        if (isinstance(node, ast.Call) and isinstance(node.func, ast.Name)
                and len(node.args) == 1 and not node.keywords):
            return FUNCTIONS[node.func.id](convert(node.args[0]))
        raise ValueError("unsupported expression syntax")
    return convert(ast.parse(text, mode="eval").body)


def certify(names, signs, reference, frozen):
    variables = [sp.Symbol(f"v{i}", **{domain: True}) for i, domain in enumerate(signs)]
    ref = expression(reference, dict(zip(names, variables, strict=True)))
    pred = expression(frozen, {f"x{i}": variable for i, variable in enumerate(variables)})
    if ref == pred:
        return "identity", "1", ""
    if pred == 0:
        return "unconfirmed", "", ""
    ratio = sp.simplify(sp.cancel(ref / pred))
    if ratio.is_real is True and ratio.is_finite is True and ratio.is_zero is False and not ratio.free_symbols:
        return ("identity" if ratio == 1 else "proportional"), str(ratio), ""
    return "unconfirmed", "", ""


def selected_tsv(path, variant, split=None):
    selected = {}
    with path.open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            if row["variant"] != variant or row["subset"] != "lsr_transform":
                continue
            if split is not None and row["split"] != split:
                continue
            if row["task"] in selected:
                raise ValueError(f"duplicate Transform row for {row['task']}")
            selected[row["task"]] = row
    return selected


def timeout(_signum, _frame):
    raise TimeoutError("symbolic time budget exceeded")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--data-dir", type=Path, required=True, help="Public dataset export at the pinned revision")
    parser.add_argument("--models", type=Path, required=True, help="models.tsv with frozen expressions")
    parser.add_argument("--scores", type=Path, required=True, help="scores.tsv with strict ID pass/fail")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--variant", default="full")
    parser.add_argument("--seconds", type=int, default=4, help="Per-case POSIX algebra time limit")
    args = parser.parse_args()
    if args.seconds < 1:
        parser.error("positive per-case time limit required")
    models = selected_tsv(args.models, args.variant)
    scores = selected_tsv(args.scores, args.variant, "ID")
    if len(models) != 111 or models.keys() != scores.keys():
        raise ValueError("require one matching model and ID score for every Transform task")
    helper = runpy.run_path(str(Path(__file__).with_name("prepare-scientific-equation-benchmark.py")))
    rows = []
    seen = set()
    signal.signal(signal.SIGALRM, timeout)
    for path in helper["checked_shards"](args.data_dir):
        if path.parent.name != "lsr_transform" and not path.name.startswith("lsr_transform_"):
            continue
        for batch in pq.ParquetFile(path).iter_batches(batch_size=1, columns=[
                "instance_id", "input_vars", "gt_expression", "train_input", "test_input"]):
            task = batch.column("instance_id")[0].as_py()
            if task in seen:
                raise ValueError(f"duplicate reference {task}")
            seen.add(task)
            status, ratio, notes, signs = "outside_numerical_screen", "", "", []
            if scores[task]["pass10"].lower() in ("1", "true"):
                names = batch.column("input_vars")[0].as_py()
                train, test = (helper["as_matrix"](batch.column(key)[0]) for key in ("train_input", "test_input"))
                for i in range(len(names)):
                    parts = train[:, i], test[:, i]
                    signs.append("positive" if all(np.all(col > 0) for col in parts)
                                 else "negative" if all(np.all(col < 0) for col in parts) else "real")
                signal.alarm(args.seconds)
                try:
                    status, ratio, notes = certify(names, signs, batch.column("gt_expression")[0].as_py(),
                                                   models[task]["expression"])
                except (TimeoutError, SyntaxError, KeyError, ValueError, ArithmeticError) as exc:
                    status, ratio, notes = "unconfirmed", "", str(exc)
                finally:
                    signal.alarm(0)
            rows.append((task, args.variant, status, ratio, " ".join(signs), notes))
    if seen != models.keys():
        raise ValueError("reference and candidate task IDs differ")
    with args.output.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(("task", "variant", "status", "reference_over_prediction", "input_assumptions", "detail"))
        writer.writerows(sorted(rows))
    print(dict(Counter(row[2] for row in rows)))


if __name__ == "__main__":
    main()
