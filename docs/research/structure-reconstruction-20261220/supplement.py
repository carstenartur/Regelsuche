"""Exploratory follow-up for the discrete and cubic proposals. No ERBench data."""
import hashlib
import json
from pathlib import Path

import numpy as np


def sample(group, n, external, rng, coefficients):
    a, b, c, d = coefficients
    if group.startswith("cubic"):
        x = rng.uniform(-1, 1, (n, 3))
        if external:
            x[:, 0] = rng.choice([-1, 1], n) * rng.uniform(1.05, 2, n)
        u, v, w = x.T
        y = a + b * u + c * u * v**2 + d * u * w**2
        if group == "cubic_control":
            y = a + b * u + c * u * v * w
        return x, y

    t = np.arange(n, dtype=float) + (48 if external else 0)
    if group == "gapped":
        t = 3 * t + 2
    parity = (-1.)**t
    values = {
        "alternating": a + b*t + (c - d*t)*parity,
        "gapped": a - b*t + (d + c*t)*parity,
        "geometric": a + b*t + c*t*t + d*1.05**t,
        "negative_rate": a - c*t + b*(-1.02)**t,
        "period_control": a + b*t + c*(t % 3),
    }
    return t[:, None], values[group]


root = Path("supplement")
root.mkdir()
cases = {}
for group in ("alternating", "gapped", "geometric", "negative_rate", "period_control", "cubic", "cubic_control"):
    for seed in range(3):
        key = hashlib.sha256(f"supplement-20261220-{group}-{seed}".encode()).hexdigest()[:24]
        rng = np.random.default_rng(int(key, 16))
        coefficients = rng.uniform(.25, .95, 4)
        info = dict(group=group, seed=seed, noise=False)
        for label in ("train", "external"):
            n = 96 if group.startswith("cubic") else 48
            x, y = sample(group, n, label == "external", rng, coefficients)
            data = np.array(x.shape, dtype=">i4").tobytes() + np.column_stack([x, y]).astype(">f8").tobytes()
            (root / (key + "." + label)).write_bytes(data)
            info[label] = hashlib.sha256(data).hexdigest()
        cases[key] = info
(root / "manifest.json").write_text(json.dumps(cases, sort_keys=True, indent=2), encoding="utf-8")
