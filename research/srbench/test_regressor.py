"""Run with the SRBench checkout's experiment directory on PYTHONPATH."""
import pickle

import numpy as np
import pandas as pd
import pytest
import sympy as sp
from methods.regelsuche.regressor import RegelsucheRegressor, model
from sklearn.base import clone


def test_java_fit_prediction_symbolic_model_and_clone():
    data = np.linspace(-2, 2, 72)
    x = pd.DataFrame({"position": data})
    y = 2 * data + 3
    est = clone(RegelsucheRegressor()).fit(x, y)
    held_out = pd.DataFrame({"position": [-3.25, 4.5]})
    np.testing.assert_allclose(est.predict(held_out), [-3.5, 12.0], atol=1e-8)
    symbol = sp.Symbol("position")
    formula = sp.sympify(model(est), locals={"position": symbol})
    assert formula.free_symbols == {symbol}
    np.testing.assert_allclose(
        sp.lambdify(symbol, formula, "numpy")(held_out["position"]),
        est.predict(held_out),
    )
    restored = pickle.loads(pickle.dumps(est))
    np.testing.assert_equal(restored.predict(held_out), est.predict(held_out))
    with pytest.raises(ValueError, match="order differ"):
        restored.predict(held_out.rename(columns={"position": "other"}))


def test_columns_are_substituted_simultaneously_and_constants_broadcast():
    est = RegelsucheRegressor()
    est.n_features_in_ = 11
    est.symbolic_model_ = "x_1 + x_10"
    est.raw_model_ = "2"
    columns = ["c" + str(i) for i in range(11)]
    columns[1], columns[10] = "x_10", "new_name"
    x = pd.DataFrame(np.zeros((3, 11)), columns=columns)
    assert model(est, x) == "x_10 + new_name"
    np.testing.assert_array_equal(est.predict(x), [2.0, 2.0, 2.0])


def test_rejects_empty_budget_and_short_training_data():
    x = np.arange(10.0).reshape(-1, 1)
    with pytest.raises(ValueError, match="max_time"):
        RegelsucheRegressor(max_time=0).fit(x, x[:, 0])
    with pytest.raises(ValueError, match="eight"):
        RegelsucheRegressor().fit(x[:7], x[:7, 0])


def test_nondefault_configuration_and_diagnostics_survive_clone():
    x = np.linspace(-2, 2, 64).reshape(-1, 1)
    est = clone(RegelsucheRegressor(profile="robust", selection="bounded"))
    est.fit(x, x[:, 0] * 2 + 3)
    assert (est.profile, est.selection) == ("robust", "bounded")
    assert 1 <= est.rank_ <= est.candidate_count_
    assert est.family_
    np.testing.assert_allclose(est.predict(x), 2 * x[:, 0] + 3, atol=1e-8)


@pytest.mark.parametrize("profile", ["translated", "recovered"])
def test_new_candidate_profiles_use_the_same_regularized_selection(profile):
    x = np.arange(-8., 9.).reshape(-1, 1)
    y = 2 * x[:, 0] + 3
    est = clone(RegelsucheRegressor(profile=profile, selection="cv_regularized")).fit(x, y)
    assert est.profile == profile and est.selection == "cv_regularized"
    assert est.cv_predictions_ == 2 * len(y)
    assert est.cv_winner_ in est.cv_mse_
    assert est.cv_winner_ not in est.cv_rejected_
    np.testing.assert_allclose(est.predict([[-3.25], [4.5]]), [-3.5, 12.], atol=1e-8)


@pytest.mark.parametrize("kwargs", [{"profile": "unknown"}, {"selection": "oracle"}])
def test_rejects_bad_options_before_launch(kwargs):
    x = np.arange(10.0).reshape(-1, 1)
    with pytest.raises(ValueError, match="Unknown"):
        RegelsucheRegressor(**kwargs).fit(x, x[:, 0])


@pytest.mark.parametrize("provider", ["projected-response", "polynomial-modulation", "additive-knots",
                                     "log-integral", "knot-interactions", "portfolio"])
