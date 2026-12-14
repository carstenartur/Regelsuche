"""Opt-in cooperative search budget, with the original end-to-end hard cap retained."""

import subprocess

import numpy as np
import pytest
from sklearn.base import clone

from methods.regelsuche.regressor import RegelsucheRegressor


def test_real_cli_returns_a_validated_fallback_and_deadline_receipt():
    x = np.arange(24.0).reshape(-1, 1)
    est = clone(RegelsucheRegressor(max_time=45, profile="translated", search_time=0)).fit(x, 2*x[:, 0]+3)
    assert est.search_millis_ == 0
    assert est.search_termination_ == "TIME_LIMIT"
    assert est.family_ == "mean"
    assert est.rank_ == est.candidate_count_ == 1
    assert np.isfinite(est.predict(x)).all()


@pytest.mark.parametrize("value", [-1, 45, 3601, float("nan"), float("inf"), True])
def test_invalid_allowance_never_starts_java(value, monkeypatch):
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: pytest.fail("invalid budget started Java"))
    x = np.arange(24.0).reshape(-1, 1)
    with pytest.raises(ValueError, match="search_time"):
        RegelsucheRegressor(search_time=value).fit(x, x[:, 0])


def test_old_sdk_must_not_silently_ignore_an_explicit_deadline(monkeypatch):
    x = np.arange(24.0).reshape(-1, 1)
    output = b"PROFILE\tjoint\nSELECTION\tparsimonious\nFORMULA\t2.0\nFAMILY\tmean\nRANK\t1\nCANDIDATES\t1\n"
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: subprocess.CompletedProcess(a, 0, stdout=output, stderr=b""))
    with pytest.raises(ValueError, match="did not confirm.*deadline"):
        RegelsucheRegressor(search_time=0).fit(x, x[:, 0])


def test_unlimited_cancellation_remains_visible_without_a_fabricated_deadline(monkeypatch):
    x = np.arange(24.0).reshape(-1, 1)
    output = (b"PROFILE\tjoint\nSELECTION\tparsimonious\nFORMULA\t2.0\nFAMILY\tmean\n"
              b"RANK\t1\nCANDIDATES\t1\nSEARCH_TERMINATION\tCANCELLED\n")
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: subprocess.CompletedProcess(a, 0, stdout=output, stderr=b""))
    est = RegelsucheRegressor().fit(x, x[:, 0])
    assert est.search_termination_ == "CANCELLED"
    assert est.search_millis_ is None
    assert est.family_ == "mean"


@pytest.mark.parametrize("value", [float("nan"), float("inf"), -float("inf")])
def test_expired_allowance_does_not_allow_nonfinite_training_data(value, monkeypatch):
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: pytest.fail("nonfinite data started Java"))
    x = np.arange(24.0).reshape(-1, 1)
    y = x[:, 0].copy()
    y[0] = value
    with pytest.raises(ValueError):
        RegelsucheRegressor(search_time=0).fit(x, y)


def test_hard_timeout_is_preserved_and_failed_refit_clears_the_receipt(monkeypatch):
    x = np.arange(24.0).reshape(-1, 1)
    est = RegelsucheRegressor(max_time=45, search_time=0).fit(x, x[:, 0])
    def killed(command, **kwargs):
        assert 0 < kwargs["timeout"] <= 45
        assert command[command.index("--search-millis")+1] == "0"
        raise subprocess.TimeoutExpired(command, kwargs["timeout"])
    monkeypatch.setattr(subprocess, "run", killed)
    with pytest.raises(subprocess.TimeoutExpired):
        est.fit(x, x[:, 0])
    assert not hasattr(est, "raw_model_")
    assert not hasattr(est, "search_termination_")


def test_srbf_worker_retains_the_explicit_deadline_and_completed_candidate_pool():
    import importlib.util
    from pathlib import Path
    path = Path(__file__).resolve().parents[1] / "srbf" / "worker.py"
    spec = importlib.util.spec_from_file_location("deadline_worker_control", path)
    worker = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(worker)
    options = dict(max_time=45, search_time=0)
    state = worker.load(options)
    x = np.arange(24.0).reshape(-1, 1)
    result = worker.fit(x, x[:, 0], x_val=object(), variables=["position"],
                        meta=object(), options=options, state=state)
    assert result["extra"]["search_termination"] == "TIME_LIMIT"
    assert result["extra"]["search_millis"] == 0
    assert len(result["candidates"]) == 1
    assert result["expression"] == result["candidates"][0]
