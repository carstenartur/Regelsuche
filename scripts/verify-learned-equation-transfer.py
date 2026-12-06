#!/usr/bin/env python3
"""Recompute the transfer study's targets, predictions' digests, and every selected model's score."""
import argparse
import csv
import gzip
import hashlib
import math
import struct
from collections import defaultdict
from pathlib import Path

ARMS = ("BASE", "RESIDUAL", "LEARNED")
MASK = (1 << 64) - 1


def uniform(seed, index):
    """The indexed nextDouble of the documented SplittableRandom stream, with zero-based index."""
    value = (seed + 0x9E3779B97F4A7C15 * (index + 1)) & MASK
    value = ((value ^ (value >> 30)) * 0xBF58476D1CE4E5B9) & MASK
    value = ((value ^ (value >> 27)) * 0x94D049BB133111EB) & MASK
    return ((value ^ (value >> 31)) >> 11) * 2.0**-53


def target(seed, name, partition, point, x, y, z):
    a = 0.75 + 0.75 * uniform(seed, 0)
    f = a * z * z + math.sin(x + y)
    g = a * x * y + math.sin(z)
    if name in {"NOISE", "WHITE_NOISE"}:
        return 2 * uniform(100000 * seed + 700 + partition + 10000000, point) - 1
    return {
        "PRODUCT": f + 0.65 * x * y, "COSINE": f - 0.8 * math.cos(z),
        "ENVELOPE": (1 + 0.3 * x) * f, "RECIPROCAL": 1 / (2 + f),
        "CALIBRATION": 1.6 * f - 0.45, "INDEPENDENT": 0.3 + y * y + math.cos(z - x),
        "LINEAR_DRIFT": g + 0.55 * y, "QUADRATIC_BACKGROUND": g - 0.4 * x * x,
        "RATIONAL_NUISANCE": g + 0.25 * z / (2.9 + y), "SATURATION": math.tanh(g),
        "RESCALE": 1.75 * g + 0.225, "OTHER": x * y + 0.5 * z * z,
    }[name]


def verify(results, observations):
    groups = defaultdict(list)
    seen = set()
    with gzip.open(observations, "rt", encoding="utf-8") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            seed, task = int(row["seed"]), row["task"]
            partition, point = int(row["partition"]), int(row["point"])
            key = (seed, task, partition, point)
            if key in seen:
                raise ValueError(f"Duplicate point {key}")
            seen.add(key)
            x, y, z = (float(row[c]) for c in ("x", "y", "z"))
            lower = all(-1.4 <= v < 1.4 for v in (x, y, z))
            if lower != (partition == 1) or not all(-2.6 <= v < 2.6 for v in (x, y, z)):
                raise ValueError(f"Wrong domain at {key}")
            expected = target(seed, task, partition, point, x, y, z)
            if not math.isclose(expected, float(row["observed"]), rel_tol=2e-14, abs_tol=2e-14):
                raise ValueError(f"Incorrect reference at {key}")
            groups[(seed, task)].append(row)
    if len(groups) != 21 or len(seen) != 10752:
        raise ValueError("Incomplete external panel")

    audited = set()
    acquisition = set()
    with results.open(encoding="utf-8") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            seed, task, arm = int(row["seed"]), row["task"], row["arm"]
            if row["status"] == "FROZEN":
                cpu, wall = int(row["cumulative_process_cpu_ns"]), int(row["cumulative_worker_wall_ns"])
                if not (0 <= cpu <= 45_000_000_000 and 0 <= wall <= 180_000_000_000):
                    raise ValueError(f"Result outside the registered budget {(seed, task, arm)}")
            if task in {"SOURCE", "MIXED_SOURCE"}:
                if arm != "LEARNED" or seed in acquisition:
                    raise ValueError("Unexpected acquisition")
                acquisition.add(seed)
                continue
            key = (seed, task, arm)
            if key in audited or arm not in ARMS:
                raise ValueError(f"Invalid decision {key}")
            audited.add(key)
            points = groups[(seed, task)]
            if len(points) != 512:
                raise ValueError(f"Incomplete external test {key}")
            if row["status"] != "FROZEN":
                if any(p[arm] for p in points) or row["pass_0.1"] != "0" or row["pass_1e-6"] != "0":
                    raise ValueError(f"Scored unavailable model {key}")
                continue
            digest = hashlib.sha256()
            worst = [0.0, 0.0]
            for i, p in enumerate(points):
                if (int(p["partition"]), int(p["point"])) != (i // 256 + 1, i % 256):
                    raise ValueError(f"Reordered external test {key}")
                observed, pred = float(p["observed"]), float(p[arm])
                digest.update(struct.pack(">d", pred))
                error = abs(pred - observed) / max(1, abs(observed)) if math.isfinite(pred) else math.inf
                worst[i // 256] = max(worst[i // 256], error)
            if digest.hexdigest() != row["predictions_sha256"]:
                raise ValueError(f"Prediction digest differs {key}")
            if worst != [float(row["id_worst"]), float(row["ood_worst"])]:
                raise ValueError(f"Error differs {key}")
            if [int(row["pass_0.1"]), int(row["pass_1e-6"])] != [max(worst) <= 0.1, max(worst) <= 1e-6]:
                raise ValueError(f"Decision differs {key}")
    if len(audited) != 63 or acquisition != {s for s, _ in groups}:
        raise ValueError("Incomplete decision table")
    print(f"Verified {len(audited)} decisions on {len(seen)} external points.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("results", type=Path)
    parser.add_argument("observations", type=Path)
    args = parser.parse_args()
    verify(args.results, args.observations)
