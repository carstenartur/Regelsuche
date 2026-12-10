"""Exercise the audit on synthetic training and test rows, without a JVM or external data."""
import json

import numpy as np
import pytest

import audit
import compare
from repeats import PROTOCOLS, REGULARIZED, STABLE, STRESS, SURFACE_CONFIG


def test_paired_protocols_keep_new_inputs_separate_and_pin_resources():
    arms = (STABLE, REGULARIZED, "sklearn_linear")
    assert len(compare.BLIND) == 4 and REGULARIZED not in compare.METHODS
    assert not compare.BLIND.keys() & (compare.INPUTS | compare.CONFIRM | compare.VINEYARD).keys()
    assert PROTOCOLS["surface-panel"][:4] == (compare.INPUTS | compare.CONFIRM, compare.SEEDS, arms, 45)
    assert PROTOCOLS["surface-vineyard"][1:4] == (tuple(range(20)), arms, 45)
    assert PROTOCOLS["surface-unseen"][:4] == (compare.VINEYARD, (42,), arms + ("pysr",), 90)
    assert PROTOCOLS["surface-blind"][:4] == (compare.BLIND, compare.SEEDS,
                                             (STABLE, REGULARIZED) + compare.REFERENCES[:-1], 45)
    assert PROTOCOLS["surface-pysr90"][:4] == (compare.BLIND, compare.SEEDS, (REGULARIZED, "pysr"), 90)


@pytest.mark.parametrize("method", [REGULARIZED, "shared/cv_regularized", "translated/cv_regularized", "recovered/cv_regularized"])
def test_surface_ties_follow_declaration_order_and_rejections(method):
    order = ("linear", "ridge", "interaction", "quadratic")
    row = dict(method=method, cv_predictions=30, cv_mse=dict.fromkeys(reversed(order), 1.),
               rank=0, candidates=0)
    for i, winner in enumerate(order):
        trial = dict(row, cv_rejected=sorted(order[:i]), cv_winner=winner, family=winner)
        audit.check_cv(trial, np.arange(15.))
        if i:
            with pytest.raises(ValueError, match="Winner"):
                audit.check_cv(dict(trial, cv_rejected=[]), np.arange(15.))
            for change in (dict(rank=1), dict(candidates=1), dict(family="linear")):
                with pytest.raises(ValueError, match="surface rank"):
                    audit.check_cv(dict(trial, **change), np.arange(15.))
    with pytest.raises(ValueError, match="Invalid CV scores"):
        audit.check_cv(dict(trial, method=STABLE), np.arange(15.))


@pytest.fixture
def trial(tmp_path, monkeypatch):
    x, y = np.arange(40.).reshape(20, 2), np.arange(20.)
    name = next(iter(compare.BLIND))
    monkeypatch.setattr(audit, "source", lambda *_: (x, y, ["a", "b"]))
    _, target, indices = compare.split(x, y, 42)
    inputs, methods = {name: compare.BLIND[name]}, (STABLE, REGULARIZED)
    monkeypatch.setitem(PROTOCOLS, "surface-test", (inputs, (42,), methods, 45, 1))
    spec = dict(suite="surface-test", sha256=inputs, budget_s=45, seeds=[42], methods=methods, cpus=[0],
                splits={f"{name}/42": dict(indices, columns=["a", "b"])}, stability=STRESS, surfaces=SURFACE_CONFIG,
                inner=dict(folds=3, repeats=2, seed=41871, loss="pooled_mse"))
    exact = dict(formula="x_0/2", prediction=target.tolist(), status="ok", r2=1., mae=0.)
    shifted = compare.score(dict(formula="x_0/2+1", prediction=(target + 1).tolist(), status="ok"), target)
    stable = dict(exact, dataset=name, seed=42, method=STABLE, cpu=0, wall_s=1., rank=0, candidates=0,
                  cv_predictions=30, cv_mse={"linear": 3., "best": 1.}, cv_rejected=["best"],
                  cv_winner="linear", family="linear")
    # Ridge wins on training folds even though the rejected interaction and the control predict better here.
    new = dict(stable, **shifted, method=REGULARIZED, family="ridge", cv_winner="ridge",
               cv_mse=dict(stable["cv_mse"], ridge=2., interaction=0.), cv_rejected=["best", "interaction"],
               alternatives=dict(ridge=shifted, interaction=exact,
                                 quadratic=dict(formula="x_0*x_0", status="invalid_predict")))

    def validate():
        (tmp_path / "manifest.json").write_text(json.dumps(spec))
        (tmp_path / "runs.jsonl").write_text("\n".join(map(json.dumps, (stable, new))))
        return audit.validate(tmp_path, tmp_path)

    return validate, spec, stable, new


