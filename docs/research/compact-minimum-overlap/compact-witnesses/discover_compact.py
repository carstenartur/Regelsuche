"""Reproduce a 68-cell refinement of Haugland's published 51-cell example."""

import numpy as np
from scipy.optimize import minimize

from fractions import Fraction
from verify_compact import overlap_profile


# Haugland (2016), page 2, https://arxiv.org/abs/1609.08000
HAUGLAND_HALF = [
    0, 0, 0, 0, 0, 0.0002938681556273, 0.5952882223921177, 0.7844530825484313,
    0.8950034338013842, 0.0597964076006748, 0.0189602838469592, 0.7420501628172980,
    0.6444559588500921, 0.3549040817844764, 0.8762442385073478, 0.5437907313675501,
    0.2679640048997296, 0.8518954615823791, 0.5211171156914872, 1, 0.5506146790047043,
    0.9007715390796991, 0.8229000691941086, 0.8879541710440111, 0.9315424878319221, 1,
]


def fit(n):
    source = np.r_[HAUGLAND_HALF, HAUGLAND_HALF[-2::-1]]
    mass = np.r_[0, np.cumsum(source)] / len(source)
    target_edges = np.linspace(0, 1, n + 1)
    source_edges = np.linspace(0, 1, len(source) + 1)
    seed = n * np.diff(np.interp(target_edges, source_edges, mass))[:n // 2]
    random = np.random.default_rng(3)
    initial = np.clip(seed + random.normal(0, 0.1, len(seed)), 0, 1)
    index = np.arange(n)
    mirror = np.eye(n // 2)[np.minimum(index, index[::-1])]
    linear = np.array([mirror[k:].sum(axis=0) for k in range(n)])
    quadratic = np.array([mirror[k:].T @ mirror[:n - k] for k in range(n)])
    quadratic = (quadratic + quadratic.transpose(0, 2, 1)) / 2

    def slack(v):
        x = v[:-1]
        return v[-1] - (2 / n) * ((linear - quadratic @ x) * x).sum(axis=1)

    def gradient(v):
        return np.c_[-(2 / n) * (linear - 2 * quadratic @ v[:-1]), np.ones(n)]

    constraints = [
        dict(type="ineq", fun=slack, jac=gradient),
        dict(type="eq", fun=lambda v: linear[0] @ v[:-1] - n / 2,
             jac=lambda v: np.r_[linear[0], 0.0]),
    ]
    result = minimize(lambda v: v[-1], np.r_[initial, 0.4],
                      jac=lambda v: np.r_[np.zeros(n // 2), 1.0], method="SLSQP",
                      bounds=[(0, 1)] * (n // 2 + 1), constraints=constraints,
                      options=dict(ftol=5e-14, maxiter=125))
    if not result.success:
        raise ArithmeticError(result.message)
    return result.x[:-1]


def round_heights(heights, d):
    target = d * heights
    q = np.rint(target).astype(int)
    residual = len(heights) * d // 2 - int(sum(q))
    for j in np.argsort((q - target) * np.sign(residual)):
        if not residual:
            break
        step = 1 if residual > 0 else -1
        if 0 <= q[j] + step <= d:
            q[j] += step
            residual -= step
    if residual:
        raise ArithmeticError("rounding did not preserve the mass")
    return q.tolist()


if __name__ == "__main__":
    n = 68
    d = 1887
    half = round_heights(fit(n), d)
    overlaps = overlap_profile(half, d)
    bound = Fraction(2 * max(overlaps), n * d**2)
    if bound != Fraction(46116883, 121066146):
        raise ArithmeticError(f"search returned a different bound: {bound}")
    print(f"N={n} D={d} bound={bound} decimal={float(bound):.15f}")
    print("half =", half)
