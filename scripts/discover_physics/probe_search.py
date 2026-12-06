"""Visible pair interactions and a smooth latent field from whole neutral-probe experiments."""
from dataclasses import dataclass
from inspect import getsource
from itertools import product

import numpy as np

from confirmation import ConfirmationSeries


def fields(positions, probes, exponent, length):
    """All particles respond, while the last 'probes' particles do not source the field."""
    background = positions[..., :-probes, :]
    delta = background[..., None, :, :] - positions[..., :, None, :]
    # Exclude self terms (zero numerator). Positive length keeps even close encounters finite.
    weights = (np.sum(delta * delta, axis=-1) + length * length) ** ((exponent - 1.) / 2.)
    visible = (delta * weights[..., None]).sum(axis=-2)
    to_center = background.mean(axis=-2, keepdims=True) - positions
    scale = (np.sum(to_center ** 2, axis=-1) + length ** 2) ** ((exponent - 1.) / 2.)
    return np.stack((visible, scale[..., None] * to_center), axis=-1)


def propagate(positions, velocities, duration, probes, exponent, length, coefficients):
    """Velocity Verlet propagation of every visible particle, including the responding background."""
    positions = np.array(positions, dtype=float)
    velocities = np.array(velocities, dtype=float)
    steps = max(1, int(np.ceil(abs(duration) / .05)))
    dt = duration / steps
    acceleration = fields(positions, probes, exponent, length) @ coefficients
    for _ in range(steps):
        velocities += (.5 * dt) * acceleration
        positions += dt * velocities
        acceleration = fields(positions, probes, exponent, length) @ coefficients
        velocities += (.5 * dt) * acceleration
    return positions.tolist()


@dataclass(frozen=True)
class ProbeLaw:
    probes: int
    exponent: float
    length: float
    coefficients: tuple
    cv_error: float

    def acceleration(self, positions):
        return fields(positions, self.probes, self.exponent, self.length) @ self.coefficients

    def field_source(self):
        return getsource(fields)

    def source(self):
        return ("import numpy as np\n\n" + self.field_source() + "\n" + getsource(propagate)
                + "\ndef discovered_law(positions, velocities, duration):\n"
                + f"    return propagate(positions, velocities, duration, {self.probes}, {self.exponent!r}, "
                + f"{self.length!r}, {self.coefficients!r})\n")

    def explanation(self):
        a, b = self.coefficients
        text = (f"All visible particles respond to a sum of radial interactions from the background "
                f"particles (coefficient {a:.8g}). The probes do not generate this field. ")
        if b:
            text += (f"A second effective radial field of strength {b:.8g} follows the centroid of the "
                     "observed background. Its microscopic sources remain unresolved. ")
        return text + (f"Each acceleration kernel multiplies the displacement by "
                       f"(squared distance + {self.length:.8g} squared)^({(self.exponent - 1) / 2:g}).")


def _measurements(response, probes):
    positions = np.asarray(response["positions"], dtype=float)
    velocities = np.asarray(response["velocities"], dtype=float)
    times = np.asarray(response["measurement_times"], dtype=float)
    if (times.ndim != 1 or times.size < 3 or np.any(np.diff(times) <= 0) or positions.ndim != 3
            or positions.shape != velocities.shape or positions.shape[0] != times.size
            or positions.shape[1] <= probes or positions.shape[2] != 2
            or not all(np.isfinite(a).all() for a in (times, positions, velocities))):
        raise ValueError("expected a finite multi-particle trajectory with strictly increasing times")
    acceleration = np.diff(velocities, axis=0) / np.diff(times)[:, None, None]
    return positions, acceleration.ravel()


def _radial_basis(positions, probes):
    # Match the exported fields() formula, sharing only exponent- and length-independent arrays.
    background = positions[..., :-probes, :]
    delta = background[..., None, :, :] - positions[..., :, None, :]
    radius2 = np.sum(delta * delta, axis=-1)
    to_center = background.mean(axis=-2, keepdims=True) - positions
    center_radius2 = np.sum(to_center ** 2, axis=-1)

    def basis(exponent, length):
        power = (exponent - 1.) / 2.
        weights = (radius2 + length * length) ** power
        visible = (delta * weights[..., None]).sum(axis=-2)
        scale = (center_radius2 + length ** 2) ** power
        return np.stack((visible, scale[..., None] * to_center), axis=-1)
    return basis


