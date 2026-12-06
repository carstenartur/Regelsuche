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
    statistic = {"zero": lambda y: 0, "mean": np.mean, "median": np.median}[name]
    return lambda x, y: float(statistic(y))
