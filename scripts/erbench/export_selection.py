"""Training-only selection from a frozen Regelsuche ranking for ERBench."""
import ast
from dataclasses import dataclass, replace
from fractions import Fraction
import re

import numpy as np
import sympy as sp

from equations import expression, predict, submission_expression


@dataclass(frozen=True)
class Candidate:
    formula: str
    native: np.ndarray


@dataclass(frozen=True)
class Export:
    formula: str
    rank: int
    actions: tuple = ()
    assumptions: tuple = ()


def matches(reference, actual):
    return (reference.shape == actual.shape and np.isfinite(reference).all()
            and np.isfinite(actual).all()
            and np.all(np.abs(actual - reference) <= 1e-8 + 1e-6 * np.abs(reference)))


def deviation(a, b):
    return float(np.max(np.abs(a - b) / np.maximum(np.abs(b), 1e-300)))


def probes(x):
    """Stress observed ranges, permutations and integer axes without using test inputs."""
    rows = x[np.linspace(0, len(x) - 1, min(len(x), 48), dtype=int)]
    lo, hi = x.min(0), x.max(0)
    integer = np.all(x == np.rint(x), axis=0)
    samples = [np.column_stack([np.roll(col, 7*j) for j, col in enumerate(rows.T)])]
    for f in (-1., -.5, .5, 1.):
        p = rows + f * (hi - lo)
        wrong = ((lo >= 0) & (p <= 0)) | ((hi <= 0) & (p >= 0))
        samples.append(np.where(wrong, rows / (1 + abs(f)), p))
    z = np.vstack(samples)
    return np.where(integer, np.rint(z), z)


def risk(text, z, y):
    p = predict(text, z)
    center = np.median(y)
    scale = max(1e-12, np.max(np.abs(y - center)))
    return not np.isfinite(p).all() or np.max(np.abs(p - center)) > 1e6 * scale


class Compact(ast.NodeTransformer):
    """Propose a shorter model, subject to pointwise checks after all edits."""
    def __init__(self, x, infer_sign, shorten):
        self.x, self.infer_sign, self.shorten = x, infer_sign, shorten
        self.assumptions = set()

    def visit_Call(self, node):
        self.generic_visit(node)
        name, a = node.func.id, node.args[0]
        if not isinstance(a, ast.Call) or a.func.id not in ('abs', 'Abs'):
            return node
        if self.infer_sign and name in ('log', 'sqrt'):
            arg = a.args[0]
            if isinstance(arg, ast.Name) and arg.id.startswith('x_'):
                col = self.x[:, int(arg.id[2:])]
                if (len(np.unique(col)) >= 5 and (np.all(col > 0) or np.all(col < 0))
                        and np.min(np.abs(col)) > 1.25 * np.ptp(col)):
                    positive = col[0] > 0
                    self.assumptions.add(arg.id + (' > 0' if positive else ' < 0'))
                    node.args[0] = arg if positive else ast.UnaryOp(ast.USub(), arg)
        if self.shorten and name == 'log1p':
            return ast.Call(ast.Name('log', ast.Load()), [ast.BinOp(ast.Constant(1), ast.Add(), a)], [])
        return node

    def visit_Constant(self, node):
        v = node.value
        if not isinstance(v, float) or not np.isfinite(v):
            return node
        if 0 < v < 1e6:
            q = Fraction(v).limit_denominator(32)
            if q and abs(float(q) - v) <= 1e-11 * v:
                # A repeating decimal is not the measured literal. Preserve its
                # precision unless the fraction already rounds to the same float.
                denominator = q.denominator
                for factor in (2, 5):
                    while denominator % factor == 0:
                        denominator //= factor
                if denominator != 1 and float(q) != v:
                    return node
                return ast.parse(str(q), mode='eval').body
            if abs(v*v - round(v*v)) < 1e-11*v*v and 1 < v*v < 100:
                return ast.parse(f'sqrt({round(v*v)})', mode='eval').body
        return ast.Constant(float(format(v, '.12g'))) if self.shorten else node

    def visit_BinOp(self, node):
        self.generic_visit(node)
        if isinstance(node.op, (ast.Add, ast.Sub)):
            for arg in (node.left, node.right):
                n = arg.operand if isinstance(arg, ast.UnaryOp) else arg
                if isinstance(n, ast.Constant) and abs(n.value) < 1e-11:
                    if arg is node.right:
                        return node.left
                    return node.right if isinstance(node.op, ast.Add) else ast.UnaryOp(ast.USub(), node.right)
        return node


class ExtendPower(ast.NodeTransformer):
    """Propose a real extension of a fitted fractional power. This changes the model."""
    def visit_BinOp(self, node):
        self.generic_visit(node)
        if isinstance(node.op, ast.Pow):
            exp = node.right.operand if isinstance(node.right, ast.UnaryOp) else node.right
            if isinstance(exp, ast.Constant) and isinstance(exp.value, float) and not exp.value.is_integer():
                node.left = ast.Call(ast.Name('Abs', ast.Load()), [node.left], [])
        return node


