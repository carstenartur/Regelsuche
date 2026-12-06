#!/usr/bin/env python3
"""Score a frozen selection against LSR-Transform for a matched two-engine comparison.

Algebraic certificates apply on the common real defined domain under the observed input
sign assumptions. Fitted decimal coefficients are exact decimal literals in this audit.
A numerical witness and a proof of algebraic inequivalence are deliberately separate.
"""
import argparse
import ast
import csv
import hashlib
from pathlib import Path
import runpy

import numpy as np
import pyarrow.parquet as pq
import sympy as sp


HERE = Path(__file__).resolve().parent
PARSER = runpy.run_path(str(HERE / "audit-scientific-equation-benchmark.py"))
PARSER["FUNCTIONS"].update(abs=sp.Abs, sinh=sp.sinh, cosh=sp.cosh, asinh=sp.asinh,
                           acosh=sp.acosh, atan=sp.atan, log1p=lambda v: sp.log(1 + v),
                           expm1=lambda v: sp.exp(v) - 1)
PREP = runpy.run_path(str(HERE / "prepare-scientific-equation-benchmark.py"))
BOUNDS = runpy.run_path(str(HERE / "audit-scientific-beam-structure.py"))


def trial_models(path, count):
    with path.open() as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    models = {r["task"]: r for r in rows}
    if len(models) != count or len(rows) != len(models):
        raise ValueError("expected exactly 111 unique frozen models")
    return models


def property_of_ratio(ratio):
    if not ratio.free_symbols and ratio.is_finite and ratio.is_real and ratio.is_zero is False:
        return ("identity" if ratio == 1 else "proportional"), str(ratio), ""
    return None


def algebra(reference, prediction, variables, points):
    if prediction == reference:
        return "identity", "1", ""
    if prediction == 0:
        if reference.is_zero is False:
            return "not_proportional_proven", "", "zero prediction and nonzero reference"
        for raw in points:
            subs = dict(zip(variables, (sp.Rational(v) for v in raw), strict=True))
            exact = reference.subs(subs)
            if exact.is_real and exact.is_finite and exact.is_zero is False:
                return "not_proportional_proven", "", "zero prediction; exact in-domain reference is nonzero"
            value = reference.evalf(45, subs=subs)
            if value.is_real and value.is_finite and value.is_zero is False:
                return "not_proportional_numeric_witness", "", f"zero prediction; reference {value:.15g}"
        return "unconfirmed", "", "zero prediction"
    if reference == 0 and prediction.is_zero is False:
        return "not_proportional_proven", "", "zero reference and nonzero prediction"
    ratio = reference / prediction
    result = property_of_ratio(ratio)
    if result is not None:
        return result
    if ratio.is_rational_function(*variables):
        ratio = sp.cancel(ratio)
        result = property_of_ratio(ratio)
        if result is not None:
            return result
        if ratio.free_symbols or ratio.is_zero is True:
            return "not_proportional_proven", "", "nonconstant or zero reduced rational quotient"
        return "unconfirmed", "", "constant quotient lacks valid nonzero real value"
    # Evaluate the analytical expressions on exact dyadic inputs from training. No measured
    # targets are used. The witness is high-precision numerical evidence, not an algebraic proof.
    values = []
    for raw in points:
        subs = dict(zip(variables, (sp.Rational(v) for v in raw), strict=True))
        value = ratio.evalf(45, subs=subs)
        if not (value.is_real and value.is_finite):
            continue
        values.append(value)
        if len(values) > 1 and abs(values[0] - value) > sp.Float("1e-20") * max(abs(values[0]), abs(value)):
            return "not_proportional_numeric_witness", "", f"ratios {values[0]:.15g} and {value:.15g}"
    result = property_of_ratio(sp.simplify(sp.cancel(ratio)))
    return result or ("unconfirmed", "", "symbolic reduction inconclusive")


def certify(names, domains, target, candidate, points):
    variables = [sp.Symbol(f"x{i}", **{domain: True}) for i, domain in enumerate(domains)]
    ref = PARSER["expression"](target, dict(zip(names, variables, strict=True)))
    pred = PARSER["expression"](candidate, {str(v): v for v in variables})
    return algebra(ref, pred, variables, points)


def native_pysr_expression(text, variables):
    # Validate the frozen operator tree before handing it to the engine's SymPy parser.
    from pysr.export_numpy import sympy2numpy
    from pysr.export_sympy import create_sympy_symbols, pysr2sympy
    names = [str(v) for v in variables]
    safe = set(names) | {"square", "sqrt", "sin", "cos", "exp", "log", "pow"}
    tree = ast.parse(text.replace("^", "**"), mode="eval")
    for node in ast.walk(tree):
        if isinstance(node, ast.Name) and node.id not in safe:
            raise ValueError(f"unknown operator {node.id}")
        if isinstance(node, ast.Constant) and type(node.value) not in (int, float):
            raise ValueError("invalid literal")
        if not isinstance(node, (ast.Expression, ast.BinOp, ast.UnaryOp, ast.UAdd, ast.USub, ast.Add,
                                 ast.Sub, ast.Mult, ast.Div, ast.Pow, ast.Constant, ast.Load, ast.Name, ast.Call)):
            raise ValueError("unsupported PySR formula syntax")
        if isinstance(node, ast.Call) and not isinstance(node.func, ast.Name):
            raise ValueError("only named operators supported")
    eq = pysr2sympy(text, feature_names_in=names)
    return sympy2numpy(eq, create_sympy_symbols(names))