def test_typed_providers_reach_real_sdk_and_keep_configuration_after_clone(provider):
    x = np.linspace(.25, 2.25, 96).reshape(-1, 1)
    y = 2*x[:, 0] + 3
    est = clone(RegelsucheRegressor(provider=provider, export_candidates=True)).fit(x, y)
    expected = ("bidirectional", "projected-response", "polynomial-modulation", "additive-knots", "log-integral")
    assert est.provider_names_ == (expected if provider == "portfolio" else (provider,))
    assert est.provider_configuration_.startswith("equation-providers/v2;")
    assert est.pool_count_ == est.candidate_count_ == len(est.candidate_models_)
    assert est.selected_pool_index_ == est.rank_
    np.testing.assert_allclose(est.predict([[.1], [3.]]), [3.2, 9.], atol=1e-8)


def test_knot_interactions_reach_real_sdk_and_export_the_selected_predictor():
    random = np.random.default_rng(71273)
    x = random.uniform(-1.5, 1.5, (160, 2))
    y = .2 + 1.4*np.abs(x[:, 0]+.31)*np.abs(x[:, 1]-.47)
    est = RegelsucheRegressor(provider="knot-interactions", selection="best", export_candidates=True).fit(x, y)
    assert est.provider_names_ == ("knot-interactions",)
    assert est.family_ == "provider_knot_interactions"
    assert est.raw_candidates_[est.selected_pool_index_-1] == est.raw_model_
    external = random.uniform(-2.25, 2.25, (192, 2))
    expected = .2 + 1.4*np.abs(external[:, 0]+.31)*np.abs(external[:, 1]-.47)
    np.testing.assert_allclose(est.predict(external), expected, atol=1e-5, rtol=1e-5)


@pytest.mark.parametrize("selection", ["cv", "cv_symbolic", "cv_stable", "cv_regularized"])
def test_real_configured_cv_exports_complete_final_pool_with_reference_provenance(selection):
    from methods.regelsuche.regressor import candidates

    x = pd.DataFrame({"position": np.arange(-12., 13.)})
    y = 2*x["position"] + 3
    est = RegelsucheRegressor(selection=selection, provider="bidirectional", export_candidates=True).fit(x, y)
    assert est.provider_names_ == ("bidirectional",)
    assert est.provider_evidence_["CV_SEARCHES"] == "7"
    for i in range(1, 8):
        assert est.provider_evidence_[f"CV_SEARCH_{i}_PROVIDER_CONFIGURATION"] == est.provider_configuration_
    assert est.pool_count_ == len(candidates(est))
    assert candidates(est)[est.selected_pool_index_-1] == model(est)
    symbolic = sum(source == "symbolic" for source in est.candidate_sources_)
    assert est.candidate_symbolic_ranks_[:symbolic] == tuple(range(1, symbolic+1))
    if selection == "cv_symbolic":
        assert symbolic == est.pool_count_ == est.candidate_count_
        assert est.selected_pool_index_ == est.rank_
    else:
        assert est.cv_winner_ == "linear"
        assert (est.rank_, est.candidate_count_) == (0, 0)
        assert est.selected_pool_index_ == symbolic+1
        expected = ("linear", "ridge", "quadratic") if selection == "cv_regularized" else ("linear",)
        assert est.candidate_sources_[symbolic:] == expected
        assert est.candidate_symbolic_ranks_[symbolic:] == (0,)*len(expected)
    np.testing.assert_allclose(est.predict(pd.DataFrame({"position": [-3.25, 4.5]})), [-3.5, 12.], atol=1e-8)


def test_canonical_provider_replay_and_refit_clear_old_configuration_evidence():
    x = np.arange(24.).reshape(-1, 1)
    y = 2*x[:, 0] + 3
    original = RegelsucheRegressor(provider="additive-knots").fit(x, y)
    replay = clone(RegelsucheRegressor(provider_config=original.provider_configuration_)).fit(x, y)
    assert replay.raw_model_ == original.raw_model_
    assert replay.provider_configuration_ == original.provider_configuration_
    replay.set_params(provider_config=None).fit(x, y)
    assert not hasattr(replay, "provider_configuration_")
    assert not hasattr(replay, "provider_evidence_")
    with pytest.raises(RuntimeError, match="noncanonical"):
        replay.set_params(provider_config=original.provider_configuration_+";unknown=1").fit(x, y)
    assert not hasattr(replay, "raw_model_")


