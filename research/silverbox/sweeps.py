"""Independent DOP853 dynamics data. Stepped drives continue from the previous final state."""
import argparse
import csv
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.integrate import solve_ivp


def sweep(condition):
    amplitude, direction, grid = condition
    state = (0., 0.)
    rows = []
    for omega in grid[::direction]:
        period = 2 * np.pi / omega
        times = (39 + np.arange(65) / 64) * period

        def derivative(t, z):
            x, v = z
            return (v, amplitude * np.cos(omega*t) - .07*v - 1.05*x - 1.2*x*x*x)

        sol = solve_ivp(derivative, (0, times[-1]), state, method="DOP853", t_eval=times,
                        rtol=2e-9, atol=1e-11)
        if not sol.success:
            raise RuntimeError(sol.message)
        state = sol.y[:, -1]
        rows.append([amplitude, direction, omega, *sol.y[0, :-1]])
    return rows


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("output")
    parser.add_argument("--active", action="store_true", help="separate equal-duration runs from rest")
    args = parser.parse_args()
    conditions = [(a, d, np.linspace(.82, 1.68, 23)) for a in [.12, .30, .18, .22] for d in [1, -1]]
    if args.active:
        conditions = [(a, 1, np.array([1.15])) for a in [.002, .005, .01, .02, .05, .10, .16, .24]]
    with ProcessPoolExecutor(max_workers=2) as pool, open(args.output, "w", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        for rows in pool.map(sweep, conditions):
            writer.writerows(rows)
