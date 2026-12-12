"""Synthetic transport controls for the full public provider catalog.

No released benchmark sample, target, or catalog identifier is used here.
Run with the installed SDK and research/srbench/experiment on PYTHONPATH.
"""

import importlib.util
from pathlib import Path

import numpy as np
import pandas as pd
import pytest
from methods.regelsuche.regressor import RegelsucheRegressor, candidates, model
from sklearn.base import clone


PROVIDERS = (
    "bidirectional", "projected-response", "polynomial-modulation", "additive-knots",
    "log-integral", "knot-interactions", "dynamic-sparse",
)
SELECTIONS = ("cv", "cv_symbolic", "cv_stable", "cv_regularized")


@pytest.fixture(scope="module")
def affine_samples():
    data = pd.DataFrame({"position": np.linspace(.25, 2.25, 32)})
    return data, 2 * data["position"].to_numpy() + 3


@pytest.fixture(scope="module")
def worker():
    path = Path(__file__).resolve().parents[1] / "srbf" / "worker.py"
    spec = importlib.util.spec_from_file_location("provider_catalog_worker", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


@pytest.mark.parametrize("provider", PROVIDERS)
def test_each_named_provider_reaches_installed_sdk(provider, affine_samples):
    x, y = affine_samples
    estimator = clone(RegelsucheRegressor(provider=provider, export_candidates=True)).fit(x, y)
    assert estimator.provider_names_ == (provider,)
    assert candidates(estimator)[estimator.selected_pool_index_ - 1] == model(estimator)
    assert len(candidates(estimator)) == estimator.pool_count_
    holdout = pd.DataFrame({"position": [-3.25, 4.5]})
    np.testing.assert_allclose(estimator.predict(holdout), [-3.5, 12.], atol=1e-8)


@pytest.mark.parametrize("provider", PROVIDERS)
def test_each_named_provider_reaches_real_worker(provider, affine_samples, worker):
    x, y = affine_samples
    options = dict(provider=provider, max_time=45)
    state = worker.load(options)
    result = worker.fit(x.to_numpy(), y, x_val=object(), variables=["position"],
                        meta=object(), options=options, state=state)
    extra = result["extra"]
    assert extra["provider"] == provider
    configuration = extra["provider_configuration"]
    identity = "provider" if configuration.startswith("equation-providers/v1;") else "provider0"
    assert f";{identity}={provider};" in configuration
    assert result["expression"] == result["candidates"][extra["selected_pool_index"] - 1]
    assert len(result["candidates"]) == extra["pool_candidate_count"]
    assert len(result["candidate_extras"]["sdk_rank"]) == len(result["candidates"])


@pytest.fixture(scope="module")
def interactive_configuration(affine_samples):
    x, y = affine_samples
    estimator = RegelsucheRegressor(provider="additive-knots,dynamic-sparse").fit(x, y)
    original = estimator.provider_configuration_
    assert ";allocation=FAIR;" in original
    return original.replace(";allocation=FAIR;", ";allocation=INTERACTIVE;")


@pytest.mark.parametrize("selection", SELECTIONS)
def test_interactive_sparse_configuration_survives_all_cv_searches(
        selection, affine_samples, interactive_configuration):
    x, y = affine_samples
    estimator = clone(RegelsucheRegressor(selection=selection,
                                         provider_config=interactive_configuration,
                                         export_candidates=True)).fit(x, y)
    assert estimator.provider_names_ == ("additive-knots", "dynamic-sparse")
    assert estimator.provider_configuration_ == interactive_configuration
    assert estimator.provider_evidence_["CV_SEARCHES"] == "7"
    for index in range(1, 8):
        assert estimator.provider_evidence_[f"CV_SEARCH_{index}_PROVIDER_CONFIGURATION"] == interactive_configuration
    assert candidates(estimator)[estimator.selected_pool_index_ - 1] == model(estimator)
    np.testing.assert_allclose(estimator.predict(x), y, atol=1e-8)


@pytest.mark.parametrize("selection", SELECTIONS)
def test_worker_preserves_interactive_sparse_cv_pool_and_holdout_boundary(
        selection, affine_samples, interactive_configuration, worker):
    x, y = affine_samples
    options = dict(selection=selection, provider_config=interactive_configuration, max_time=45)
    state = worker.load(options)
    result = worker.fit(x.to_numpy(), y, x_val=object(), variables=["position"],
                        meta=object(), options=options, state=state)
    extra = result["extra"]
    assert extra["provider_configuration"] == interactive_configuration
    assert extra["provider_evidence"]["CV_SEARCHES"] == "7"
    assert extra["candidate_export"] == "complete_final_pool"
    assert len(result["candidates"]) == extra["pool_candidate_count"]
    assert result["expression"] == result["candidates"][extra["selected_pool_index"] - 1]
    assert len(result["candidate_extras"]["sdk_rank"]) == len(result["candidates"])
