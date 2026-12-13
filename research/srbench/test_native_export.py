"""Constructed export checks; no competition observations or targets are loaded."""

import base64
import decimal
import math
import pickle
import struct
import warnings

import numpy as np
import pytest
import sympy as sp
from methods.regelsuche.regressor import RegelsucheRegressor, _native_export, _prediction_comparison
from regelsuche_srbench_equations import predict, submission_expression
from sklearn.base import clone


def boundary_values():
    powers = [math.ldexp(1.0, exponent) for exponent in range(-1074, 1024)]
    positive = powers + [np.nextafter(1., 0.), np.nextafter(1., 2.), np.finfo(float).max]
    return np.asarray([0., -0.] + positive + [-value for value in positive]).reshape(-1, 1)


def test_nonnegative_log1p_export_retains_small_and_large_finite_results():
    x = boundary_values()
    native = np.asarray([math.log1p(abs(value)) for value in x[:, 0]])
    exported = submission_expression("log1p(Abs(x_0))", 1)
    assert exported.startswith("asinh(")
    actual = predict(exported, x)
    assert np.all(np.isfinite(actual))
    np.testing.assert_allclose(actual, native, rtol=2e-14, atol=0.)
    old = predict("log(1+Abs(x_0))", x)
    assert np.count_nonzero((old == 0) & (native > 0)) > 2000
    assert np.all(actual[native > 0] > 0)
    # This additional symbolic parse models reordering by a real formula consumer.
    expression = sp.sympify(exported)
    symbolic = sp.lambdify(sp.Symbol("x_0"), expression, "numpy")(x[:, 0])
    np.testing.assert_allclose(symbolic, native, rtol=2e-14, atol=0.)


def test_log1p_identity_has_an_independent_high_precision_reference():
    values = [0., math.ldexp(1., -1074), math.ldexp(1., -1022), 1e-200, 1e-30,
              np.nextafter(1., 0.), 1., np.nextafter(1., 2.), 1e100, np.finfo(float).max]
    formula = submission_expression("log1p(abs(x_0))", 1)
    with decimal.localcontext() as context:
        context.prec = 800
        expected = np.asarray([float((decimal.Decimal(1) + decimal.Decimal.from_float(value)).ln())
                               for value in values])
    np.testing.assert_allclose(predict(formula, np.asarray(values).reshape(-1, 1)), expected, rtol=2e-14, atol=0.)


def test_signed_log1p_keeps_its_domain_and_expansion_is_not_applied_generally():
    formula = submission_expression("log1p(x_0)", 1)
    assert "asinh" not in formula
    actual = predict(formula, np.asarray([[-2.], [-1.], [0.], [1.]]))
    assert np.isnan(actual[0]) and np.isneginf(actual[1])
    assert actual[2] == 0 and actual[3] == math.log(2)


def test_native_export_survives_real_sdk_fit_clone_and_pickle_without_refitting():
    x = np.linspace(-2., 2., 24).reshape(-1, 1)
    y = 2*x[:, 0] + 3
    plain = RegelsucheRegressor().fit(x, y)
    est = clone(RegelsucheRegressor(export_native=True)).fit(x, y)
    assert est.raw_model_ == plain.raw_model_
    assert est.native_program_ and est.native_semantics_ == "scientific-native-binary64/v1"
    points = np.asarray([[-3.25], [0.], [4.5]])
    restored = pickle.loads(pickle.dumps(est))
    np.testing.assert_array_equal(restored.predict_native(points), est.predict_native(points))
    np.testing.assert_allclose(restored.predict_native(points), [-3.5, 3., 12.], rtol=0., atol=1e-8)
    audit = restored.audit_native_export(points)
    assert audit["points"] == 3
    assert audit["display"]["finite_mask_disagreements"] == 0
    assert audit["submission"]["finite_mask_disagreements"] == 0
    with pytest.raises(ValueError, match="requires export_native=True"):
        plain.predict_native(points)


def test_native_export_with_cross_validation_keeps_the_same_reference_winner():
    x = np.arange(-8., 9.).reshape(-1, 1)
    est = RegelsucheRegressor(selection="cv_regularized", export_native=True).fit(x, 2*x[:, 0] + 3)
    assert est.cv_winner_ == "linear"
    np.testing.assert_allclose(est.predict_native([[-3.25], [4.5]]), [-3.5, 12.], atol=1e-8)


def test_missing_or_malformed_native_export_never_uses_display_as_a_replacement():
    unavailable = {"NATIVE_STATUS": "unavailable", "NATIVE_LIMITATIONS": "OPAQUE_PREDICTOR"}
    assert _native_export(unavailable, True, 1, "unused")["native_program_"] is None
    with pytest.raises(ValueError, match="Unexpected"):
        _native_export(unavailable, False, 1, "unused")
    program = struct.pack(">iii", 0x524E5031, 2, 0)
    fields = {"NATIVE_STATUS": "available", "NATIVE_LIMITATIONS": "FINITE_GUARD",
              "NATIVE_SEMANTICS": "scientific-native-binary64/v1",
              "NATIVE_PROGRAM": base64.b64encode(program).decode("ascii")}
    with pytest.raises(ValueError, match="envelope"):
        _native_export(fields, True, 1, "unused")
    fields["NATIVE_PROGRAM"] = base64.b64encode(struct.pack(">iii", 0x524E5031, 1, 0)).decode("ascii")
    fields["ORDERED_FORMULA"] = "x0"
    with pytest.raises(ValueError, match="projection"):
        _native_export(fields, True, 1, "unused")
    del fields["ORDERED_FORMULA"]
    for unsupported in ("OPAQUE_PREDICTOR", "OTHER", "FINITE_GUARD,", ",FINITE_GUARD"):
        fields["NATIVE_LIMITATIONS"] = unsupported
        with pytest.raises(ValueError, match="projection"):
            _native_export(fields, True, 1, "unused")


def test_prediction_audit_retains_disagreements_and_signed_zero(monkeypatch):
    monkeypatch.setattr(np, "longdouble", np.float64)
    native = np.asarray([0., -0., np.nan, np.inf, 1e308, 1., np.nan, -np.inf])
    exported = np.asarray([-0., 0., 0., np.inf, -1e308, 2., np.inf, np.inf])
    with warnings.catch_warnings():
        warnings.simplefilter("error", RuntimeWarning)
        result = _prediction_comparison(native, exported)
    assert result["finite_mask_disagreements"] == 1
    assert result["native_nonfinite"] == 4 and result["expression_nonfinite"] == 3
    assert result["nonfinite_class_disagreements"] == 2
    assert result["signed_zero_disagreements"] == 2
    assert result["unequal_finite"] == 2
    assert result["maximum_relative_difference"] == 2
    assert np.isposinf(result["maximum_absolute_difference"])


def test_expm1_is_an_explicit_native_limitation_not_a_silent_formula_rewrite():
    program = struct.pack(">iii", 0x524E5031, 1, 0)
    fields = {"NATIVE_STATUS": "available", "NATIVE_LIMITATIONS": "EXPM1,FINITE_GUARD",
              "NATIVE_SEMANTICS": "scientific-native-binary64/v1",
              "NATIVE_PROGRAM": base64.b64encode(program).decode("ascii")}
    parsed = _native_export(fields, True, 1, "unused")
    assert parsed["native_limitations_"] == ("EXPM1", "FINITE_GUARD")
    assert parsed["ordered_formula_"] is None
    fields["ORDERED_FORMULA"] = "exp(x0)-1"
    with pytest.raises(ValueError, match="projection"):
        _native_export(fields, True, 1, "unused")