def test_real_srbf_worker_exports_reference_pool_and_confirmed_provider_identity():
    import importlib.util
    from pathlib import Path

    path = Path(__file__).resolve().parents[1] / "srbf" / "worker.py"
    spec = importlib.util.spec_from_file_location("regelsuche_worker_control", path)
    worker = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(worker)
    x = np.arange(-12., 13.).reshape(-1, 1)
    options = dict(selection="cv_regularized", provider="additive-knots", max_time=30)
    state = worker.load(options)
    result = worker.fit(x, 2*x[:, 0]+3, x_val=object(), variables=["position"],
                        meta=object(), options=options, state=state)
    extra = result["extra"]
    assert extra["sdk_selected_rank"] == extra["sdk_candidate_count"] == 0
    assert result["expression"] == result["candidates"][extra["selected_pool_index"]-1]
    assert len(result["candidates"]) == extra["pool_candidate_count"]
    assert result["candidate_extras"]["source"][-3:] == ["linear", "ridge", "quadratic"]
    assert result["candidate_extras"]["sdk_rank"][-3:] == [0, 0, 0]
    assert extra["candidate_export"] == "complete_final_pool"
    assert "provider_configuration" in extra, "worker must retain the SDK-confirmed typed limits"
    assert extra["provider_configuration"].startswith("equation-providers/v2;")
    assert extra["provider_evidence"]["CV_SEARCHES"] == "7"


def test_old_sdk_must_not_silently_run_default(monkeypatch):
    import subprocess
    x = np.arange(10.0).reshape(-1, 1)
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: subprocess.CompletedProcess(
        a, 0, stdout=b"FORMULA\tx0\n", stderr=b""))
    with pytest.raises(ValueError, match="did not confirm"):
        RegelsucheRegressor(profile="nested").fit(x, x[:, 0])


def test_cv_clones_and_exports_the_linear_winner_without_stale_evidence():
    from sklearn.exceptions import NotFittedError

    x = pd.DataFrame({"position": np.arange(-8., 9.)})
    y = 2 * x["position"] + 3
    est = clone(RegelsucheRegressor(selection="cv")).fit(x, y)
    assert est.cv_winner_ == "linear"
    assert est.cv_mse_["linear"] < 1e-20
    assert est.cv_predictions_ == 2 * len(y)
    assert (est.rank_, est.candidate_count_) == (0, 0)
    holdout = pd.DataFrame({"position": [-3.25, 4.5]})
    np.testing.assert_allclose(est.predict(holdout), [-3.5, 12.0], atol=1e-10)
    symbol = sp.Symbol("position")
    formula = sp.sympify(model(est), locals={"position": symbol})
    np.testing.assert_allclose(sp.lambdify(symbol, formula, "numpy")(holdout["position"]),
                               est.predict(holdout))
    est.set_params(selection="cv_symbolic").fit(x, y)
    assert est.cv_winner_ in est.cv_mse_ and "linear" not in est.cv_mse_
    assert 1 <= est.rank_ <= est.candidate_count_
    est.set_params(selection="best").fit(x, y)
    assert not any(hasattr(est, key) for key in ("cv_winner_", "cv_predictions_", "cv_mse_"))
    with pytest.raises(ValueError, match="twelve"):
        est.set_params(selection="cv").fit(x.iloc[:11], y.iloc[:11])
    with pytest.raises(NotFittedError):
        est.predict(holdout)


@pytest.mark.parametrize("selection,winner,rank,count,predictions,mse", [
    ("cv", "linear", 1, 1, 24, 0.), ("cv", "best", 0, 0, 24, 0.),
    ("cv_symbolic", "linear", 0, 0, 24, 0.), ("cv", "linear", 0, 0, 23, 0.),
    ("cv", "linear", 0, 0, 24, float("nan")),
])
def test_bad_cv_metadata_is_rejected(monkeypatch, selection, winner, rank, count, predictions, mse):
    import subprocess
    data = (f"PROFILE\tjoint\nSELECTION\t{selection}\nFAMILY\tfixture\nFORMULA\tx0\n"
            f"RANK\t{rank}\nCANDIDATES\t{count}\nCV_WINNER\t{winner}\n"
            f"CV_PREDICTIONS\t{predictions}\nCV_MSE_{winner}\t{mse}\n").encode()
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: subprocess.CompletedProcess(
        a, 0, stdout=data, stderr=b""))
    x = np.arange(12.0).reshape(-1, 1)
    with pytest.raises(ValueError):
        RegelsucheRegressor(selection=selection).fit(x, x[:, 0])


