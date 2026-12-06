"""Two-dimensional force discovery from fixed-source, mobile-probe experiments."""
from __future__ import annotations

from dataclasses import dataclass
from itertools import product
import math

import numpy as np


@dataclass(frozen=True)
class Power:
    radius: float
    screening: float
    source: int
    probe: int


# Radial powers, screened radial powers and both observed scalar properties.
# A zero fitted amplitude also permits ballistic motion or just uniform acceleration.
POWERS = tuple(Power(*p) for p in product(
    (-2.5, -2., -1.5, -1., -.5, 0., .5, 1., 2.), (0., .25, .5), (-1, 0, 1), (-1, 0, 1)))
PARAMETERS = np.asarray([(p.radius, p.screening, p.source, p.probe) for p in POWERS])


@dataclass
class Intervals:
    left: np.ndarray
    right: np.ndarray
    source: np.ndarray
    probe: np.ndarray
    acceleration: np.ndarray


def intervals(setting, response):
    """Estimate interval-averaged acceleration from velocity increments (no second differentiation)."""
    times = np.asarray(response["measurement_times"], dtype=float)
    positions = np.asarray(response["pos2"], dtype=float)
    velocities = np.asarray(response["velocity2"], dtype=float)
    if (times.ndim != 1 or times.size < 3 or positions.shape != (times.size, 2)
            or velocities.shape != positions.shape or (np.diff(times) <= 0).any()
            or not all(np.isfinite(a).all() for a in (times, positions, velocities))
            or not all(np.isfinite(setting[s]) and setting[s] > 0 for s in ("p1", "p2"))):
        raise ValueError("expected a finite two-particle record with increasing times and positive properties")
    # The experimental source is fixed at (0, 0); pos1 readings are noisy and are not subtracted.
    return Intervals(positions[:-1], positions[1:], np.full(times.size - 1, setting["p1"]),
                     np.full(times.size - 1, setting["p2"]), np.diff(velocities, axis=0) / np.diff(times)[:, None])


def _basis(position, source, probe, center):
    displacement = center - position
    radius = np.maximum(np.linalg.norm(displacement, axis=1), 1e-8)
    radial, screening, s, p = PARAMETERS.T[:, :, None]
    magnitude = radius ** (radial - 1) * np.exp(-screening * radius) * source ** s * probe ** p
    return magnitude[:, :, None] * displacement


def _center(measurements, fit):
    # Intersect measured lines of acceleration in least squares. A collinear experiment
    # cannot localize a fixed unseen center. The zero-offset model competes separately.
    acceleration = measurements.acceleration[fit]
    norms = np.linalg.norm(acceleration, axis=1)
    valid = norms > 1e-8
    if not np.any(valid):
        return np.zeros(2)
    unit = acceleration[valid] / norms[valid, None]
    projections = np.eye(2) - unit[:, :, None] * unit[:, None, :]
    midpoint = (measurements.left[fit][valid] + measurements.right[fit][valid]) / 2
    system = projections.sum(axis=0)
    if np.linalg.cond(system) > 1e6:
        return np.zeros(2)
    return np.linalg.solve(system, np.einsum("nij,nj->i", projections, midpoint))


