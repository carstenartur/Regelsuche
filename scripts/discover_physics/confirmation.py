"""Prospective stopping based on a purchased trajectory of the previously fitted law."""
import numpy as np


def observation_error(predicted, observed):
    """Centered motion NMSE across time and particles. Degenerate records cannot confirm."""
    predicted = np.asarray(predicted, dtype=float)
    observed = np.asarray(observed, dtype=float)
    if predicted.shape != observed.shape or not np.isfinite(predicted).all() or not np.isfinite(observed).all():
        return None
    spread = np.var(observed, axis=0).sum(axis=-1).mean()
    if not np.isfinite(spread) or spread <= 0:
        return None
    mse = np.sum((predicted - observed) ** 2, axis=-1).mean()
    return float(mse / spread) if np.isfinite(mse / spread) else None


def confirm(model, request, response):
    # Only the initial conditions and requested times enter the frozen law.
    scope = {}
    exec(compile(model.source(), "<prospective forecast>", "exec"), scope)
    law = scope["discovered_law"]
    times = request["measurement_times"]
    if not np.array_equal(times, response["measurement_times"]):
        raise ValueError("measurement times differ from the request")
    try:
        if "probe_positions" in request:
            count = len(request["probe_positions"])
            start = response["positions"][0]
            velocity = response["velocities"][0]
            predicted = np.asarray([law(start, velocity, t) for t in times])[:, -count:]
            observed = np.asarray(response["positions"])[:, -count:]
        else:
            predicted = [law([0., 0.], request["pos2"], request["p1"], request["p2"],
                             request["velocity2"], t)[0] for t in times]
            observed = response["pos2"]
    except (ArithmeticError, ValueError):
        return None
    return observation_error(predicted, observed)


class ConfirmationSeries:
    """Tracks the same pre-purchase model across consecutive paid confirmation attempts."""

    def __init__(self, threshold, required=1):
        if required not in (1, 2) or (required == 2 and threshold is None):
            raise ValueError("two-trajectory confirmation requires a threshold")
        if threshold is not None and (not np.isfinite(threshold) or threshold < 0):
            raise ValueError("confirmation threshold must be finite and nonnegative")
        self.threshold = threshold
        self.required = required
        self.frozen = None
        self.start = None
        self.passed = 0

    def observe(self, current, record, purchases, budget):
        if self.threshold is None:
            return None
        if self.frozen is None:
            self.frozen = current
            self.start = purchases - 1
        error = confirm(self.frozen, record["request"], record["response"])
        record["prospective_nmse"] = error
        record["confirmation_training_buys"] = self.start
        if error is None or error > self.threshold:
            self.passed = 0
            self.frozen = None
        else:
            self.passed += 1
        record["confirmation_count"] = self.passed
        if self.required == 2 and purchases == budget:
            return None
        return self.frozen if self.passed >= self.required else None