def test_holdout_metrics_do_not_decide_the_winner_and_manifest_is_checked(trial):
    validate, spec, stable, new = trial
    assert validate() == [stable, new]
    for key in ("surfaces", "stability", "inner"):
        original = spec.pop(key)
        with pytest.raises(ValueError, match="settings"):
            validate()
        spec[key] = original


@pytest.mark.parametrize("name,change", [
    ("ridge", {"formula": "wrong"}),
    ("ridge", {"prediction": [1.]}),
    ("interaction", {"mae": 1.}),
    ("interaction", {"r2": 0.}),
    ("quadratic", {"r2": 1.}),
    ("quadratic", {"prediction": []}),
    ("quadratic", {"status": "timeout"}),
])
def test_recomputes_every_available_refit_and_requires_unscored_failures(trial, name, change):
    validate, _, _, new = trial
    new["alternatives"][name].update(change)
    with pytest.raises(ValueError):
        validate()


def test_rejects_missing_or_spurious_refits_and_mismatched_winning_predictions(trial):
    validate, _, _, new = trial
    refits = new["alternatives"]
    discarded = refits.pop("interaction")
    with pytest.raises(ValueError, match="alternatives"):
        validate()
    refits.update(interaction=discarded, extra=discarded)
    with pytest.raises(ValueError, match="alternatives"):
        validate()
    del refits["extra"]
    refits["ridge"] = dict(discarded, formula=new["formula"])
    with pytest.raises(ValueError, match="winning refit"):
        validate()


def test_paired_checks_require_unchanged_scores_rejections_and_same_winner_predictions(trial):
    validate, _, stable, new = trial
    new["cv_mse"]["linear"] = 4.
    with pytest.raises(ValueError, match="shared fold scores"):
        validate()
    new["cv_mse"]["linear"] = 3.
    new["cv_rejected"].append("linear")
    with pytest.raises(ValueError, match="shared stability rejections"):
        validate()
    new.update(cv_rejected=["best", "interaction", "ridge"], family="linear", cv_winner="linear")
    with pytest.raises(ValueError, match="same winner"):
        validate()
    new.update(new["alternatives"]["interaction"])
    assert validate() == [stable, new]


@pytest.fixture
def unscorable_refit():
    truth = np.arange(5.)
    chosen = compare.score(dict(formula="x_0", status="ok", prediction=truth.tolist()), truth)
    with np.errstate(over="ignore", invalid="ignore"):
        rejected = compare.score(dict(formula="1e200", status="ok", prediction=[1e200] * len(truth)), truth)
    assert rejected["status"] == "invalid_score" and not {"r2", "mae"} & rejected.keys()
    return truth, dict(chosen, cv_winner="ridge", cv_mse={"ridge": 0., "interaction": 1.},
                       alternatives={"ridge": chosen, "interaction": rejected})


def test_real_unscorable_refit_retained(unscorable_refit):
    truth, result = unscorable_refit
    with np.errstate(over="ignore", invalid="ignore"):
        audit.check_alternatives(result, truth, ("fixture", 42, REGULARIZED))


@pytest.mark.parametrize("change", [
    {"prediction": [0., 1., 2., 3., 4.]},
    {"prediction": [1e200]},
    {"prediction": [float("inf")] * 5},
    {"r2": 0.},
    {"mae": 0.},
])
def test_false_invalid_score_rejected(unscorable_refit, change):
    truth, result = unscorable_refit
    result["alternatives"]["interaction"].update(change)
    with np.errstate(over="ignore", invalid="ignore"), pytest.raises(ValueError):
        audit.check_alternatives(result, truth, ("fixture", 42, REGULARIZED))


def test_missing_unscorable_prediction_rejected(unscorable_refit):
    truth, result = unscorable_refit
    del result["alternatives"]["interaction"]["prediction"]
    with pytest.raises(ValueError):
        audit.check_alternatives(result, truth, ("fixture", 42, REGULARIZED))


def test_invalid_score_cannot_be_winning_refit(unscorable_refit):
    truth, result = unscorable_refit
    result["cv_winner"] = "interaction"
    with np.errstate(over="ignore", invalid="ignore"), pytest.raises(ValueError, match="winning refit"):
        audit.check_alternatives(result, truth, ("fixture", 42, REGULARIZED))


def test_invalid_predict_still_accepted_without_values(unscorable_refit):
    truth, result = unscorable_refit
    result["alternatives"]["interaction"] = dict(formula="1/x_0", status="invalid_predict")
    audit.check_alternatives(result, truth, ("fixture", 42, REGULARIZED))
