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
PORTFOLIO_NAMES = ("bidirectional", "projected-response", "polynomial-modulation", "additive-knots", "log-integral")
PROVIDER_NAMES = PORTFOLIO_NAMES + ("knot-interactions", "dynamic-sparse")


def _provider_request(provider, provider_config):
    """Validate transport choices; Java owns typed limits and mathematical configuration."""
    if not isinstance(provider, str) or not provider or len(provider) > 256:
        raise ValueError("provider must be an explicit provider name or comma-separated portfolio")
    names = PORTFOLIO_NAMES if provider == "portfolio" else tuple(provider.split(","))
    if names != ("none",) and (len(names) != len(set(names)) or not set(names) <= set(PROVIDER_NAMES)):
        raise ValueError("Unknown or duplicate equation provider")
    if provider_config is not None:
        if provider != "none":
            raise ValueError("Use provider or provider_config, never both")
        if (not isinstance(provider_config, str) or len(provider_config) > 16_384
                or not provider_config.startswith(("equation-providers/v1;", "equation-providers/v2;"))):
            raise ValueError("provider_config must be a canonical v1 or v2 configuration string")
        return ["--provider-config", provider_config], None
    return ([] if names == ("none",) else ["--provider", provider]), names


def _configuration_names(configuration):
    """Read only provider identities; typed limits are validated by the SDK, without a Python copy."""
    parts = configuration.split(";")
    entries = [part.split("=", 1) for part in parts[1:]]
    if any(len(entry) != 2 for entry in entries) or len({entry[0] for entry in entries}) != len(entries):
        raise ValueError("Invalid SDK provider configuration identity")
    fields = dict(entries)
    if parts[0] == "equation-providers/v1":
        names = (fields.get("provider"),)
        if names not in (("none",), ("bidirectional",)):
            raise ValueError("Invalid SDK legacy provider identity")
    elif parts[0] == "equation-providers/v2":
        count = int(fields.get("count", "0"))
        if not 1 <= count <= len(PROVIDER_NAMES) or str(count) != fields["count"]:
            raise ValueError("Invalid SDK provider count")
        names = tuple(fields.get(f"provider{i}") for i in range(count))
        if len(set(names)) != count or not set(names) <= set(PROVIDER_NAMES):
            raise ValueError("Invalid SDK portfolio identity")
    else:
        raise ValueError("Unsupported SDK provider identity")
    return names


def _provider_diagnostics(fields, requested, expected_names, configuration, selection):
    evidence = {key: value for key, value in fields.items()
                if key.startswith(("PROVIDER_", "CV_SEARCH_")) or key in
                ("CV_SEARCHES", "OPTIONAL_WORK", "RANKING_VALIDATION_PREDICTIONS")}
    if not requested:
        if evidence:
            raise ValueError("Unexpected SDK provider diagnostics")
        return {}
    actual = fields.get("PROVIDER_CONFIGURATION", "")
    names = tuple(fields.get("PROVIDER_NAMES", "").split(","))
    if (not actual or configuration is not None and actual != configuration
            or expected_names is not None and names != expected_names
            or names != _configuration_names(actual)):
        raise ValueError("SDK did not confirm the requested provider configuration")
    if selection in CV_SELECTIONS:
        if fields.get("CV_SEARCHES") != "7":
            raise ValueError("SDK did not report all seven configured searches")
        for i in range(1, 8):
            if names != ("none",) and fields.get(f"CV_SEARCH_{i}_PROVIDER_CONFIGURATION") != actual:
                raise ValueError("SDK fold provider configuration differs")
        for key in evidence:
            match = re.match(r"CV_SEARCH_(\d+)_", key)
            if match and not 1 <= int(match.group(1)) <= 7:
                raise ValueError("Unexpected SDK fold evidence")
    return dict(provider_configuration_=actual, provider_names_=names, provider_evidence_=evidence)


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

    def __init__(self, max_time=45, profile="joint", selection="parsimonious", export_candidates=False,
                 provider="none", provider_config=None):
        self.profile = profile
        self.selection = selection
        self.max_time = max_time
        self.export_candidates = export_candidates
        self.provider = provider
        self.provider_config = provider_config

    def fit(self, X, y):
        start = time.monotonic()
        # A failed refit must not expose the previous formula or selection evidence.
        for key in ("raw_model_", "symbolic_model_", "candidate_count_", "rank_", "family_",
                    "n_features_in_", "feature_names_in_", "cv_winner_", "cv_mse_", "cv_predictions_",
                    "cv_rejected_", "cv_models_", "candidate_models_", "raw_candidates_", "candidate_sources_",
                    "candidate_symbolic_ranks_", "pool_count_", "selected_pool_index_", "provider_configuration_",
                    "provider_names_", "provider_evidence_"):
            self.__dict__.pop(key, None)
        if not math.isfinite(self.max_time) or self.max_time <= 0:
            raise ValueError("max_time must be positive and finite")
        if self.profile not in PROFILES:
            raise ValueError(f"Unknown profile {self.profile!r}, expected one of {PROFILES}")
        if self.selection not in SELECTIONS:
            raise ValueError(f"Unknown selection {self.selection!r}, expected one of {SELECTIONS}")
        if not isinstance(self.export_candidates, bool):
            raise ValueError("export_candidates must be a boolean")
        provider_args, provider_names = _provider_request(self.provider, self.provider_config)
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
        command.extend(provider_args)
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
        providers = _provider_diagnostics(fields, bool(provider_args), provider_names, self.provider_config, self.selection)
        rank, count = int(fields.get("RANK", -1)), int(fields.get("CANDIDATES", -1))
        winner = cv.get("cv_winner_")
        if winner == "linear" or winner in REGULARIZED:
            if rank != 0 or count != 0 or fields["FAMILY"] != winner:
                raise ValueError("Inconsistent SDK reference family or rank")
        elif not 1 <= rank <= count:
            raise ValueError("Inconsistent SDK rank")
        raw = _raw_formula(fields["FORMULA"])
        symbolic = submission_expression(raw, columns)
        exported = _candidate_export(fields, self.export_candidates, count, rank, raw, columns, self.selection, cv)
        if time.monotonic() - start > self.max_time:
            raise TimeoutError("Regelsuche exceeded its fit budget")
        self.__dict__.update(cv)
        self.__dict__.update(providers)
        self.__dict__.update(exported)
        self.candidate_count_ = count
        self.rank_ = rank
        self.family_ = fields["FAMILY"]
        self.raw_model_ = raw
        self.symbolic_model_ = symbolic
        self.n_features_in_ = columns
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


