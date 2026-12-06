"""Generate the preregistered 48 multivariate simulation controls independently of the SDK."""
import argparse
import hashlib
import json
from pathlib import Path

import numpy as np
import sympy as sp

from prepare import digest, save_matrix


def generate(output):
    output.mkdir(parents=True, exist_ok=False)
    train, scoring = output / "train", output / "scoring"
    train.mkdir()
    scoring.mkdir()
    manifest = {}
    for category in ("affine", "mixed", "quadratic", "outside"):
        for index in range(12):
            seed = 52813 + 73 * index
            rng = np.random.default_rng(seed)
            width = 3 + index % 2
            axes = sp.symbols(f"x_0:{width}")
            u, v, w = (axes[i] for i in rng.permutation(width)[:3])
            a, b, c, d, e, f = (sp.Rational(int(i), 3) for i in rng.choice(
                [-9, -7, -5, -3, -2, -1, 1, 2, 3, 5, 7, 9], 6))
            formula = 3*a + b*u + c*v
            if category == "affine":
                if index % 2:
                    formula += d*w
            elif category == "mixed":
                formula += d*u*v
            elif category == "quadratic":
                formula += d*u*v + e*u**2 + f*v**2
            elif index % 2 == 0:
                formula += d*u*v*w
            # Coordinates are multiples of three; exact integer arithmetic generates targets.
            def observations(low, high):
                points = 3 * rng.integers(low, high, size=(64, width))
                targets = [int(formula.subs(dict(zip(axes, map(int, row))))) for row in points]
                return points.astype(float), np.asarray(targets, dtype=float)
            x, y = observations(-7, 8)
            if category == "outside" and index % 2:
                y[::5] += 0.5
            task = f"simulation-{category}-{index:02d}"
            key = digest("multivariate-simulation:" + task)[:24]
            path = train / (key + ".bin")
            save_matrix(path, x, y)
            save_matrix(scoring / path.name, *observations(10, 24))
            manifest[key] = dict(task=task, family=digest(task), seed=seed, expression=str(formula),
                                 train_sha256=hashlib.sha256(path.read_bytes()).hexdigest())
    (scoring / "manifest.json").write_text(json.dumps(manifest, indent=2, sort_keys=True) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    generate(parser.parse_args().output)