@dataclass(frozen=True)
class Law:
    power: Power
    amplitude: float
    center: tuple[float, float]
    drift: tuple[float, float]
    cv_error: float

    def acceleration(self, position, source, probe):
        displacement = np.asarray(self.center) - position
        distance = max(np.linalg.norm(displacement), 1e-8)
        p = self.power
        coefficient = self.amplitude * distance ** (p.radius - 1) * math.exp(-p.screening * distance)
        return coefficient * source ** p.source * probe ** p.probe * displacement + self.drift

    def explanation(self):
        p = self.power
        return (f"The inferred probe acceleration has a radial component about {self.center}, with signed "
                f"inward magnitude {self.amplitude:.9g} * r^({p.radius:g}) * exp(-{p.screening:g}*r) "
                f"* p1^({p.source}) * p2^({p.probe}). It adds a constant acceleration {self.drift}. "
                "The measurements identify an effective force.")

    def source(self):
        p = self.power
        return f'''from math import exp, hypot
from scipy.integrate import solve_ivp

def discovered_law(pos1, pos2, p1, p2, velocity2, duration, **params):
    if duration == 0:
        return list(pos2), list(velocity2)
    def derivative(t, state):
        x, y, vx, vy = state
        dx, dy = pos1[0] + {self.center[0]!r} - x, pos1[1] + {self.center[1]!r} - y
        r = max(hypot(dx, dy), 1e-8)
        scale = {self.amplitude!r} * r ** {p.radius - 1!r} * exp(-{p.screening!r} * r) * p1 ** {p.source} * p2 ** {p.probe}
        return vx, vy, scale * dx + {self.drift[0]!r}, scale * dy + {self.drift[1]!r}
    solution = solve_ivp(derivative, [0, duration], [*pos2, *velocity2], rtol=1e-7, atol=1e-9)
    if not solution.success:
        raise ValueError(solution.message)
    return solution.y[:2, -1].tolist(), solution.y[2:, -1].tolist()
'''


def _fit(measurements, mask, center, uniform):
    x = (_basis(measurements.left, measurements.source, measurements.probe, center)
         + _basis(measurements.right, measurements.source, measurements.probe, center)) / 2
    y = measurements.acceleration
    fit_x, fit_y = x[:, mask], y[mask]
    mean_x = fit_x.mean(axis=1) if uniform else np.zeros((len(POWERS), 2))
    mean_y = fit_y.mean(axis=0) if uniform else np.zeros(2)
    centered = fit_x - mean_x[:, None, :]
    denominator = (centered ** 2).sum(axis=(1, 2))
    numerator = (centered * (fit_y - mean_y)).sum(axis=(1, 2))
    amplitude = np.divide(numerator, denominator, out=np.zeros_like(numerator), where=denominator > 1e-24)
    drift = mean_y - amplitude[:, None] * mean_x
    return amplitude, drift, x


def discover(trajectories):
    """Cross-validate on complete trajectories, then refit using all measured trajectories."""
    if len(trajectories) < 2:
        raise ValueError("at least two independent calibration trajectories are required")
    groups = np.concatenate([np.full(t.source.size, i) for i, t in enumerate(trajectories)])
    data = Intervals(*(np.concatenate([getattr(t, name) for t in trajectories]) for name in Intervals.__annotations__))
    models = []
    all_rows = np.ones(len(groups), dtype=bool)
    for displaced, uniform in product((False, True), repeat=2):
        errors = np.zeros(len(POWERS))
        for group in range(len(trajectories)):
            mask = groups != group
            center = _center(data, mask) if displaced else np.zeros(2)
            amplitude, drift, x = _fit(data, mask, center, uniform)
            residual = x[:, ~mask] * amplitude[:, None, None] + drift[:, None] - data.acceleration[~mask]
            errors += np.mean(residual ** 2, axis=(1, 2)) / len(trajectories)
        center = _center(data, all_rows) if displaced else np.zeros(2)
        amplitude, drift, _ = _fit(data, all_rows, center, uniform)
        for i, power in enumerate(POWERS):
            if np.isfinite(errors[i]):
                models.append(Law(power, float(amplitude[i]), tuple(map(float, center)),
                                  tuple(map(float, drift[i])), float(errors[i])))
    if not models:
        raise ValueError("no finite force hypothesis")
    return sorted(models, key=lambda model: model.cv_error)


def select(menu, laws):
    """Predict competing accelerations before acquisition; each menu trajectory has identical cost."""
    # Retain alternatives compatible with the best trajectory-held-out error, including tied couplings.
    plausible = [law for law in laws if law.cv_error <= 2 * laws[0].cv_error + 1e-12][:64]
    def disagreement(setting):
        predictions = [law.acceleration(np.asarray(setting["pos2"]), setting["p1"], setting["p2"])
                       for law in plausible]
        return np.var(predictions, axis=0).sum()
    return max(range(len(menu)), key=lambda i: disagreement(menu[i]))