def _interval_rows(basis, exponent, length):
    phi = basis(exponent, length)
    return (.5 * (phi[1:] + phi[:-1])).reshape(-1, 2)


def discover_probes(tape):
    return _rank_fields(tape, _radial_basis, ProbeLaw)


def _rank_fields(tape, prepare_basis, model_type):
    probes = len(tape[0]["request"]["probe_positions"])
    measurements = [_measurements(entry["response"], probes) for entry in tape]
    trajectories = [(prepare_basis(positions, probes), target) for positions, target in measurements]
    models = []
    for exponent, length in product((-2., -1.5, -1., -.5, 0., .5, 1.), (.25, 1., 3., 6.)):
        blocks = [(_interval_rows(basis, exponent, length), target) for basis, target in trajectories]
        for columns in ((0,), (1,), (0, 1)):
            designs = [x[:, columns] for x, y in blocks]
            # Fit each force on whole experiments, with one complete experiment left out in turn.
            gram = np.stack([x.T @ x for x in designs])
            rhs = np.stack([x.T @ block[1] for x, block in zip(designs, blocks)])
            total_gram = gram.sum(axis=0)
            total_rhs = rhs.sum(axis=0)
            error = 0.
            for i, (x, (_, target)) in enumerate(zip(designs, blocks)):
                coef = np.linalg.lstsq(total_gram - gram[i], total_rhs - rhs[i], rcond=1e-12)[0]
                error += np.mean((x @ coef - target) ** 2) / len(blocks)
            coef = np.zeros(2)
            coef[list(columns)] = np.linalg.lstsq(total_gram, total_rhs, rcond=1e-12)[0]
            if np.isfinite(error):
                models.append(model_type(probes, exponent, length, tuple(map(float, coef)), float(error)))
    if not models:
        raise ValueError("no finite probe-force fit")
    return sorted(models, key=lambda m: m.cv_error)


def settings(rng, count):
    return [dict(probe_positions=rng.uniform(-13, 13, (5, 2)).tolist(),
                 probe_velocities=rng.uniform(-1.3, 1.3, (5, 2)).tolist(), duration=10.,
                 measurement_times=np.linspace(0., 10., 10).tolist()) for _ in range(count)]


def acquire(run, seed, budget, active, stop_nmse=None, confirmations=1):
    rng = np.random.default_rng(seed)
    initial = settings(rng, 2)
    menu = settings(rng, 16)
    choices = np.random.default_rng(seed + 1)
    tape = [dict(request=request, response=run([request])[0], calibration=True) for request in initial]
    series = ConfirmationSeries(stop_nmse, confirmations)
    background = np.asarray(tape[0]["response"]["background_initial_positions"])
    for _ in range(budget - 2):
        laws = discover_probes(tape)
        plausible = [law for law in laws if law.cv_error <= 2 * laws[0].cv_error + 1e-12][:12]
        def disagreement(setting):
            all_positions = np.vstack((background, setting["probe_positions"]))
            accelerations = [law.acceleration(all_positions)[-law.probes:] for law in plausible]
            return np.var(accelerations, axis=0).sum()
        index = max(range(len(menu)), key=lambda i: disagreement(menu[i])) if active else choices.integers(len(menu))
        request = menu.pop(index)
        tape.append(dict(request=request, response=run([request])[0], forecast_cv_error=laws[0].cv_error))
        confirmed = series.observe(laws[0], tape[-1], len(tape), budget)
        if confirmed is not None:
            return confirmed, tape
    return discover_probes(tape)[0], tape


def evaluate(executor, source, cases):
    # Execute only this learner's generated function, and compare the full predicted probe trajectories.
    namespace = {}
    exec(compile(source, "<learned probe law>", "exec"), namespace)
    outputs = []
    for case in cases:
        response, = executor.run([case])
        truth = np.asarray(response["positions"])
        n = len(case["probe_positions"])
        predicted = np.stack([namespace["discovered_law"](truth[0], response["velocities"][0], t)
                              for t in response["measurement_times"]])
        target = truth[:, -n:]
        mse = np.mean(np.sum((predicted[:, -n:] - target) ** 2, axis=-1))
        variance = np.var(target, axis=0).sum(axis=-1).mean()
        outputs.append(dict(mse=float(mse) if np.isfinite(mse) else None,
                            centered_nmse=float(mse / variance) if np.isfinite(mse) and variance > 0 else None))
    return outputs
