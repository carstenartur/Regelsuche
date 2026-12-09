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
