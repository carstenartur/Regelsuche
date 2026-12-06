"""Generate the blind transfer experiment specified in docs/research/joint-wave-response/protocol.md."""

import argparse
from pathlib import Path

import numpy as np


def generate(output):
    for seed in (73, 819, 3307):
        parameters = np.random.default_rng(seed)
        omega = parameters.uniform(1.65, 3.35)
        phase = parameters.uniform(-1.15, 1.15)
        ramp = parameters.uniform(.32, .85)
        envelope = parameters.uniform(.35, .95)
        order = parameters.permutation(3)
        for case, name in enumerate("ABCDEF"):
            for split, partition in enumerate(("train", "id", "ood")):
                rng = np.random.default_rng(seed + 100000 * case + 10000 * split)
                bounds = ((.1, 3.9), (.3, 1.8), (.4, 1.6)) if split < 2 else (
                    (3.9, 4.8), (.2, 2.), (.3, 1.8))
                t, a, b = (rng.uniform(lo, hi, 256) for lo, hi in bounds)
                if name == "A":
                    y = 5 + ramp * b + (1.1 + envelope * a) * np.cos(omega * t + phase)
                elif name == "B":
                    y = 4 + ramp * b + 1.7 * np.exp(-envelope * t) * np.sin(omega * t + phase)
                elif name == "C":
                    y = 4 + ramp * a + (1.2 + envelope * b) * np.sin(omega * (t - a) + phase)
                elif name == "D":
                    y = 4 + ramp * b + np.sin(omega * t + envelope * t * t + phase)
                elif name == "E":
                    y = 3 + envelope * np.cos(omega * t + phase)
                else:
                    y = rng.uniform(1, 8, 256)
                inputs = np.column_stack((t, a, b))[:, order]
                folder = output / partition
                folder.mkdir(parents=True, exist_ok=True)
                np.savetxt(folder / f"{name}-{seed}.csv", np.column_stack((inputs, y)),
                           delimiter=",", fmt="%.17g")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    generate(parser.parse_args().output)
