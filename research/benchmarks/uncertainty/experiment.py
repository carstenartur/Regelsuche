"""Generate anonymous rows, or score already frozen choices. Run in an empty experiment directory."""
import ast
import csv
import hashlib
import json
from pathlib import Path
import sys

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts/erbench"))
sys.path.insert(0, str(Path("author/src").resolve()))
from prepare import digest, shape
from equations import expression, predict


def save(name, x, y, test_x, test_y, reference=""):
    def matrix(a, b):
        radius = (1e-8 + 1e-6 * np.abs(b)) if reference else 0.03 + 0.0005 * np.abs(a[:, 0])
        return np.column_stack((a, b, radius))
    for folder, data in [("train", matrix(x, y)), ("hidden", matrix(test_x, test_y))]:
        assert np.isfinite(data).all()
        np.savetxt(Path(folder, name), data, fmt="%.17g", delimiter=",")
    return reference


def generate():
    from benchmark import generate_problems
    for folder in ("train", "hidden"):
        Path(folder).mkdir()
    with Path("author/train.csv").open() as source:
        families = {}
        for row in csv.DictReader(source):
            if row["dtype"] == "float":
                family = shape(ast.parse(row["expression"].replace("^", "**"), mode="eval").body)
                families.setdefault(digest("validation-20270102:" + family), []).append(row)
    references = {}
    for i, key in enumerate(sorted(families)[:100]):
        row = min(families[key], key=lambda r: digest(r["task_ID"]))
        np.random.seed(int(key[:8], 16))
        spec = dict(expression=row["expression"], support=ast.literal_eval(row["support"]), dtype="float")
        p, = generate_problems([spec], [32], 0., [.5], verbose=False)
        references[f"e{i:03}"] = save(f"e{i:03}", p["X"], p["y"], p["X_eval"], p["y_eval"], p["expression"])
    with Path("curves.csv").open() as source:
        sensors = {}
        for row in csv.DictReader(source):
            sensors.setdefault(row["sensor"], []).append([float(row["x"]), float(row["y"])])
    mask = np.isin(np.arange(21), [4, 8, 12, 16])
    for i, pairs in enumerate(sensors.values()):
        x, y = np.array(pairs)[:, :1], np.array(pairs)[:, 1]
        references[f"s{i:03}"] = save(f"s{i:03}", x[~mask], y[~mask], x[mask], y[mask])
    assert len(references) == 130
    Path("hidden/references.json").write_text(json.dumps(references))


def score():
    import metrics
    import sympy as sp

    with Path("choices.tsv").open() as stream:
        choices = list(csv.reader(stream, delimiter="\t"))
    refs = json.loads(Path("hidden/references.json").read_text())
    assert len(choices) == len(refs) == 130 and sorted(r[0] for r in choices) == sorted(refs)
    print("task,candidates,base_ns,check_ns,status,base_ok,check_ok,base_symbolic,check_symbolic")
    for name, count, base_ns, check_ns, status, base, check in choices:
        assert 0 <= int(base_ns) <= 3_000_000_000 and 0 <= int(check_ns) <= 3_000_000_000
        assert bool(base) and (status == "ACCEPTED") == bool(check)
        data = np.loadtxt(Path("hidden", name), delimiter=",")
        x, y, tolerance = data[:, :-2], data[:, -2], data[:, -1]
        results = {"": ("", "")}
        for source in (base, check):
            if source not in results:
                ok = int(np.all(np.abs(predict(source, x) - y) <= tolerance))
                symbolic = int(metrics.recovery(sp.sympify(refs[name]), expression(source, x.shape[1]), x)) if refs[name] else ""
                results[source] = (ok, symbolic)
        print(name, count, base_ns, check_ns, status, results[base][0], results[check][0],
              results[base][1], results[check][1], sep=",", flush=True)


if __name__ == "__main__":
    {"generate": generate, "score": score}[sys.argv[1]]()
