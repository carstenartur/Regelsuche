"""Record an SDK installation and verify it through a real Java fit.

This verifies the local installed adapter. It does not claim that a CAVA
container or the srbf judge has accepted or scored the method.
"""

import argparse
import hashlib
import importlib
import json
import os
import subprocess
import sys
from pathlib import Path


PYTHON_FILES = ("regelsuche_srbench_equations.py", "regelsuche_srbench_regressor.py")


def _sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def record(source, prefix, python_dir):
    source, prefix, python_dir = map(Path, (source, prefix, python_dir))
    dest = prefix / "share" / "regelsuche"
    git = lambda *args: subprocess.check_output(
        ["git", "-C", str(source), *args], text=True).strip()
    jars = {path.name: _sha(path) for path in sorted(dest.glob("*.jar"))}
    if not jars:
        raise ValueError("An installation must contain SDK runtime jars")
    manifest = {"schema": "regelsuche-benchmark-installation/v1",
                "source_commit": git("rev-parse", "HEAD"),
                "source_tree": git("rev-parse", "HEAD^{tree}"),
                "source_dirty": bool(git("status", "--porcelain")),
                "jars": jars,
                "python": {name: _sha(python_dir / name) for name in PYTHON_FILES},
                "tests_executed_by_install": False}
    (dest / "installation.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    return manifest


def check(prefix):
    dest = Path(prefix) / "share" / "regelsuche"
    manifest = json.loads((dest / "installation.json").read_text(encoding="utf-8"))
    if manifest.get("schema") != "regelsuche-benchmark-installation/v1":
        raise ValueError("Unsupported installation manifest")
    actual = {path.name: _sha(path) for path in sorted(dest.glob("*.jar"))}
    if not actual or actual != manifest["jars"]:
        raise ValueError("Installed jars differ from the recorded installation")
    for name in PYTHON_FILES:
        module = importlib.import_module(name.removesuffix(".py"))
        if _sha(Path(module.__file__)) != manifest["python"][name]:
            raise ValueError("Imported Python bridge differs from installed source: " + name)
    expected_classpath = str(dest / "*")
    if os.environ.get("REGELSUCHE_CLASSPATH", expected_classpath) != expected_classpath:
        raise ValueError("REGELSUCHE_CLASSPATH overrides the installation under test")
    # Bind this smoke to the verified prefix, including a virtual environment
    # that does not set CONDA_PREFIX. Do not write to the installed jars.
    os.environ["REGELSUCHE_CLASSPATH"] = expected_classpath
    from regelsuche_srbench_regressor import RegelsucheRegressor, model
    import numpy as np
    import pandas as pd
    import sympy as sp
    x = np.linspace(-2., 2., 32)
    estimator = RegelsucheRegressor(max_time=15).fit(pd.DataFrame({"position": x}), 2*x + 3)
    points = pd.DataFrame({"position": [-3.25, 4.5]})
    predicted = estimator.predict(points)
    np.testing.assert_allclose(predicted, [-3.5, 12.], rtol=0., atol=1e-8)
    symbol = sp.Symbol("position")
    formula = sp.sympify(model(estimator), locals={"position": symbol})
    np.testing.assert_allclose(sp.lambdify(symbol, formula, "numpy")(points["position"]),
                               predicted, rtol=0., atol=1e-12)
    exported = RegelsucheRegressor(max_time=15, export_candidates=True).fit(
        pd.DataFrame({"position": x}), 2*x + 3)
    from regelsuche_srbench_regressor import candidates
    pool = candidates(exported)
    if len(pool) != exported.candidate_count_ or pool[exported.rank_-1] != model(exported):
        raise ValueError("Installed candidate pool or selected rank is incomplete")
    if model(exported) != model(estimator):
        raise ValueError("Candidate export changed the default selected model")
    return {"status": "passed", "source_commit": manifest["source_commit"],
            "source_dirty": manifest["source_dirty"], "jars_checked": len(actual),
            "training_rows": len(x), "external_predictions": predicted.tolist(),
            "expression": model(estimator), "candidate_export_count": len(pool),
            "selected_rank": exported.rank_, "default_selection_unchanged": True,
            "scope": "installed Java SDK and Python estimator"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("record", "check"))
    parser.add_argument("--prefix", type=Path, default=Path(os.environ.get("CONDA_PREFIX", sys.prefix)))
    parser.add_argument("--source", type=Path)
    parser.add_argument("--python-dir", type=Path)
    args = parser.parse_args()
    if args.action == "record":
        if args.source is None or args.python_dir is None:
            parser.error("record requires --source and --python-dir")
        result = record(args.source, args.prefix, args.python_dir)
    else:
        result = check(args.prefix)
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
