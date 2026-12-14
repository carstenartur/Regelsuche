"""Constructed export checks; no competition observations or targets are loaded."""

import base64
import decimal
import math
import pickle
import struct
import warnings
from fractions import Fraction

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
    assert "NATIVE_PROGRAM" in est.model_capabilities_
    points = np.asarray([[-3.25], [0.], [4.5]])
    restored = pickle.loads(pickle.dumps(est))
    np.testing.assert_array_equal(restored.predict_native(points), est.predict_native(points))
    np.testing.assert_allclose(restored.predict_native(points), [-3.5, 3., 12.], rtol=0., atol=1e-8)
    audit = restored.audit_native_export(points)
    assert audit["points"] == 3
    assert audit["display"]["finite_mask_disagreements"] == 0
    assert audit["submission"]["finite_mask_disagreements"] == 0
    assert audit["expression_evaluator"] == "ordered_numpy"
    assert audit["consumer"] == {"status": "NOT_CHECKED"}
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


def test_capability_report_is_explicit_and_never_promotes_a_guarded_native_program():
    fields = {"NATIVE_STATUS": "available", "NATIVE_LIMITATIONS": "FINITE_GUARD",
              "NATIVE_SEMANTICS": "scientific-native-binary64/v1",
              "NATIVE_PROGRAM": base64.b64encode(struct.pack(">iii", 0x524E5031, 1, 0)).decode("ascii"),
              "MODEL_CAPABILITIES": "NATIVE_PROGRAM"}
    assert _native_export(fields, True, 1, "unused")["model_capabilities_"] == ("NATIVE_PROGRAM",)
    for invalid in ("NATIVE_PROGRAM,ORDERED_EXPRESSION", "ARCHIVE_FORMULA", "NATIVE_PROGRAM,NATIVE_PROGRAM", "OTHER"):
        fields["MODEL_CAPABILITIES"] = invalid
        with pytest.raises(ValueError, match="capabilities"):
            _native_export(fields, True, 1, "unused")


def _constructed_outer_exponential(monkeypatch):
    est = RegelsucheRegressor(export_native=True)
    est.raw_model_ = "exp((1000.0-(1000.0*x_0)))"
    est.symbolic_model_ = submission_expression(est.raw_model_, 1)
    est.n_features_in_ = 1
    est.native_semantics_ = "scientific-native-binary64/v1"
    est.native_limitations_ = ()
    monkeypatch.setattr(est, "predict_native", lambda rows: predict(est.raw_model_, np.asarray(rows)))
    return est


def test_actual_symbolic_consumer_overflow_is_retained_when_ordered_export_matches(monkeypatch):
    est = _constructed_outer_exponential(monkeypatch)
    points = np.asarray([[1.0], [1.5], [2.0]])
    def symbolic_consumer(text, inputs):
        expression = sp.sympify(text)
        # SymPy moves the finite outer offset into exp(1000), producing a constant
        # outside binary64. The ordered native expression remains finite here.
        with np.errstate(all="ignore"):
            return sp.lambdify(sp.Symbol("x_0"), expression, "numpy")(inputs[:, 0])
    audit = est.audit_native_export(points, consumer=symbolic_consumer, consumer_name="constructed-sympy-numpy")
    assert audit["submission"]["finite_mask_disagreements"] == 0
    assert audit["submission"]["unequal_finite"] == 0
    assert audit["consumer"]["status"] == "EVALUATED"
    assert audit["consumer"]["comparison"]["finite_mask_disagreements"] == 3
    assert audit["consumer"]["comparison"]["expression_nonfinite"] == 3
    assert audit["consumer"]["comparison"]["compared_finite"] == 0


@pytest.mark.parametrize("outcome", ["exception", "wrong_shape"])
def test_consumer_failure_never_becomes_a_success_or_a_replacement_vector(monkeypatch, outcome):
    est = _constructed_outer_exponential(monkeypatch)
    points = np.asarray([[1.0], [1.5], [2.0]])
    def failing_consumer(text, inputs):
        if outcome == "exception":
            raise RuntimeError("private consumer context")
        return np.ones((len(inputs), 2))
    audit = est.audit_native_export(points, consumer=failing_consumer, consumer_name="failing-control")
    assert audit["consumer"]["status"] == "EVALUATION_FAILED"
    assert "comparison" not in audit["consumer"]
    assert "private consumer context" not in str(audit)
    assert audit["points"] == len(points)


