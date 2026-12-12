"""CAVA SRBench adapter for the deterministic Java equation-discovery SDK."""

import keyword
import math
import os
import re
import struct
import subprocess
import sys
import time
from pathlib import Path

import numpy as np
from regelsuche_srbench_equations import predict as evaluate_equation
from regelsuche_srbench_equations import submission_expression
from sklearn.base import BaseEstimator, RegressorMixin
from sklearn.utils.validation import check_array, check_is_fitted, check_X_y


PROFILES = ("joint", "recombined", "expanded", "projected", "decimal", "nested",
            "inner", "shared", "robust", "translated", "recovered")
CV_SELECTIONS = ("cv", "cv_symbolic", "cv_stable", "cv_regularized")
REGULARIZED = frozenset(("ridge", "interaction", "quadratic"))
SELECTIONS = ("parsimonious", "best", "relative", "extrapolation", "guarded", "bounded") + CV_SELECTIONS


def _raw_formula(formula):
    return re.sub(r"\bx(\d+)\b", r"x_\1", formula)


def _cv_diagnostics(fields, selection, rows):
    winner = fields.get("CV_WINNER")
    predictions = int(fields.get("CV_PREDICTIONS", -1))
    scores = {key.removeprefix("CV_MSE_"): float(value) for key, value in fields.items()
              if key.startswith("CV_MSE_")}
    eligible = {"parsimonious", "best", "relative", "bounded"}
    if selection != "cv_symbolic":
        eligible.add("linear")
    if selection == "cv_regularized":
        eligible.update(REGULARIZED)
    if (winner not in scores or not scores.keys() <= eligible or predictions != 2 * rows
            or any(not math.isfinite(mse) or mse < 0 for mse in scores.values())):
        raise ValueError("Inconsistent SDK cross-validation diagnostics")
    diagnostics = dict(cv_winner_=winner, cv_mse_=scores, cv_predictions_=predictions)
    if selection in ("cv_stable", "cv_regularized"):
        if "CV_REJECTED" not in fields:
            raise ValueError("Missing SDK stability diagnostics")
        value = fields["CV_REJECTED"]
        rejected = value.split(",") if value else []
        if (rejected != sorted(set(rejected)) or not set(rejected) <= scores.keys()
                or winner in rejected):
            raise ValueError("Inconsistent SDK stability diagnostics")
        diagnostics["cv_rejected_"] = rejected
    models = {key.removeprefix("CV_MODEL_"): value for key, value in fields.items()
              if key.startswith("CV_MODEL_")}
    if selection == "cv_regularized":
        # A full refit may be available even when a fold failed. Keep unstable refits for analysis.
        if (not models.keys() <= REGULARIZED or not (scores.keys() & REGULARIZED) <= models.keys()
                or any(not value.strip() for value in models.values())
                or winner in REGULARIZED and models[winner] != fields.get("FORMULA")):
            raise ValueError("Inconsistent SDK regularized models")
        diagnostics["cv_models_"] = {name: _raw_formula(value) for name, value in models.items()}
    elif models:
        raise ValueError("Unexpected SDK regularized models")
    return diagnostics


def _columns(X):
    if not hasattr(X, "columns"):
        return None
    names = tuple(map(str, X.columns))
    if len(set(names)) != len(names):
        raise ValueError("SRBench needs distinct feature names")
    return names