def test_stability_diagnostics_are_explicit_and_cleared_on_refit():
    x = np.arange(-7., 8.).reshape(-1, 1)
    y = 2 * x[:, 0] + 3
    est = clone(RegelsucheRegressor(selection="cv_stable")).fit(x, y)
    assert est.cv_winner_ == "linear"
    assert est.cv_rejected_ == []
    est.set_params(selection="cv").fit(x, y)
    assert not hasattr(est, "cv_rejected_")


@pytest.mark.parametrize("rejected", [None, "linear", "relative", "best,best", "bounded,best"])
def test_stability_diagnostics_reject_missing_or_inconsistent_rules(rejected):
    from methods.regelsuche.regressor import _cv_diagnostics

    fields = {"CV_WINNER": "linear", "CV_PREDICTIONS": "24", "CV_MSE_linear": "2",
              "CV_MSE_best": "1", "CV_MSE_bounded": "1", "CV_REJECTED": "best,bounded"}
    assert _cv_diagnostics(fields, "cv_stable", 12)["cv_rejected_"] == ["best", "bounded"]
    if rejected is None:
        del fields["CV_REJECTED"]
    else:
        fields["CV_REJECTED"] = rejected
    with pytest.raises(ValueError, match="stability"):
        _cv_diagnostics(fields, "cv_stable", 12)


def test_regularized_refits_are_replayable_and_cleared_on_failure():
    from regelsuche_srbench_equations import predict

    x = np.arange(-7., 8.).reshape(-1, 1)
    y = 2 * x[:, 0] + 3
    est = clone(RegelsucheRegressor(selection="cv_regularized")).fit(x, y)
    assert est.cv_winner_ == "linear"
    assert est.cv_models_.keys() == {"ridge", "quadratic"}
    # Standardized ridge with penalty one shrinks this slope by n / (n + 1).
    np.testing.assert_allclose(predict(est.cv_models_["ridge"], x), 3 + 2 * x[:, 0] * 15 / 16)
    with pytest.raises(ValueError, match="twelve"):
        est.fit(x[:11], y[:11])
    assert not any(hasattr(est, key) for key in ("cv_models_", "cv_rejected_", "raw_model_"))


def _regularized_response(monkeypatch, changes):
    import subprocess

    fields = {"PROFILE": "joint", "SELECTION": "cv_regularized", "FAMILY": "interaction",
              "FORMULA": "x0*x1", "RANK": "0", "CANDIDATES": "0", "CV_WINNER": "interaction",
              "CV_PREDICTIONS": "24", "CV_MSE_interaction": "2", "CV_MSE_quadratic": "1",
              "CV_REJECTED": "quadratic", "CV_MODEL_interaction": "x0*x1",
              "CV_MODEL_quadratic": "x0*x0", "CV_MODEL_ridge": "x0+x1"}
    fields.update(changes)
    data = "".join(f"{key}\t{value}\n" for key, value in fields.items() if value is not None).encode()
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: subprocess.CompletedProcess(
        a, 0, stdout=data, stderr=b""))
    x = np.arange(24.).reshape(12, 2)
    return RegelsucheRegressor(selection="cv_regularized").fit(x, x[:, 0] * x[:, 1])


def test_regularized_winner_and_rejected_or_unscored_refits_are_exported(monkeypatch):
    est = _regularized_response(monkeypatch, {})
    assert (est.rank_, est.candidate_count_) == (0, 0)
    assert est.cv_rejected_ == ["quadratic"]
    assert est.cv_models_ == {"interaction": "x_0*x_1", "quadratic": "x_0*x_0", "ridge": "x_0+x_1"}
    assert est.raw_model_ == est.cv_models_[est.cv_winner_]
    np.testing.assert_array_equal(est.predict([[2., 3.]]), [6.])


@pytest.mark.parametrize("changes", [
    {"CV_MODEL_unknown": "x0"}, {"CV_MODEL_quadratic": None}, {"CV_MODEL_ridge": " "},
    {"CV_REJECTED": None}, {"CV_REJECTED": "interaction"}, {"CV_MODEL_interaction": "x0"},
    {"FORMULA": "x0+x1"}, {"FAMILY": "ridge"}, {"RANK": "1", "CANDIDATES": "1"},
])
def test_bad_regularized_diagnostics_are_rejected(monkeypatch, changes):
    with pytest.raises(ValueError):
        _regularized_response(monkeypatch, changes)
