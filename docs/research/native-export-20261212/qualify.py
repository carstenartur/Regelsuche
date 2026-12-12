#!/usr/bin/env python3
"""Reproduce the predetermined log1p export controls without benchmark data."""

import decimal
import gzip
import hashlib
import importlib.util
import json
import math
import pathlib
import platform
import subprocess
import sys

import numpy as np
import sympy as sp


HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
spec = importlib.util.spec_from_file_location("equations", ROOT / "scripts/erbench/equations.py")
equations = importlib.util.module_from_spec(spec)
spec.loader.exec_module(equations)


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def summary(reference, actual):
    finite_reference, finite_actual = np.isfinite(reference), np.isfinite(actual)
    common = finite_reference & finite_actual
    a, b = reference[common].astype(np.longdouble), actual[common].astype(np.longdouble)
    difference = np.abs(a - b)
    relative = np.divide(difference, np.abs(a), out=np.zeros_like(difference), where=a != 0)
    return {"finite_mask_disagreements": int(np.count_nonzero(finite_reference != finite_actual)),
            "unequal_finite": int(np.count_nonzero(a != b)),
            "lost_positive_to_zero": int(np.count_nonzero((reference > 0) & (actual == 0))),
            "maximum_absolute_difference": float(np.max(difference, initial=0)),
            "maximum_relative_difference": float(np.max(relative, initial=0))}


def main(output):
    output.mkdir(parents=True, exist_ok=True)
    powers = [math.ldexp(1., exponent) for exponent in range(-1074, 1024)]
    positive = powers + [np.nextafter(1., 0.), np.nextafter(1., 2.), np.finfo(float).max]
    x = np.asarray([0., -0.] + positive + [-value for value in positive]).reshape(-1, 1)
    native = np.asarray([math.log1p(abs(value)) for value in x[:, 0]])
    formula = equations.submission_expression("log1p(Abs(x_0))", 1)
    old = equations.predict("log(1+Abs(x_0))", x)
    corrected = equations.predict(formula, x)
    symbolic = np.asarray(sp.lambdify(sp.Symbol("x_0"), sp.sympify(formula), "numpy")(x[:, 0]))
    np.testing.assert_allclose(corrected, native, rtol=2e-14, atol=0.)
    np.testing.assert_allclose(symbolic, native, rtol=2e-14, atol=0.)
    assert np.all(np.isfinite(corrected)) and np.all(corrected[native > 0] > 0)

    values = [0., math.ldexp(1., -1074), math.ldexp(1., -1022), 1e-200, 1e-30,
              np.nextafter(1., 0.), 1., np.nextafter(1., 2.), 1e100, np.finfo(float).max]
    with decimal.localcontext() as context:
        context.prec = 800
        independent = np.asarray([float((decimal.Decimal(1) + decimal.Decimal.from_float(value)).ln())
                                  for value in values])
    independent_actual = equations.predict(formula, np.asarray(values).reshape(-1, 1))
    np.testing.assert_allclose(independent_actual, independent, rtol=2e-14, atol=0.)
    signed_formula = equations.submission_expression("log1p(x_0)", 1)
    signed = equations.predict(signed_formula, np.asarray([[-2.], [-1.], [0.], [1.]]))
    assert np.isnan(signed[0]) and np.isneginf(signed[1]) and signed[2] == 0 and signed[3] == math.log(2)

    rows = ["input_hex\tnative_math_log1p_hex\told_expression_hex\tcorrected_expression_hex\tsympy_lambdify_hex"]
    for row in zip(x[:, 0], native, old, corrected, symbolic):
        rows.append("\t".join(float(value).hex() for value in row))
    vectors = output / "boundary-vectors.tsv.gz"
    vectors.write_bytes(gzip.compress(("\n".join(rows) + "\n").encode(), mtime=0))
    sources = ["scripts/erbench/equations.py", "research/srbench/test_native_export.py",
               "research/srbench/experiment/methods/regelsuche/regressor.py",
               "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CoupledTermSearch.java",
               "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExport.java",
               "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificNativeProgram.java",
               "regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ScientificExpressionExportTest.java",
               "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java",
               "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationNativeExport.java",
               "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationPredictCli.java",
               "regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/cli/EquationNativeExportTest.java",
               "docs/research/native-export-20261212/qualify.py",
               "docs/research/native-export-20261212/PROTOCOL.md"]
    result = {"protocol_commit": "212cbab77b74dd29f01035094f27e6368980cc86",
              "source_parent_commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
              "source_state": "implementation files identified individually by SHA-256",
              "python": platform.python_version(), "numpy": np.__version__, "sympy": sp.__version__,
              "controls": len(x), "exported_expression": formula,
              "old": summary(native, old), "corrected": summary(native, corrected),
              "sympy_lambdify": summary(native, symbolic),
              "decimal_800_digit_controls": len(values),
              "decimal_800_digit_result": summary(independent, independent_actual),
              "signed_domain_expression": signed_formula,
              "signed_domain_values_hex": [float(value).hex() for value in signed],
              "vectors_sha256": sha256(vectors),
              "sources": {source: sha256(ROOT / source) for source in sources},
              "qualification": "CONSTRUCTED_EXPORT_CONTROLS_PASSED",
              "external_erbench_judge_qualification": "NOT_ESTABLISHED",
              "historical_benchmark_status": "UNCHANGED"}
    (output / "summary.json").write_text(json.dumps(result, indent=2, allow_nan=False) + "\n")
    print(json.dumps({key: value for key, value in result.items() if key != "sources"}, indent=2))


if __name__ == "__main__":
    main(pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "evidence")
