"""One isolated fit. No test targets, dataset name or split scores cross this boundary."""
import json
import os
import sys
import tempfile
import time
import warnings
from pathlib import Path


def reference(name, seed):
    # Same untuned estimators as experiment/methods/sklearn_*/regressor.py at CAVA_REV.
    from sklearn import ensemble, kernel_ridge, linear_model, neural_network

    constructors = {
        "linear": linear_model.LinearRegression,
        "ridge": kernel_ridge.KernelRidge,
        "lasso": linear_model.LassoLars,
        "randomforest": ensemble.RandomForestRegressor,
        "adaboost": ensemble.AdaBoostRegressor,
        "sgd": linear_model.SGDRegressor,
        "mlp": neural_network.MLPRegressor,
    }
    estimator = constructors[name]()
    params = estimator.get_params()
    if "random_state" in params:
        estimator.set_params(random_state=seed)
    if "n_jobs" in params:
        estimator.set_params(n_jobs=1)
    return estimator


def fit(method, seed, budget, x, y, test_x, tmp):
    import numpy as np
    np.random.seed(seed)
    info = {}
    if method == "pysr":
        import pysr
        from pysr.julia_import import jl, jl_version
        info.update(julia=".".join(map(str, jl_version)), pysr=pysr.__version__,
                    symbolic_regression=str(jl.seval("string(Base.pkgversion(SymbolicRegression))")))
        if (info["julia"], info["pysr"], info["symbolic_regression"]) != ("1.10.10", "1.5.9", "1.11.3"):
            raise RuntimeError(f"Unexpected PySR environment {info}")
        if jl.seval("Threads.nthreads()") != 1:
            raise RuntimeError("Expected a single Julia thread")
        model = pysr.PySRRegressor(
            binary_operators=["+", "-", "*", "/"], unary_operators=["sin", "cos", "tan", "exp", "log"],
            parallelism="serial", deterministic=True, random_state=seed, max_evals=12000,
            niterations=1000, populations=4, population_size=32, ncycles_per_iteration=100,
            maxsize=30, precision=64, progress=False, verbosity=0, update=False, output_directory=tmp)
    elif method.startswith("sklearn_"):
        model = reference(method.removeprefix("sklearn_"), seed)
    else:
        from methods.regelsuche.regressor import RegelsucheRegressor
        profile, selection = method.split("/")
        model = RegelsucheRegressor(max_time=budget, profile=profile,
                                    selection="parsimonious" if selection == "linear_guard" else selection)

    start = time.monotonic()
    if method == "pysr":
        model.fit(x, y, variable_names=[f"x_{i}" for i in range(x.shape[1])])
        info["formula"] = str(model.sympy())
    else:
        model.fit(x, y)
        if hasattr(model, "raw_model_"):
            info.update(formula=model.raw_model_, candidates=model.candidate_count_,
                        rank=model.rank_, family=model.family_)
            if hasattr(model, "cv_winner_"):
                info.update(cv_winner=model.cv_winner_, cv_mse=model.cv_mse_,
                            cv_predictions=model.cv_predictions_)
            if hasattr(model, "cv_rejected_"):
                info["cv_rejected"] = model.cv_rejected_
            if selection == "linear_guard":
                # Explicit hybrid control. Decide only on training rows, inside the same budget.
                pred = model.predict(x)
                span = np.ptp(y)
                fallback = not np.all(np.isfinite(pred) & (pred >= y.min() - span) & (pred <= y.max() + span))
                info["linear_fallback"] = fallback
                if fallback:
                    info["rejected"] = info.pop("formula")
                    model = reference("linear", seed).fit(x, y)
        if method == "sklearn_linear" or info.get("linear_fallback"):
            info["formula"] = str(float(model.intercept_)) + "".join(
                f"+({float(c)})*x_{j}" for j, c in enumerate(model.coef_))
    info["fit_s"] = time.monotonic() - start
    prediction = np.asarray(model.predict(test_x), dtype=float).reshape(-1)
    if len(prediction) != len(test_x) or not np.isfinite(prediction).all():
        return dict(info, status="invalid_predict")
    # Diagnostics after the final prediction. Only the parent has access to test targets.
    if hasattr(model, "cv_models_"):
        from regelsuche_srbench_equations import predict as evaluate_equation
        info["alternatives"] = {}
        for name, formula in model.cv_models_.items():
            candidate = dict(formula=formula, status="invalid_predict")
            try:
                values = np.asarray(evaluate_equation(formula, test_x), dtype=float).reshape(-1)
                if values.shape == prediction.shape and np.isfinite(values).all():
                    candidate.update(status="ok", prediction=values.tolist())
            except (ArithmeticError, ValueError):
                pass
            info["alternatives"][name] = candidate
    return dict(info, status="ok", prediction=prediction.tolist())


def main():
    job = json.load(sys.stdin)
    os.sched_setaffinity(0, {job["cpu"]})
    import numpy as np
    x, y, test_x = (np.asarray(job[k], dtype=float) for k in ("x", "y", "test_x"))
    with tempfile.TemporaryDirectory() as tmp, warnings.catch_warnings(record=True) as caught:
        try:
            result = fit(job["method"], job["seed"], job["budget"], x, y, test_x, tmp)
        except Exception as exc:
            detail = str(exc).splitlines()[0][:350] if str(exc) else type(exc).__name__
            status = "abstain" if "No validated equation for" in detail else "error"
            result = dict(status=status, reason=detail)
        if caught:
            result["warnings"] = sorted({w.category.__name__ for w in caught})
    Path(sys.argv[1]).write_text(json.dumps(result, allow_nan=False), encoding="utf-8")


if __name__ == "__main__":
    main()