@pytest.mark.parametrize("imaginary", [0.0, 1.0, np.nan, np.inf, -np.inf],
                         ids=["zero", "finite", "nan", "positive_infinity", "negative_infinity"])
@pytest.mark.parametrize("storage", ["complex64", "complex128", "object_complex64", "object_complex128",
                                   "scalar_complex128", "array_scalar_complex128"])
def test_complex_consumer_predictions_never_become_a_successful_real_comparison(monkeypatch, imaginary, storage):
    est = _constructed_outer_exponential(monkeypatch)
    est.raw_model_ = est.symbolic_model_ = "x_0"
    points = np.asarray([[1.0], [2.0]])
    if storage.startswith("object_"):
        scalar_type = getattr(np, storage.removeprefix("object_"))
        # A mixed object array must not hide a NumPy complex scalar from the audit.
        values = np.asarray([1.0, scalar_type(complex(2.0, imaginary))], dtype=object)
    elif storage == "scalar_complex128":
        values = np.complex128(complex(1.0, imaginary))
    elif storage == "array_scalar_complex128":
        values = np.asarray(complex(1.0, imaginary))
    else:
        values = np.asarray([complex(1.0, imaginary), complex(2.0, imaginary)], dtype=storage)
    with warnings.catch_warnings(record=True) as caught:
        # A warning must not stand in for rejection: the old coercion returned success.
        warnings.simplefilter("always", np.exceptions.ComplexWarning)
        audit = est.audit_native_export(points, consumer=lambda text, inputs: values,
                                        consumer_name="complex-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "complex-control",
                                 "exception": "TypeError"}
    assert not any(issubclass(warning.category, np.exceptions.ComplexWarning) for warning in caught)
    assert audit["submission"]["unequal_finite"] == 0
    assert audit["points"] == len(points)


@pytest.mark.parametrize("values,compared_finite", [
    (1.0, 2),
    (np.asarray([1.0, 2.0]), 2),
    (np.asarray([np.float32(1.0), np.float64(2.0)], dtype=object), 2),
    (np.asarray([np.nan, np.inf]), 0),
], ids=["scalar", "real_array", "real_object_array", "real_nonfinite_array"])
def test_real_consumer_predictions_retain_their_comparison(monkeypatch, values, compared_finite):
    est = _constructed_outer_exponential(monkeypatch)
    est.raw_model_ = est.symbolic_model_ = "x_0"
    audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                    consumer_name="real-control")
    assert audit["consumer"]["status"] == "EVALUATED"
    assert audit["consumer"]["comparison"]["compared_finite"] == compared_finite
    assert audit["consumer"]["comparison"]["expression_nonfinite"] == 2 - compared_finite


@pytest.mark.parametrize("imaginary", [0.0, 1.0, np.nan, np.inf, -np.inf],
                         ids=["zero", "finite", "nan", "positive_infinity", "negative_infinity"])
@pytest.mark.parametrize("shape", [(), (1,)], ids=["zero_dimensional", "one_element"])
def test_nested_array_consumer_predictions_are_rejected_before_float_coercion(monkeypatch, imaginary, shape):
    est = _constructed_outer_exponential(monkeypatch)
    est.raw_model_ = est.symbolic_model_ = "x_0"
    values = np.empty(2, dtype=object)
    for index, real in enumerate((1.0, 2.0)):
        values[index] = np.asarray(np.complex128(complex(real, imaginary)), dtype=object).reshape(shape)
    with warnings.catch_warnings(record=True) as caught:
        warnings.simplefilter("always", np.exceptions.ComplexWarning)
        audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                        consumer_name="nested-array-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "nested-array-control",
                                 "exception": "TypeError"}
    assert not any(issubclass(warning.category, np.exceptions.ComplexWarning) for warning in caught)


@pytest.mark.parametrize("value", [np.asarray(2.0), np.asarray([2.0]), [2.0], (2.0,), {"value": 2.0}, None, "2.0"],
                         ids=["scalar_array", "vector_array", "list", "tuple", "mapping", "none", "string"])
