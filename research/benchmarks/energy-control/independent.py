"""Optional independent LP cross-check. Run javac ExactMpc.java IndependentTest.java first.

Uses Python 3.10+, NumPy and SciPy (tested with SciPy 1.17.0). Run from the compiled
class directory. All compared problems have the same fixed forecast for both methods.
"""
import subprocess
import numpy as np
from scipy.optimize import linprog


def sample(rng, n):
    x = rng.random()
    v = rng.uniform(-2, 2)
    r = rng.uniform(.8, 1, size=n)
    lo = -rng.uniform(.01, 1, size=n)
    hi = rng.uniform(.01, 1, size=n)
    a, b = np.sort(rng.uniform(lo, hi, size=(2, n)), axis=0)
    slopes = np.sort(rng.uniform(-2, 2, size=(3, n)), axis=0)
    return np.r_[x, v, np.c_[r, lo, hi, a, b, slopes.T].flatten()]


def compare(problem, y):
    x, v = problem[:2]
    r, lo, hi, a, b, *slopes = problem[2:].reshape(-1, 8).T
    n = len(r)
    # Variables are y (next states) and t (epigraph of stage cost).
    # Delta = A y - ext. Convex stage costs are maxima of three affine lines.
    matrix = np.eye(n) - np.diag(r[1:], -1)
    ext = np.r_[r[0] * x, np.zeros(n - 1)]
    delta = matrix @ y - ext
    if not (np.all((0 <= y) & (y <= 1)) and np.all((lo - 1e-12 <= delta) & (delta <= hi + 1e-12))):
        raise ValueError("Infeasible trajectory")
    s = np.stack(slopes)
    offsets = np.cumsum([np.zeros(n), a * (s[0] - s[1]), b * (s[1] - s[2])], axis=0)
    objective = np.r_[np.zeros(n - 1), v, np.ones(n)]
    box = np.c_[matrix, np.zeros_like(matrix)]
    inequalities = np.vstack([box, -box] + [np.c_[q[:, None] * matrix, -np.eye(n)] for q in s])
    bounds = np.r_[hi + ext, -lo - ext, (s * ext - offsets).flatten()]
    sol = linprog(objective, inequalities, bounds, bounds=[(0, 1)] * n + [(None, None)] * n, method="highs")
    if not sol.success:
        raise ValueError(sol.message)
    actual = np.sum(np.max(s * delta + offsets, axis=0)) + v * y[-1]
    return abs(actual - sol.fun), abs(y[0] - sol.x[0])


def main():
    rng = np.random.default_rng(411)
    cases = [sample(rng, 24) for _ in range(500)]
    data = "".join(" ".join(map(str, case)) + "\n" for case in cases)
    run = subprocess.run(["java", "-XX:-UsePerfData", "IndependentTest"],
                         input=data, text=True, capture_output=True, check=True)
    gaps = [compare(case, np.fromstring(row, dtype=float, sep=" "))
            for case, row in zip(cases, run.stdout.splitlines(), strict=True)]
    objective, initial = np.max(gaps, axis=0)
    print(f"{len(gaps)} cases, maximum objective gap {objective}, maximum first-state gap {initial}")
    # Tied optima need not have identical trajectories.
    if not objective < 1e-8:
        raise ValueError("LP mismatch")


if __name__ == "__main__":
    main()
