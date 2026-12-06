"""Line-based worker adapter for the published PySR and UDFS implementations."""
import sys
import subprocess
import tempfile
from pathlib import Path

import numpy as np


def matrix(path):
    with path.open("rb") as stream:
        n, d = np.fromfile(stream, dtype=">i4", count=2)
        data = np.fromfile(stream, dtype=">f8").reshape(n, d + 1).astype(float)
    return data[:, :-1], data[:, -1]


def fitter(name):
    if name in ("zero", "mean", "median", "interpolation", "ols", "affine"):
        from controls import fitter as control_fitter
        return control_fitter(name)
    if name == "udfs":
        from DAG_search import dag_search
        source = Path(dag_search.__file__).resolve().parent.parent
        revision = subprocess.check_output(["git", "-C", source, "rev-parse", "HEAD"], text=True).strip()
        if revision != "056a56e3579c105756f293dd0d2b25682d067964" or subprocess.check_output(
                ["git", "-C", source, "status", "--porcelain", "--untracked-files=no"]):
            raise RuntimeError("requires the pinned, unmodified UDFS source")
        DAGRegressor = dag_search.DAGRegressor
        def fit(x, y):
            model = DAGRegressor(n_calc_nodes=3, max_orders=1000, processes=1, random_state=41871,
                                 max_time=40)
            model.fit(x, y)
            return model.model()
    else:
        import pysr
        if pysr.__version__ != "1.5.9":
            raise RuntimeError("requires PySR 1.5.9")
        def fit(x, y):
            with tempfile.TemporaryDirectory() as tmp:
                model = pysr.PySRRegressor(binary_operators=["+", "-", "*", "/"],
                        unary_operators=["sin", "cos", "tan", "exp", "log"], parallelism="serial",
                        deterministic=True, random_state=41871, max_evals=12000, niterations=1000,
                        populations=4, population_size=32, ncycles_per_iteration=100, maxsize=30,
                        precision=64, progress=False, verbosity=0, update=False, output_directory=tmp)
                model.fit(x, y, variable_names=[f"x_{i}" for i in range(x.shape[1])])
                return model.sympy()
    return fit


if __name__ == "__main__":
    fit = fitter(sys.argv[1])
    print("ERBENCH\tREADY", flush=True)
    for line in sys.stdin:
        try:
            formula = str(fit(*matrix(Path(line.strip()))))
        except Exception as err:
            print(repr(err), file=sys.stderr)
            formula = "FIT_ERROR"
        print("ERBENCH\t" + formula, flush=True)