def verify_native_selection(models, folds, data):
    """Replay every stored PySR training-fold score with the engine's native predictor."""
    fit = runpy.run_path(str(HERE / "compare-scientific-pysr.py"))
    with folds.open() as stream:
        indices = {r["task"]: r for r in csv.DictReader(stream, delimiter="\t")}
    for task, row in models.items():
        x, y = fit["matrix"](data / "train" / (task + ".bin"))
        predict = native_pysr_expression(row["native_expression"], [f"x{i}" for i in range(x.shape[1])])
        scores = [32 * np.spacing(1.)]
        for key in ("interior_rows", "edge_rows"):
            rows = np.fromstring(indices[task][key], sep=",", dtype=int)
            with np.errstate(all="ignore"):
                scores.append(fit["tail"](predict(x[rows]), y[rows]))
        if max(scores) != float(row["relative_tail"]):
            raise ValueError(f"native validation score changed on replay of {task}")


def strict_score(path, expression, native_expression=None):
    raw = path.read_bytes()
    n, d = np.frombuffer(raw[:8], dtype=">u4")
    arr = np.frombuffer(raw[8:], dtype=">f8").reshape(n, d + 1)
    symbols = [sp.Symbol(f"x{i}", real=True) for i in range(d)]
    try:
        with np.errstate(all="ignore"):
            if native_expression is not None:
                predicted = native_pysr_expression(native_expression, symbols)(arr[:, :-1])
            else:
                expr = PARSER["expression"](expression, {str(v): v for v in symbols})
                predicted = sp.lambdify(symbols, expr, modules="numpy", cse=True)(*arr[:, :-1].T)
            pred = np.broadcast_to(np.asarray(predicted, dtype=float), (n,))
            err = abs(pred - arr[:, -1])
            return int(np.all(np.isfinite(pred) & (err <= .1 * abs(arr[:, -1])))), ""
    except (ValueError, ArithmeticError, KeyError, TypeError, SyntaxError) as exc:
        # Such rows remain in the denominator; if available the native runtime score is preferred.
        return 0, f"{type(exc).__name__}: {exc}"


def references(source):
    cases = {}
    columns = ["instance_id", "input_vars", "gt_expression", "train_input", "test_input"]
    for path in PREP["checked_shards"](source):
        if path.parent.name != "lsr_transform" and not path.name.startswith("lsr_transform_"):
            continue
        for batch in pq.ParquetFile(path).iter_batches(batch_size=1, columns=columns, use_threads=False):
            x, t = (PREP["as_matrix"](batch.column(c)[0]) for c in ("train_input", "test_input"))
            signs = ["positive" if np.all(x[:, j] > 0) and np.all(t[:, j] > 0) else
                     "negative" if np.all(x[:, j] < 0) and np.all(t[:, j] < 0) else "real"
                     for j in range(x.shape[1])]
            points = x[np.linspace(0, len(x) - 1, 3, dtype=int)].astype(float).tolist()
            key = batch.column("instance_id")[0].as_py()
            if key in cases:
                raise ValueError(f"duplicate reference {key}")
            cases[key] = batch.column("input_vars")[0].as_py(), signs, batch.column("gt_expression")[0].as_py(), points
    return cases


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--draw", required=True, type=Path)
    parser.add_argument("--models", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--folds", type=Path, help="replay stored native PySR validation scores before external scoring")
    parser.add_argument("--seconds", type=int, default=4)
    parser.add_argument("--memory-mib", type=int, default=256)
    parser.add_argument("--native-scores", type=Path,
                        help="native Java benchmark evaluations or TSV with task and id_pass")
    parser.add_argument("--sensitivity", action="store_true", help="every tenth of the 111 sorted tasks")
    args = parser.parse_args()
    if args.seconds < 1 or args.memory_mib < 16:
        parser.error("positive resource budgets required")
    models = trial_models(args.models, 12 if args.sensitivity else 111)
    if args.folds:
        verify_native_selection(models, args.folds, args.draw)
    digest = hashlib.sha256(args.models.read_bytes()).hexdigest()
    refs = references(args.source)
    if args.sensitivity:
        refs = {k: refs[k] for k in sorted(refs)[::10]}
    if set(refs) != set(models):
        raise ValueError("test expressions and training selections differ in task coverage")
    native = {}
    if args.native_scores:
        with args.native_scores.open() as stream:
            raw_scores = list(csv.DictReader(stream, delimiter="\t"))
        if raw_scores and "pass10" in raw_scores[0]:
            raw_scores = [{"task": r["task"], "id_pass": r["pass10"]} for r in raw_scores
                          if r["task"] in refs and r["variant"] == "relative" and r["partition"].lower() == "id"]
        native = {row["task"]: int(row["id_pass"]) for row in raw_scores}
        if native.keys() != refs.keys() or len(raw_scores) != len(native) or set(native.values()) - {0, 1}:
            raise ValueError("expected 111 native scores")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    audit = {"certify": certify, "timeout": PARSER["timeout"]}
    with args.out.open("w", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(("task", "id_pass", "algebra", "reference_over_prediction", "signs", "detail",
                         "expression", "fit_seconds", "model_file_sha256"))
        for task, (names, signs, reference, points) in sorted(refs.items()):
            expression = models[task]["expression"]
            if task in native:
                numeric, note = native[task], ""
            else:
                numeric, note = strict_score(args.draw / "id" / (task + ".bin"), expression,
                                             models[task].get("native_expression"))
            result, quotient, detail = BOUNDS["bounded_check"](
                audit, (names, signs, reference, expression, points), args)
            writer.writerow((task, numeric, result, quotient, " ".join(signs), " ".join(filter(None, [detail, note])),
                             expression, models[task]["fit_seconds"], digest))
            stream.flush()


if __name__ == "__main__":
    main()