INVALID = (ArithmeticError, ValueError, SyntaxError, TypeError, KeyError, RecursionError)


def normalize(formula):
    expr = re.sub(r'\bx(\d+)\b', r'x_\1', formula).replace('^', '**')
    return re.sub(r'(?<![.\w])([0-9]+)\.0(?![.\w])', r'\1', expr)


def canonical(text, x):
    # Parse through the SDK allowlist before evaluating the SymPy-normalized tree.
    tree = expression(text, x.shape[1])
    if tree.has(sp.re, sp.im):
        # SymPy can introduce re(x) when canonicalizing Abs(exp(x)).
        tree = tree.xreplace({s: sp.Symbol(s.name, real=True) for s in tree.free_symbols})
    return predict(str(tree), x)


def checked(text, x, native):
    return matches(native, predict(text, x)) and matches(native, canonical(text, x))


def initial(candidates, x):
    for i, candidate in enumerate(candidates):
        try:
            text = submission_expression(normalize(candidate.formula), x.shape[1])
            if checked(text, x, candidate.native):
                return Export(text, i)
        except INVALID:
            continue
    return None


def rerank(start, candidates, x, y, z):
    fitted = predict(start.formula, x)
    rel = deviation(fitted, y)
    if rel <= 1e-9 or not risk(start.formula, z, y):
        return start
    scale = max(1e-12, np.max(np.abs(y - np.median(y))))
    limit = max(2 * np.max(np.abs(fitted - y)) / scale, 1e-4)
    best = None
    for i, candidate in enumerate(candidates):
        try:
            text = submission_expression(normalize(candidate.formula), x.shape[1])
            v = predict(text, x)
            err = np.max(np.abs(v - y)) / scale
            if not np.isfinite(err) or err > limit or risk(text, z, y):
                continue
            if rel <= 1e-6 and deviation(v, y) > 1e-6:
                continue
            key = (err, len(text))
            if best is None or key < best[0]:
                best = (key, Export(text, i, ('rerank',)))
        except INVALID:
            continue
    if best:
        return best[1]
    if rel > 1e-6:
        tree = ast.parse(start.formula, mode='eval')
        alt = ast.unparse(ExtendPower().visit(tree))
        if not risk(alt, z, y) and deviation(predict(alt, x), fitted) < 1e-12:
            return Export(alt, start.rank, ('extend-power',))
    return start


def compact(model, raw, x, y, z, infer_sign):
    fitted = predict(model.formula, x)
    exact = deviation(fitted, y) <= 1e-12
    before = predict(model.formula, z)
    ok = np.isfinite(before)
    if not ok.any():
        return model
    for shorten in (True, False):
        transformer = Compact(x, infer_sign and exact, shorten)
        expr = ast.unparse(transformer.visit(ast.parse(raw, mode='eval')))
        text = submission_expression(expr, x.shape[1])
        if text == model.formula or (not transformer.assumptions and len(text) >= len(model.formula)):
            continue
        v = predict(text, x)
        if not np.isfinite(v).all() or deviation(v, fitted) > 1e-9:
            continue
        if exact and deviation(v, y) > 1e-12:
            continue
        after = predict(text, z)
        if not np.isfinite(after[ok]).all() or deviation(after[ok], before[ok]) > 1e-8:
            continue
        return replace(model, formula=text, actions=model.actions + ('compact',),
                       assumptions=tuple(sorted(transformer.assumptions)))
    return model


def select(candidates, x, y, *, mode='stable'):
    """Only 'guarded' may infer a sign. Always verify against the selected Java model."""
    if mode not in ('original', 'stable', 'guarded'):
        raise ValueError("unknown export mode")
    if (x.ndim != 2 or not len(x) or not x.shape[1] or y.shape != (len(x),)
            or not np.isfinite(x).all() or not np.isfinite(y).all()):
        raise ValueError("invalid observations")
    if not candidates or any(c.native.shape != y.shape for c in candidates):
        raise ValueError("missing or misaligned candidates")
    with np.errstate(all='ignore'):
        start = initial(candidates, x)
        if start is None:
            # Last resort for an exhausted ranking, never for a failed or incomplete search.
            median = float(np.median(y))
            if not np.isfinite(median):
                raise ValueError("nonfinite median")
            return Export(submission_expression(str(median), x.shape[1]), -1, ('median',))
        if mode == 'original':
            return start
        try:
            z = probes(x)
            model = rerank(start, candidates, x, y, z)
            source = candidates[model.rank]
            if 'extend-power' not in model.actions:
                model = compact(model, normalize(source.formula), x, y, z, mode == 'guarded')
            if model == start:
                return start
            if not checked(model.formula, x, source.native):
                return replace(start, actions=('reject-native',))
            if matches(y, canonical(start.formula, x)) and not matches(y, canonical(model.formula, x)):
                return replace(start, actions=('reject-fit',))
            return model
        except INVALID:
            return replace(start, actions=('reject-invalid',))
