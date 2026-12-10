"""Small deterministic tests for the experiment boundary, with no external data access."""
import os
import sys
from pathlib import Path

import numpy as np
import pytest

import compare
from benchmark_worker import reference


def test_split_excludes_test_targets_and_matches_cava_order():
    x = np.arange(40, dtype=float).reshape(20, 2)
    y = np.arange(20, dtype=float)
    job, truth, indices = compare.split(x, y, 42)
    assert indices["test"] == [0, 17, 15, 1, 8]
    assert set(indices["train"]).isdisjoint(indices["test"])
    assert job["y"] == y[indices["train"]].tolist()
    y[indices["test"]] = -999
    changed, _, _ = compare.split(x, y, 42)
    assert job == changed
    assert truth.tolist() == indices["test"]


def test_cache_must_match_pinned_bytes(tmp_path):
    name = next(iter(compare.CAVA))
    (tmp_path / (name + ".tsv.gz")).write_bytes(b"not the fixture")
    with pytest.raises(ValueError, match="SHA-256"):
        compare.source(name, tmp_path)


def test_failed_results_never_score():
    truth = np.arange(3)
    for status in ("timeout", "abstain", "not_run", "error"):
        assert "r2" not in compare.score(dict(status=status), truth)
    for prediction in ([0], [1, np.inf, 2]):
        row = compare.score(dict(status="ok", prediction=prediction), truth)
        assert row["status"] == "invalid_predict" and "r2" not in row
    assert compare.score(dict(status="ok", prediction=[2, 1, 0]), truth)["r2"] == -3


def test_matrix_and_serial_references():
    assert len(set(compare.METHODS)) == len(compare.METHODS)
    assert compare.PRIMARY in compare.METHODS
    for name in compare.REFERENCES:
        if name != "pysr":
            params = reference(name.removeprefix("sklearn_"), 137).get_params()
            assert params.get("random_state", 137) == 137
            assert params.get("n_jobs", 1) == 1


@pytest.mark.skipif(sys.platform != "linux", reason="Linux CPU affinity")
def test_deadline_kills_a_stalled_worker(tmp_path, monkeypatch):
    (tmp_path / "benchmark_worker.py").write_text("import time\ntime.sleep(30)\n", encoding="utf-8")
    monkeypatch.setattr(compare, "HERE", Path(tmp_path))
    result = compare.run_worker({}, "sklearn_linear", min(os.sched_getaffinity(0)), budget=.15)
    assert result["status"] == "timeout"
    assert result["wall_s"] < 5


def test_audit_rejects_missing_duplicate_and_falsified_measurements(tmp_path, monkeypatch):
    import json
    import audit

    x = np.arange(40, dtype=float).reshape(20, 2)
    y = np.arange(20, dtype=float)
    monkeypatch.setattr(audit, "source", lambda name, cache: (x, y, ["a", "b"]))
    _, target, indices = compare.split(x, y, 42)
    methods = [compare.BASELINE, compare.PRIMARY, "sklearn_linear"]
    spec = dict(suite="smoke", sha256=compare.CAVA, budget_s=45, seeds=[42], methods=methods, cpus=[0],
                splits={f"{k}/42": dict(indices, columns=["a", "b"]) for k in compare.CAVA})
    (tmp_path / "manifest.json").write_text(json.dumps(spec))
    rows = [dict(dataset=k, seed=42, method=m, cpu=0, status="ok", wall_s=1, prediction=target.tolist(),
                 r2=1., mae=0.) for k in compare.CAVA for m in methods]

    def validate(items):
        (tmp_path / "runs.jsonl").write_text("\n".join(map(json.dumps, items)))
        return audit.validate(tmp_path, tmp_path)

    assert len(validate(rows)) == 6
    with pytest.raises(ValueError, match="missing"):
        validate(rows[:-1])
    with pytest.raises(ValueError, match="Duplicate"):
        validate(rows + rows[:1])
    with pytest.raises(ValueError, match="Wrong r2"):
        validate([dict(rows[0], r2=-3.)] + rows[1:])


def test_cv_audit_uses_training_only_and_rejects_missing_or_ineligible_scores():
    from audit import check_cv

    y = np.arange(15.)
    row = dict(method="robust/cv", family="linear", rank=0, candidates=0, cv_predictions=30,
               cv_winner="linear", cv_mse={"linear": 1e-30, "bounded": 0.})
    check_cv(row, y)
    with pytest.raises(ValueError, match="Incomplete"):
        check_cv(dict(row, cv_predictions=29), y)
    with pytest.raises(ValueError, match="Winner"):
        check_cv(dict(row, cv_mse={"bounded": 1., "linear": 2.}), y)
    with pytest.raises(ValueError, match="Invalid CV scores"):
        check_cv(dict(row, method="robust/cv_symbolic"), y)
    with pytest.raises(ValueError, match="Invalid OLS rank"):
        check_cv(dict(row, rank=1), y)