def _candidate_export(fields, enabled, count, rank, raw, columns, selection, cv):
    exported = {key: value for key, value in fields.items() if key.startswith("CANDIDATE_")}
    metadata = {key: value for key, value in fields.items() if key.startswith("POOL_")}
    if not enabled:
        if exported or metadata or "EXPORT_CANDIDATES" in fields:
            raise ValueError("Unexpected SDK candidate export")
        return {}
    cross_validated = selection in CV_SELECTIONS
    pool_count = int(fields.get("POOL_SIZE", -1)) if cross_validated else count
    selected = int(fields.get("POOL_SELECTED_INDEX", -1)) if cross_validated else rank
    if not 1 <= selected <= pool_count or pool_count > 1_000_000:
        raise ValueError("Invalid SDK candidate pool size or selected index")
    expected = {f"CANDIDATE_{i}" for i in range(1, pool_count + 1)}
    if fields.get("EXPORT_CANDIDATES") != "true" or exported.keys() != expected:
        raise ValueError("SDK did not export the complete final candidate pool")
    raw_candidates = tuple(_raw_formula(exported[f"CANDIDATE_{i}"]) for i in range(1, pool_count + 1))
    if raw_candidates[selected - 1] != raw:
        raise ValueError("SDK selected equation disagrees with its exported pool index")
    sources = ("symbolic",) * pool_count
    ranks = tuple(range(1, pool_count + 1))
    if cross_validated:
        expected_metadata = {"POOL_SIZE", "POOL_SELECTED_INDEX", "POOL_SYMBOLIC_COUNT"}
        expected_metadata.update(f"POOL_SOURCE_{i}" for i in range(1, pool_count + 1))
        expected_metadata.update(f"POOL_SYMBOLIC_RANK_{i}" for i in range(1, pool_count + 1))
        if metadata.keys() != expected_metadata:
            raise ValueError("Incomplete SDK candidate provenance")
        symbolic = int(fields["POOL_SYMBOLIC_COUNT"])
        sources = tuple(fields[f"POOL_SOURCE_{i}"] for i in range(1, pool_count + 1))
        ranks = tuple(int(fields[f"POOL_SYMBOLIC_RANK_{i}"]) for i in range(1, pool_count + 1))
        references = ("linear", "ridge", "interaction", "quadratic") if selection == "cv_regularized" else (
            () if selection == "cv_symbolic" else ("linear",))
        tail = sources[symbolic:]
        if (not 0 <= symbolic <= pool_count or sources[:symbolic] != ("symbolic",) * symbolic
                or ranks != tuple(range(1, symbolic + 1)) + (0,) * (pool_count - symbolic)
                or tail != tuple(name for name in references if name in tail)):
            raise ValueError("Inconsistent SDK candidate provenance")
        if rank > 0:
            if count != symbolic or selected != rank:
                raise ValueError("SDK symbolic rank differs from its final pool")
        elif sources[selected - 1] != cv["cv_winner_"]:
            raise ValueError("SDK reference winner differs from its final pool")
        if selection == "cv_regularized":
            models = cv["cv_models_"]
            if set(tail) & REGULARIZED != models.keys() or any(
                    raw_candidates[sources.index(name)] != model for name, model in models.items()):
                raise ValueError("SDK regularized refits differ from its final pool")
    elif metadata:
        raise ValueError("Unexpected SDK cross-validation pool metadata")
    return dict(raw_candidates_=raw_candidates,
                candidate_models_=tuple(submission_expression(value, columns) for value in raw_candidates),
                candidate_sources_=sources, candidate_symbolic_ranks_=ranks,
                pool_count_=pool_count, selected_pool_index_=selected)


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
