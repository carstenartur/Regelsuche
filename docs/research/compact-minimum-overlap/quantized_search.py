"""Search a 23-cell mirrored density with no input witness (NumPy, SciPy)."""
from fractions import Fraction
from itertools import product

import numpy as np
from scipy.optimize import minimize


def continuous_candidates(cells, starts):
    """Minimize an upper bound on every integer shift with mass fixed at one."""
    half = (cells + 1) // 2
    index = np.arange(cells)
    mirror = np.eye(half)[np.minimum(index, cells - 1 - index)]
    counts = mirror.sum(axis=0)
    unit = 2 / cells
    rng = np.random.default_rng(73)
    seen = set()

    def slack(v):
        q = mirror @ v[:-1]
        return v[-1] - unit * np.correlate(1 - q, q, 'full')[cells - 1:]

    def jacobian(v):
        q = mirror @ v[:-1]
        derivatives = np.ones((cells, half + 1))
        derivatives[0, :-1] = unit * (2 * q - 1) @ mirror
        for k in range(1, cells):
            derivatives[k, :-1] = unit * (q[:-k] @ mirror[k:] - (1 - q[k:]) @ mirror[:-k])
        return derivatives

    constraints = [
        dict(type='ineq', fun=slack, jac=jacobian),
        dict(type='eq', fun=lambda v: counts @ v[:-1] - cells / 2, jac=lambda v: np.r_[counts, 0.0]),
    ]
    for _ in range(starts):
        initial = np.clip(np.linspace(0, 1, half) + rng.normal(0, 0.2, half), 0, 1)
        result = minimize(lambda v: v[-1], np.r_[initial, 0.5], jac=lambda v: np.r_[np.zeros(half), 1.0],
                          method='SLSQP', bounds=[(0, 1)] * half + [(0, 0.6)], constraints=constraints,
                          options=dict(ftol=1e-13, maxiter=120))
        if result.success and result.x[-1] < 0.3816:
            key = round(result.x[-1], 8)
            if key not in seen:
                seen.add(key)
                yield result.x[:-1]


def integer_candidates(fit, denominator):
    """Round both ways at interior cells and solve the middle height from the exact mass."""
    cells = 2 * len(fit) - 1
    variable = (fit[:-1] > 1e-5) & (fit[:-1] < 1 - 1e-5)
    offsets = np.array(list(product((0, 1), repeat=int(variable.sum()))), dtype=np.int64)
    half = np.tile(np.floor(fit[:-1] * denominator + 1e-5).astype(np.int64), (len(offsets), 1))
    half[:, variable] += offsets
    middle = cells * denominator // 2 - 2 * half.sum(axis=1)
    valid = (middle >= 0) & (middle <= denominator)
    if not valid.any():
        return
    q = np.column_stack((half[valid], middle[valid], half[valid, ::-1]))
    complement = denominator - q
    peak = (q * complement).sum(axis=1)
    for k in range(1, cells):
        peak = np.maximum(peak, (q[:, :-k] * complement[:, k:]).sum(axis=1))
    i = int(peak.argmin())
    yield Fraction(2 * int(peak[i]), cells * denominator**2), denominator, q[i, :len(fit)].tolist()


if __name__ == '__main__':
    # The full discovery also explored other grid lengths. This reruns the 23-cell study.
    best = min(candidate for fit in continuous_candidates(23, 65)
               for denominator in range(2, 129, 2) for candidate in integer_candidates(fit, denominator))
    print(*best)
