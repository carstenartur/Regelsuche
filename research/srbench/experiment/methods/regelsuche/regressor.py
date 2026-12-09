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
            "inner", "shared", "robust")
SELECTIONS = ("parsimonious", "best", "relative", "extrapolation", "guarded", "bounded")


def _columns(X):
    if not hasattr(X, "columns"):
        return None
    names = tuple(map(str, X.columns))
    if len(set(names)) != len(names):
        raise ValueError("SRBench needs distinct feature names")
    return names


class RegelsucheRegressor(RegressorMixin, BaseEstimator):
    """Select a validated equation on the original feature and target units."""

    def __init__(self, max_time=45, profile="joint", selection="parsimonious"):
        self.profile = profile
        self.selection = selection
        self.max_time = max_time

    def fit(self, X, y):
        start = time.monotonic()
        if not math.isfinite(self.max_time) or self.max_time <= 0:
            raise ValueError("max_time must be positive and finite")
        if self.profile not in PROFILES:
            raise ValueError(f"Unknown profile {self.profile!r}, expected one of {PROFILES}")
        if self.selection not in SELECTIONS:
            raise ValueError(f"Unknown selection {self.selection!r}, expected one of {SELECTIONS}")
        names = _columns(X)
        data, targets = check_X_y(X, y, dtype=np.float64, y_numeric=True)
        rows, columns = data.shape
        if rows < 8:
            raise ValueError("The equation SDK requires at least eight training rows")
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
        rank, count = int(fields["RANK"]), int(fields["CANDIDATES"])
        if not 1 <= rank <= count:
            raise ValueError("Inconsistent SDK rank")
        raw = re.sub(r"\bx(\d+)\b", r"x_\1", fields["FORMULA"])
        symbolic = submission_expression(raw, columns)
        if time.monotonic() - start > self.max_time:
            raise TimeoutError("Regelsuche exceeded its fit budget")
        self.candidate_count_ = count
        self.rank_ = rank
        self.family_ = fields["FAMILY"]
        self.raw_model_ = raw
        self.symbolic_model_ = symbolic
        self.n_features_in_ = columns
        if names is None:
            self.__dict__.pop("feature_names_in_", None)
        else:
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


def model(est, X=None):
    """Use complete identifier tokens so x1, x10 and exchanged names stay distinct."""
    check_is_fitted(est, "symbolic_model_")
    names = _columns(X)
    if names is None:
        names = getattr(est, "feature_names_in_", None)
    if names is None:
        return est.symbolic_model_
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

    return re.sub(r"\bx_(\d+)\b", replace, est.symbolic_model_)


est = RegelsucheRegressor()
eval_kwargs = {"scale_x": False, "scale_y": False, "use_dataframe": True}
