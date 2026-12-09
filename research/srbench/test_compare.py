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
