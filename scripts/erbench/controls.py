"""Training-only ERBench controls independent of the Java solver."""
import numpy as np


def polynomial(x, y):
    import sympy as sp

    if not integral(y):
        return ""
    variable = sp.Symbol("v")
    candidates = []
    for column in range(x.shape[1]):
        axis = x[:, column]
        if not integral(axis):
            continue
        pairs = sorted(set(zip(map(int, axis), map(int, y))))
        if len(pairs) < 5 or len({value for value, _ in pairs}) != len(pairs):
            continue
        model = sp.Poly(sp.interpolate(pairs[:5], variable), variable)
        if all(model.eval(value) == target for value, target in pairs):
            candidates.append((model.degree(), column, model))
    if not candidates:
        return ""
    _, column, best = min(candidates, key=lambda item: item[:2])
    return str(best.as_expr().subs(variable, sp.Symbol(f"x_{column}")))


def integral(values):
    return np.all(np.abs(values) <= 2**53) and np.all(values == np.rint(values))


def fitter(name):
    if name == "interpolation":
        return polynomial
    if name == "ols":
        return least_squares
    if name == "affine":
        return exact_affine
    statistic = {"zero": lambda y: 0, "mean": np.mean, "median": np.median}[name]
    return lambda x, y: float(statistic(y))

def least_squares(x, y):
    """Scaled ordinary least squares, with no coefficient guessing."""
    scale = np.max(np.abs(x), axis=0)
    scale[scale == 0] = 1
    normalized = x / scale
    means = np.mean(normalized, axis=0)
    centered = normalized - means
    target_scale = np.max(np.abs(y)) or 1
    mean = np.mean(y / target_scale)
    coefficients = np.linalg.lstsq(centered, y / target_scale - mean, rcond=None)[0]
    expression = str(float(mean))
    for i, c in enumerate(coefficients):
        if c:
            expression += f"+({float(c)})*(x_{i}/({float(scale[i])})-({float(means[i])}))"
    return f"({float(target_scale)})*({expression})"


def exact_affine(x, y):
    """Independent rational affine fit, verified over every training row."""
    import sympy as sp
    from strata import dyadic
    if not dyadic(y):
        return ""
    cols = [i for i, values in enumerate(x[:, :16].T) if dyadic(values) and len(set(values)) > 1][:6]
    if not cols:
        return ""
    count = min(24, len(y))
    rows = np.linspace(0, len(y)-1, count, dtype=int)
    def design(i):
        return [sp.S.One] + [sp.Rational(x[i, j]) for j in cols]
    table = sp.Matrix([design(i) + [sp.Rational(y[i])] for i in rows])
    reduced, pivots = table.rref()
    width = len(cols) + 1
    if tuple(range(width)) != pivots:
        return ""
    coefficients = list(reduced[:, -1][:width])
    for i, target in enumerate(y):
        if sum(c*v for c, v in zip(coefficients, design(i))) != sp.Rational(target):
            return ""
    return str(coefficients[0] + sum(c*sp.Symbol(f"x_{j}") for j,c in zip(cols, coefficients[1:])))
