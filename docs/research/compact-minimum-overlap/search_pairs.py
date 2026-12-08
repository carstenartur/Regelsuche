"""Fit signed adjacent-pair moves to exact parent overlap gaps. replay_pairs.py certifies the result."""
import argparse
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np
from scipy.fft import rfft, irfft, next_fast_len
from scipy.optimize import linprog, minimize_scalar

from replay_witness import exact_digits, load_witness


def gaps_from_maximum(q, d):
    words = exact_digits(q, d)
    leaders = np.arange(len(words))
    for col in reversed(range(words.shape[1])):
        values = words[leaders, col]
        leaders = leaders[values == values.max()]
    top = words[leaders[0]]
    gap = np.zeros(len(words))
    borrow = False
    for col in range(len(top)):
        value = words[:, col]
        difference = top[col] - value - borrow
        borrow = (value > top[col]) | ((value == top[col]) & borrow)
        gap += difference.astype(float) * 2.0**(64 * col) / d**2
    return gap


def fit(q, d, gap, bands, cutoff):
    n = len(q)
    ix = np.flatnonzero(gap < cutoff)
    rhs = gap[ix] * 1e9
    lag = ix - (n - 1)
    y = q.astype(float) / d
    window = np.minimum(y, 1-y).reshape(-1, 2).min(axis=1)
    edges = [n//2 * j // bands for j in range(bands + 1)]
    fft_size = next_fast_len(2*n - 1, real=True)
    spectrum = rfft(y, n=fft_size)
    directions = np.empty((bands, len(ix)), dtype=np.float32)
    move = np.zeros(n)
    prefix_end = np.where(lag >= 0, n-lag, -lag)
    for j, (lo, hi) in enumerate(zip(edges[:-1], edges[1:], strict=True)):
        move.fill(0)
        move[2*lo:2*hi:2] = window[lo:hi]
        move[2*lo+1:2*hi:2] = -window[lo:hi]
        # Derivative of corr(q,1) - corr(q,q). Pair sums vanish in complete pairs.
        derivative = -irfft(2 * (spectrum.conj() * rfft(move, n=fft_size)).real, n=fft_size)[abs(lag)]
        odd = (prefix_end % 2 == 1) & (prefix_end >= 2*lo) & (prefix_end < 2*hi)
        derivative[odd] += np.where(lag[odd] >= 0, 1, -1) * window[prefix_end[odd] // 2]
        directions[j] = derivative
    active = set(np.argsort(rhs)[:64])
    for _ in range(60):
        selected = np.array(sorted(active))
        linear = np.column_stack((directions[:, selected].T, -np.ones(len(selected))))
        fit = linprog(np.r_[np.zeros(bands), 1.0], A_ub=linear, b_ub=rhs[selected],
                      bounds=[(-32, 32)]*bands + [(None, None)], method='highs')
        if not fit.success:
            raise ArithmeticError(fit.message)
        weights = fit.x[:-1]
        linear_change = weights.astype(np.float32) @ directions
        violation = linear_change - rhs - fit.x[-1]
        if violation.max() < 1e-6:
            break
        largest = np.argpartition(violation, -32)[-32:]
        active.update(i for i in largest if violation[i] > 1e-6)
    for j, (lo, hi) in enumerate(zip(edges[:-1], edges[1:], strict=True)):
        move[2*lo:2*hi:2] = weights[j] * window[lo:hi]
        move[2*lo+1:2*hi:2] = -weights[j] * window[lo:hi]
    quadratic = -irfft(abs(rfft(move, n=fft_size))**2, n=fft_size)[abs(lag)] * 1e-9
    length = minimize_scalar(lambda t: (t*linear_change.astype(float) + t*t*quadratic - rhs).max(),
                             bounds=(0, 2), method='bounded')
    return np.rint(weights * length.x * 100).astype(int)


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('parent', type=Path)
    cli.add_argument('bands', type=int, choices=[16, 64])
    cli.add_argument('--write-parent-gaps', type=Path, help=argparse.SUPPRESS)
    args = cli.parse_args()
    if args.write_parent_gaps:
        q, d = load_witness(args.parent)
        np.save(args.write_parent_gaps, gaps_from_maximum(q, d))
    else:
        # Release GMP's large temporary allocations before constructing FFTs and the LP matrix.
        with tempfile.TemporaryDirectory() as directory:
            gap_path = Path(directory) / 'gaps.npy'
            subprocess.run([sys.executable, __file__, str(args.parent), str(args.bands),
                            '--write-parent-gaps', str(gap_path)], check=True)
            q, d = load_witness(args.parent)
            gaps = np.load(gap_path, mmap_mode='r')
            cutoff = {16: 1e-6, 64: 1e-7}[args.bands]
            print(','.join(map(str, fit(q, d, gaps, args.bands, cutoff))))