class RegelsucheRegressor(RegressorMixin, BaseEstimator):
    """Select a validated equation on the original feature and target units."""

    def __init__(self, max_time=45, profile="joint", selection="parsimonious", export_candidates=False):
        self.profile = profile
        self.selection = selection
        self.max_time = max_time
        self.export_candidates = export_candidates

    def fit(self, X, y):
        start = time.monotonic()
        # A failed refit must not expose the previous formula or selection evidence.
        for key in ("raw_model_", "symbolic_model_", "candidate_count_", "rank_", "family_",
                    "n_features_in_", "feature_names_in_", "cv_winner_", "cv_mse_", "cv_predictions_",
                    "cv_rejected_", "cv_models_", "candidate_models_", "raw_candidates_"):
            self.__dict__.pop(key, None)
        if not math.isfinite(self.max_time) or self.max_time <= 0:
            raise ValueError("max_time must be positive and finite")
        if self.profile not in PROFILES:
            raise ValueError(f"Unknown profile {self.profile!r}, expected one of {PROFILES}")
        if self.selection not in SELECTIONS:
            raise ValueError(f"Unknown selection {self.selection!r}, expected one of {SELECTIONS}")
        if not isinstance(self.export_candidates, bool):
            raise ValueError("export_candidates must be a boolean")
        if self.export_candidates and self.selection in CV_SELECTIONS:
            raise ValueError("Candidate export is unsupported with cross-validation selections")
        names = _columns(X)
        data, targets = check_X_y(X, y, dtype=np.float64, y_numeric=True)
        rows, columns = data.shape
        if rows < 8:
            raise ValueError("The equation SDK requires at least eight training rows")
        if self.selection in CV_SELECTIONS and rows < 12:
            raise ValueError("Cross-validation requires at least twelve training rows")
        matrix = np.empty((rows, columns + 1), dtype=">f8")
        matrix[:, :-1], matrix[:, -1] = data, targets
        request = struct.pack(">ii", rows, columns) + matrix.tobytes()
        prefix = os.environ.get("CONDA_PREFIX", sys.prefix)
        classpath = os.environ.get(
            "REGELSUCHE_CLASSPATH", str(Path(prefix) / "share" / "regelsuche" / "*")
        )
        command = [
            "java",
            "-XX:ActiveProcessorCount=1",
            "-cp",
            classpath,
            "de.regelsuche.sdk.discovery.cli.EquationFitCli",
            "--profile", self.profile,
            "--selection", self.selection,
        ]
        if self.export_candidates:
            command.extend(("--export-candidates", "true"))
        run = subprocess.run(
            command,
            input=request,
            capture_output=True,
            timeout=max(0.0, self.max_time - (time.monotonic() - start)),
            check=False,
        )
        if run.returncode:
            raise RuntimeError(run.stderr.decode("utf-8", errors="replace").strip())
        fields = {}
        for line in run.stdout.decode("utf-8").splitlines():
            key, sep, value = line.partition("\t")
            if sep:
                if key in fields:
                    raise ValueError(f"Duplicate SDK output {key}")
                fields[key] = value
        if fields.get("PROFILE") != self.profile or fields.get("SELECTION") != self.selection:
            raise ValueError("SDK did not confirm profile and selection. Rebuild the patched SDK.")
        if not fields.get("FORMULA") or not fields.get("FAMILY"):
            raise ValueError("Expected one validated SDK equation with family")
        cv = _cv_diagnostics(fields, self.selection, rows) if self.selection in CV_SELECTIONS else {}
        rank, count = int(fields.get("RANK", -1)), int(fields.get("CANDIDATES", -1))
        winner = cv.get("cv_winner_")
        if winner == "linear" or winner in REGULARIZED:
            if rank != 0 or count != 0 or fields["FAMILY"] != winner:
                raise ValueError("Inconsistent SDK reference family or rank")
        elif not 1 <= rank <= count:
            raise ValueError("Inconsistent SDK rank")
        raw = _raw_formula(fields["FORMULA"])
        symbolic = submission_expression(raw, columns)
        raw_candidates, candidates = _candidate_export(fields, self.export_candidates, count, rank, raw, columns)
        if time.monotonic() - start > self.max_time:
            raise TimeoutError("Regelsuche exceeded its fit budget")
        self.__dict__.update(cv)
        self.candidate_count_ = count
        self.rank_ = rank
        self.family_ = fields["FAMILY"]
        self.raw_model_ = raw
        self.symbolic_model_ = symbolic
        self.n_features_in_ = columns
        if self.export_candidates:
            self.raw_candidates_ = raw_candidates
            self.candidate_models_ = candidates
        if names is not None:
            self.feature_names_in_ = np.asarray(names, dtype=object)
        return self

    def predict(self, X):
        check_is_fitted(self, "raw_model_")
        names = _columns(X)
        if names is not None and hasattr(self, "feature_names_in_"):
            if names != tuple(self.feature_names_in_):
                raise ValueError("Feature names or their order differ from training")
        data = check_array(X, dtype=np.float64)
        if data.shape[1] != self.n_features_in_:
            raise ValueError("Wrong number of features")
        return evaluate_equation(self.raw_model_, data)


def _candidate_export(fields, enabled, count, rank, raw, columns):
    exported = {key: value for key, value in fields.items() if key.startswith("CANDIDATE_")}
    if not enabled:
        if exported or "EXPORT_CANDIDATES" in fields:
            raise ValueError("Unexpected SDK candidate export")
        return (), ()
    expected = {f"CANDIDATE_{i}" for i in range(1, count + 1)}
    if fields.get("EXPORT_CANDIDATES") != "true" or exported.keys() != expected:
        raise ValueError("SDK did not export the complete final candidate ranking")
    raw_candidates = tuple(_raw_formula(exported[f"CANDIDATE_{i}"]) for i in range(1, count + 1))
    if raw_candidates[rank - 1] != raw:
        raise ValueError("SDK selected equation disagrees with its exported rank")
    return raw_candidates, tuple(submission_expression(value, columns) for value in raw_candidates)


def model(est, X=None):
    """Use complete identifier tokens so x1, x10 and exchanged names stay distinct."""
    check_is_fitted(est, "symbolic_model_")
    return _named_formula(est.symbolic_model_, est, X)


def candidates(est, X=None):
    """Return every exported final candidate in its SDK order, without refitting."""
    check_is_fitted(est, "candidate_models_")
    return [_named_formula(formula, est, X) for formula in est.candidate_models_]


def _named_formula(formula, est, X):
    names = _columns(X)
    if names is None:
        names = getattr(est, "feature_names_in_", None)
    if names is None:
        return formula
    if len(names) != est.n_features_in_:
        raise ValueError("Wrong number of feature names")
    if hasattr(est, "feature_names_in_") and tuple(names) != tuple(
        est.feature_names_in_
    ):
        raise ValueError("Feature names or their order differ from training")

    def replace(token):
        name = names[int(token.group(1))]
        if (
            name.isidentifier()
            and not keyword.iskeyword(name)
            and name not in ("E", "I", "pi")
        ):
            return name
        return "Symbol(" + repr(str(name)) + ")"

    return re.sub(r"\bx_(\d+)\b", replace, formula)


est = RegelsucheRegressor()
eval_kwargs = {"scale_x": False, "scale_y": False, "use_dataframe": True}