def test_control_protocol_is_stable_and_cv_has_paired_linear_and_symbolic_arms():
    from repeats import PROTOCOLS

    assert len(compare.METHODS) == 30
    assert {"translated/parsimonious", "recovered/parsimonious"} <= set(compare.METHODS)
    assert all("/cv" not in name for name in compare.METHODS)
    for suite in ("cv45", "cv-pmlb90", "cv-vineyard"):
        _, _, methods, budget, _ = PROTOCOLS[suite]
        assert {"robust/cv", "robust/cv_symbolic", "joint/cv", "sklearn_linear"} <= set(methods)
        assert len(set(methods)) == len(methods)
        assert budget == (90 if suite == "cv-pmlb90" else 45)


def test_stability_audit_checks_rejections_and_chooses_the_next_eligible_rule():
    from audit import check_cv

    y = np.arange(15.)
    row = dict(method="robust/cv_stable", family="linear", rank=0, candidates=0, cv_predictions=30,
               cv_winner="linear", cv_mse={"linear": 2., "bounded": 1.}, cv_rejected=["bounded"])
    check_cv(row, y)
    for rejected in (["linear"], ["unknown"], ["bounded", "bounded"], []):
        with pytest.raises(ValueError):
            check_cv(dict(row, cv_rejected=rejected), y)
    with pytest.raises(ValueError):
        check_cv(dict(row, method="robust/cv"), y)


def test_refit_protocols_keep_new_inputs_separate_and_compare_the_same_folds():
    from repeats import PROTOCOLS, STABLE

    assert not compare.DATA.keys() & compare.FRESH.keys()
    for suite in ("stable45", "stable-vineyard", "stable-fresh"):
        _, _, methods, budget, _ = PROTOCOLS[suite]
        assert {compare.BASELINE, "robust/cv", STABLE, "sklearn_linear"} <= set(methods)
        assert budget == 45
    assert set(compare.REFERENCES) <= set(PROTOCOLS["stable-fresh"][2])
    names, seeds, methods, budget, _ = PROTOCOLS["stable-pairs90"]
    assert names == compare.INPUTS and seeds == compare.SEEDS
    assert methods == (STABLE, "pysr") and budget == 90
    names, seeds, methods, budget, _ = PROTOCOLS["stable-panel"]
    assert names == compare.INPUTS and seeds == compare.SEEDS
    assert methods == ("robust/cv", STABLE, "sklearn_linear") and budget == 45


def test_full_vineyard_keeps_fixture_order_and_excludes_all_seen_features(monkeypatch, tmp_path):
    import repeats

    x = np.array([[1., 2.], [1., 2.], [3., 4.], [5., 6.], [1., 2.]])
    y = np.array([3., 9., 7., 11., 3.])
    monkeypatch.setattr(repeats, "source", lambda *_: (x[[2, 0]], y[[2, 0]], ["a", "b"]))
    job, target, indices = repeats.split_input("192_vineyard", x, y, ["a", "b"], 42, tmp_path)
    assert indices["train"] == [2, 0] and indices["excluded"] == [1, 4]
    assert indices["test"] == [3] and target.tolist() == [11.]
    assert job == dict(x=[[3., 4.], [1., 2.]], y=[7., 3.], test_x=[[5., 6.]], seed=42)
    y[3] = 100.
    assert repeats.split_input("192_vineyard", x, y, ["a", "b"], 42, tmp_path)[0] == job


def test_stability_lanes_are_serial_by_default_and_respect_cpu_limits(monkeypatch):
    from repeats import worker_cpus

    monkeypatch.setattr(os, "sched_getaffinity", lambda _: {5, 6, 8}, raising=False)
    monkeypatch.delenv("SRBENCH_JOBS", raising=False)
    assert worker_cpus("stable-pairs90", 3) == [5]
    monkeypatch.setenv("SRBENCH_JOBS", "9")
    assert worker_cpus("stable-panel", 4) == [5, 6, 8]
    assert worker_cpus("stable-unseen", 1) == [5]
    monkeypatch.setenv("SRBENCH_JOBS", "0")
    with pytest.raises(ValueError):
        worker_cpus("stable-panel", 4)
