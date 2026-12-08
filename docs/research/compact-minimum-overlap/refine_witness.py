"""Propose sparse mass-preserving moves at the largest exact overlaps of the pinned witness.

The linear program ranks proposals. replay_witness.py certifies the resulting nonlinear correlations.
"""
import argparse
import json
from pathlib import Path

import numpy as np
from scipy.optimize import linprog

from replay_witness import load_witness, exact_digits, digit_value


def propose(q, denominator):
    n = len(q)
    digits = exact_digits(q, denominator)
    ranking = np.lexsort(tuple(digits[:, i] for i in range(digits.shape[1])))[::-1][:8192]
    lags = ranking - (n - 1)
    levels = [digit_value(digits[i]) for i in ranking]
    step = 100_000_000
    gaps = np.array([(levels[0] - value) / (denominator * step) for value in levels])
    random = np.random.default_rng(36)
    interior = np.flatnonzero((q > step) & (q < denominator - step))
    cells = np.sort(random.choice(interior, 384, replace=False))
    right = cells[None, :] + lags[:, None]
    left = cells[None, :] - lags[:, None]
    # d/dq_i of the signed overlap sum; both signals vanish outside the support.
    gains = np.where((right >= 0) & (right < n),
                     (denominator - q[np.clip(right, 0, n-1)]) / float(denominator), 0)
    gains -= np.where((left >= 0) & (left < n), q[np.clip(left, 0, n-1)] / float(denominator), 0)
    active = set(range(48))
    for _ in range(24):
        selected = sorted(active)
        inequalities = np.column_stack((gains[selected], -np.ones(len(selected))))
        count = len(cells)
        program = linprog(np.r_[np.zeros(count), 1.0], A_ub=inequalities, b_ub=gaps[selected],
                          A_eq=[np.r_[np.ones(count), 0]], b_eq=[0],
                          bounds=[(-1, 1)] * count + [(None, None)], method='highs')
        if not program.success:
            raise ArithmeticError(program.message)
        excess = gains @ program.x[:-1] - gaps - program.x[-1]
        violating = np.flatnonzero(excess > 1e-7)
        if not len(violating):
            break
        active.update(violating[np.argsort(excess[violating])[-36:]].tolist())
    delta = np.rint(program.x[:-1] * step).astype(np.int64)
    delta[np.argmin(abs(delta))] -= delta.sum()
    return [[int(i), int(v)] for i, v in zip(cells, delta, strict=True) if v]


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('witness', type=Path)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    heights, d = load_witness(args.witness)
    with args.destination.open('x') as output:
        json.dump(propose(heights, d), output)