def test_unsupported_object_consumer_elements_are_not_unwrapped_or_coerced(monkeypatch, value):
    est = _constructed_outer_exponential(monkeypatch)
    values = np.empty(2, dtype=object)
    values[0], values[1] = 1.0, value
    audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                    consumer_name="unsupported-object-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "unsupported-object-control",
                                 "exception": "TypeError"}


def test_coercible_non_numeric_consumer_object_is_rejected_without_calling_its_conversion(monkeypatch):
    est = _constructed_outer_exponential(monkeypatch)
    conversions = []
    class CoercibleObject:
        def __float__(self):
            conversions.append(True)
            return 2.0
    values = np.asarray([1.0, CoercibleObject()], dtype=object)
    audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                    consumer_name="coercible-object-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "coercible-object-control",
                                 "exception": "TypeError"}
    assert not conversions


@pytest.mark.parametrize("cycle", ["self_array", "mutual_arrays", "self_list"])
def test_cyclic_object_consumer_elements_are_rejected_without_recursive_validation(monkeypatch, cycle):
    est = _constructed_outer_exponential(monkeypatch)
    if cycle == "self_list":
        nested = []
        nested.append(nested)
    else:
        nested = np.empty((), dtype=object)
        if cycle == "self_array":
            nested[()] = nested
        else:
            other = np.empty((), dtype=object)
            nested[()], other[()] = other, nested
    values = np.empty(2, dtype=object)
    values[0], values[1] = 1.0, nested
    audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                    consumer_name="cyclic-object-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "cyclic-object-control",
                                 "exception": "TypeError"}


def test_lossy_consumer_warning_becomes_failure_even_when_caller_ignores_it(monkeypatch):
    est = _constructed_outer_exponential(monkeypatch)
    est.raw_model_ = est.symbolic_model_ = "x_0"
    def lossy_consumer(text, inputs):
        complex_values = np.asarray([complex(1.0, np.nan), complex(2.0, np.nan)])
        return np.asarray(complex_values, dtype=np.float64)
    with warnings.catch_warnings(record=True) as caught:
        warnings.simplefilter("ignore", np.exceptions.ComplexWarning)
        audit = est.audit_native_export([[1.0], [2.0]], consumer=lossy_consumer,
                                        consumer_name="lossy-warning-control")
    assert audit["consumer"] == {"status": "EVALUATION_FAILED", "name": "lossy-warning-control",
                                 "exception": "ComplexWarning"}
    assert not caught


@pytest.mark.parametrize("values,compared_finite", [
    (np.asarray([np.int32(1), np.uint64(2)], dtype=object), 2),
    (np.asarray([np.bool_(True), False], dtype=object), 2),
    (np.asarray([Fraction(1), Fraction(2)], dtype=object), 2),
    (np.asarray([decimal.Decimal("1.0"), decimal.Decimal("2.0")], dtype=object), 2),
    (np.asarray([decimal.Decimal("NaN"), np.float64(np.inf)], dtype=object), 0),
    (Fraction(2), 2),
    (decimal.Decimal("2.0"), 2),
    (np.asarray([sp.Integer(1), sp.Float(2.0)], dtype=object), 2),
], ids=["integers", "booleans", "fractions", "decimals", "nonfinite", "scalar_fraction", "scalar_decimal", "sympy_reals"])
def test_supported_numeric_object_consumer_predictions_retain_their_comparison(monkeypatch, values, compared_finite):
    est = _constructed_outer_exponential(monkeypatch)
    est.raw_model_ = est.symbolic_model_ = "x_0"
    audit = est.audit_native_export([[1.0], [2.0]], consumer=lambda text, inputs: values,
                                    consumer_name="numeric-object-control")
    assert audit["consumer"]["status"] == "EVALUATED"
    assert audit["consumer"]["comparison"]["compared_finite"] == compared_finite
    assert audit["consumer"]["comparison"]["expression_nonfinite"] == 2 - compared_finite


def test_actual_consumer_requires_an_explicit_identity(monkeypatch):
    est = _constructed_outer_exponential(monkeypatch)
    with pytest.raises(ValueError, match="consumer_name"):
        est.audit_native_export([[1.]], consumer=lambda text, data: np.ones(len(data)))
    with pytest.raises(ValueError, match="requires an export consumer"):
        est.audit_native_export([[1.]], consumer_name="not-run")
