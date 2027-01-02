"""Generate fit inputs or score completed runs. The Java process never reads test labels."""
import csv
import hashlib
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent
RUNS = (1, 2, 3)
PAIRS = ("structure", "polynomial", "partition", "sp", "st")
METHODS = [prefix + op for op in PAIRS for prefix in ("java_", "dsl_")]
METHODS += ["res_" + op for op in PAIRS[:3]]


def synthetic(n, test, labels=True):
    # Independent random streams for coefficients, training and final observations.
    def stream(stream_id):
        return np.random.default_rng([20270102, n, stream_id])

    a, b, c = stream(0).uniform(0.35, 1.65, 3)
    rng = stream(2 if test else 1)
    x = rng.uniform(-2, 2, (32 if test else 64, 2))
    if not labels:
        return x
    t, u = x.T
    f = (a*t + b*u*u + c,
         a*np.sin(t) + b*np.cos(u) - c,
         a*t + b*(u > c-1),
         a*t*u + b*np.abs(t) - c*u,
         a*np.sqrt(1 + b*t*t) / (1 + c*u*u))[n % 5]
    return x, f + (0, 0.02, 0.1, 0.3)[n // 25] * rng.normal(size=len(x))


def generate():
    for path in ("train", "test"):
        Path(path).mkdir(exist_ok=True)
    for n in range(100):
        name = f"blind{n:02}.csv"
        x, y = synthetic(n, False)
        np.savetxt(Path("train", name), np.column_stack((x, y)), delimiter=",", fmt="%.17g")
        np.savetxt(Path("test", name), synthetic(n, True, labels=False), delimiter=",", fmt="%.17g")


def read(path):
    with open(path, newline="") as stream:
        return list(csv.reader(stream))


def require(ok, message):
    if not ok:
        raise ValueError(message)


def summarize():
    expected = {r[0] + ".csv": r for r in read(ROOT.parent / "architecture-flow/transfer54/forecast.csv")[1:]}
    tasks = expected.keys() | {f"blind{n:02}.csv" for n in range(100)}
    require(len(tasks) == 154, "task count")
    rows = []
    timings = []
    prior = None
    for run in RUNS:
        errors = {}
        predictions = {}
        for file, method, cpu, *values in read(f"predictions{run}.csv"):
            key = file, method
            require(key not in predictions and 0 <= int(cpu) <= 4_000_000_000, key)
            predictions[key] = (values, int(cpu))
        require(predictions.keys() == {(t, m) for t in tasks for m in METHODS}, "missing predictions")
        for file in sorted(tasks):
            blind = file not in expected
            train = np.loadtxt(Path("train", file), delimiter=",", ndmin=2)
            y = synthetic(int(file[5:7]), True)[1] if blind else np.loadtxt(Path("truth", file), ndmin=1)
            sd = train[:, -1].std()
            if not blind:
                _, n, k, scale, *_ = expected[file]
                require((len(train), len(y)) == (int(n), int(k)) and np.isclose(sd, float(scale)), file)
            require(np.isfinite(sd) and sd > 0, file)
            for method in METHODS:
                key = file, method
                values, cpu = predictions[key]
                if method.startswith("dsl_"):
                    require(values == predictions[file, "java_" + method[4:]][0], key)
                if prior is not None:
                    require(values == prior[key][0], ("non-repeatable", key))
                prediction = np.asarray(values, dtype=float)
                require(y.shape == prediction.shape and np.isfinite(prediction).all(), key)
                errors[key] = np.mean((prediction-y)**2)**0.5 / sd
            rows.append([run, file[:-4], len(train), len(y)] +
                        [format(errors[file, m], ".12g") for m in METHODS if not m.startswith("java_")] +
                        [predictions[file, m][1] for m in METHODS])
        prior = predictions
        blocks = read(f"time{run}.csv")
        require([(a, b, c, d) for a, b, c, d, _, _ in blocks] ==
                [(str(run), str(b), str(p), str((p+b+run) % 2)) for b in range(4) for p in (0, 1)], run)
        require(len({h for *_, h in blocks}) == 1 and all(int(t) > 0 for *_, t, h in blocks), run)
        timings.extend(blocks)

    with open("measurements.csv", "w", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["run", "task", "train", "test"] +
                        [m for m in METHODS if not m.startswith("java_")] + ["ns_" + m for m in METHODS])
        writer.writerows(rows)
    with open("timings.csv", "w", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["run", "block", "position", "dsl", "process_ns", "checksum"])
        writer.writerows(timings)
    for blind in (False, True):
        group = sorted(t for t in tasks if (t not in expected) == blind)
        print("blind" if blind else "published", len(group))
        for method in METHODS[1:10:2] + METHODS[10:]:
            base = {"res_structure": "java_structure", "res_polynomial": "java_sp",
                    "res_partition": "java_st"}.get(method, "java_" + method[4:])
            delta = [errors[t, method] - errors[t, base] for t in group]
            print(method, np.median([errors[t, method] for t in group]), base,
                  sum(d < -1e-8 for d in delta), sum(abs(d) <= 1e-8 for d in delta), sum(d > 1e-8 for d in delta))
    for run in (*RUNS, "all"):
        cpu = [sum(int(t) for r, _, _, d, t, _ in timings if int(d) == arm and (run == "all" or int(r) == run))
               for arm in [0, 1]]
        print(run, cpu, "overhead %", (cpu[1]/cpu[0]-1)*100)
    print("slowest ns", max(max(row[-13:]) for row in rows))
    for file in ("measurements.csv", "timings.csv"):
        print(hashlib.sha256(Path(file).read_bytes()).hexdigest(), file)


if __name__ == "__main__":
    {"generate": generate, "score": summarize}[sys.argv[1]]()
