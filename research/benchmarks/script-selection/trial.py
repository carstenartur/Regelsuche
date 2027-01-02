"""Separate inputs, predictions in fresh JVMs, and only then evaluation against new labels."""
import csv
import os
from pathlib import Path
import subprocess
import sys

import numpy as np

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT.parent / "typed-search"))
from experiment import RUNS, read, require

PLANS = ("polynomial", "partition", "structure", "res_structure", "res_partition")
FAMILY = ("cubic", "wave", "steps", "damped", "kink")
NOISE = (0, 0.02, 0.1, 0.3)
MATCHED = sys.argv[2:] == ["matched"]
OFFSET = 200 if MATCHED else 0


def sample(n, test, labels):
    def rng(stream):
        return np.random.default_rng([20270102, 782016, n, stream])

    draws = rng(2 if test else 1)
    x = draws.uniform(-2, 2, (32 if test else 64, 2))
    if not labels:
        return x
    a, b, c = rng(0).uniform(0.35, 1.65, 3)
    t, u = x.T
    f = (a*t + b*u*u - c*t*u + 0.1*t**3,
         (a*t + b*u)*np.cos(c*t) + 0.4*u,
         a*(t > c-1) - b*(u < 0) + 0.3*u,
         np.sin(a*t + b*u) / (1 + c*u*u),
         a*np.abs(t + b*u) + c*u)[n % 5]
    return x, f + NOISE[(n // 25) % 4]*draws.normal(size=len(x))


def generate():
    for n in range(105):
        x, y = sample(n + OFFSET, False, True)
        with open(f"{n}.bin", "xb") as stream:
            np.column_stack((x, y)).astype(">f8").tofile(stream)
            sample(n + OFFSET, True, False).astype(">f8").tofile(stream)


def predict():
    for run in RUNS:
        command = ["taskset", "-c", os.getenv("FIRST_CPU", "0"), "java", "-XX:ActiveProcessorCount=1",
                   "-Dmatched=" + str(MATCHED), "-XX:+UseSerialGC", "-Xmx710m", "-cp", "classes:" + os.environ["CP"],
                   "de.regelsuche.math.algorithms.scientific.SelectionTrial", str(run)]
        with open(f"run{run}.csv", "x") as output:
            subprocess.run(command + [ROOT / (p + ".rsearch") for p in PLANS], stdout=output, check=True)


def evaluate():
    records = {}
    timings = {n: [] for n in range(100)}
    for run in RUNS:
        seen = set()
        for key, index, fixed, auto, *fields in read(f"run{run}.csv"):
            n = int(key)
            require(n in timings and n not in seen, key)
            seen.add(n)
            require(all(0 <= int(ns) <= 4_000_000_000 for ns in (fixed, auto)), key)
            timings[n].extend((int(fixed), int(auto)))
            values = np.array(fields, dtype=float)
            size = len(PLANS)
            require(values.size == size+64+(size+1 if MATCHED else 0) and np.isfinite(values).all(), key)
            scores, fixed_y, chosen_y = np.split(values, [-64, -32])
            baseline = 0
            if MATCHED:
                baseline = int(scores[size])
                require(fixed == auto and baseline == np.argmin(scores[size+1:]), key)
            require(int(index) == np.argmin(scores[:size]), key)
            require(int(index) != baseline or np.array_equal(fixed_y, chosen_y), key)
            require(n not in records or np.array_equal(records[n], values), ("unstable", n))
            records[n] = values
        require(seen == set(timings), run)

    rows = []
    for n, times in timings.items():
        scores, fixed_y, chosen_y = np.split(records[n], [-64, -32])
        test_x, y = sample(n + OFFSET, True, True)
        data = np.fromfile(f"{n}.bin", dtype=">f8")
        require(np.array_equal(data[-64:].reshape(32, 2), test_x), n)
        scale = np.std(data[:-64].reshape(64, 3)[:, -1])
        errors = [np.sqrt(np.mean((pred-y)**2))/scale for pred in (fixed_y, chosen_y)]
        require(np.isfinite(errors).all(), n)
        rest = list(scores)
        if MATCHED:
            rest[len(PLANS)] = PLANS[int(rest[len(PLANS)])]
        winner = PLANS[np.argmin(scores[:len(PLANS)])]
        rows.append([n + OFFSET, FAMILY[n % 5], NOISE[n // 25], winner, *errors, *rest, *times])

    reference = "training" if MATCHED else "fixed"
    with open("matched.csv" if MATCHED else "measurements.csv", "x", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["task", "family", "noise", "chosen", reference, "selected"] +
                        ["validation_" + p for p in PLANS] +
                        (["training_choice"] + ["fit_" + p for p in PLANS] if MATCHED else []) +
                        [f"{arm}_ns_{run}" for run in RUNS for arm in (reference, "selected")])
        writer.writerows(rows)

    for family in (*FAMILY, "all"):
        group = [r for r in rows if r[1] == family or family == "all"]
        errors = np.array([r[4:6] for r in group])
        delta = errors[:, 1] - errors[:, 0]
        print(family, "medians", np.median(errors, axis=0), "means", errors.mean(axis=0),
              "W/T/L", (delta < -1e-8).sum(), (np.abs(delta) <= 1e-8).sum(), (delta > 1e-8).sum())
    cpu = np.array(list(timings.values())).reshape(-1, 2)
    print("seconds", cpu.sum(axis=0)/1e9, "max ms", cpu.max(axis=0)/1e6)
    print("choices", {p: sum(r[3] == p for r in rows) for p in PLANS})


if __name__ == "__main__":
    {"generate": generate, "predict": predict, "score": evaluate}[sys.argv[1]]()
