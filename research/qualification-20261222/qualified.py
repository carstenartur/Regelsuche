"""Opt-in postprocessing. Only the training matrix is visible here."""
import ast
import re
from fractions import Fraction
import numpy as np
from equations import predict, submission_expression


def export(formula, x, y):
    raw = submission_expression(re.sub(r'\bx(\d+)\b', r'x_\1', formula), x.shape[1])
    center = float(np.median(y))
    scale = max(1e-12, np.max(np.abs(y - center)))
    hi, lo = x.max(axis=0), x.min(axis=0)
    # Extend observed rays, respecting observed signs and integer axes.
    rays = x[::max(1, len(x)//32)][:32]
    samples = []
    for factor in (1.25, 2., 4.):
        z = rays + (factor - 1.) * (rays - np.median(x, axis=0))
        z = np.where(((lo >= 0) & (z <= 0)) | ((hi <= 0) & (z >= 0)), rays, z)
        samples.append(np.where((x == np.rint(x)).all(axis=0), np.rint(z), z))
    probes = np.vstack(samples)
    fitted = predict(raw, x)
    with np.errstate(all="ignore"):
        exact = np.all(np.abs(fitted-y) <= 1e-9 * np.abs(y) + 1e-300)
        tail = predict(raw, probes)
        invalid = ~np.isfinite(tail)
        unsafe = invalid.any() or np.any(np.abs(tail-center) > 1e8 * scale)
    if not exact and unsafe:
        return repr(center), "fallback"
    # Preserve the expression tree, in particular denominators and domain restrictions.
    class Exact(ast.NodeTransformer):
        def visit_Constant(self, node):
            if isinstance(node.value, float) and abs(node.value) < 1e6:
                q = Fraction(node.value).limit_denominator(64)
                if float(q) == node.value:
                    return ast.parse(str(q), mode="eval").body
            return node
    candidate = ast.unparse(Exact().visit(ast.parse(raw, mode="eval")))
    if np.array_equal(predict(candidate, x), fitted) and np.array_equal(
            predict(candidate, probes), tail, equal_nan=True):
        return candidate, "exact-literals"
    return raw, "original"
