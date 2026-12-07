import ast
import csv
import hashlib
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import numpy as np
import sympy as sp

from controls import exact_affine, least_squares, polynomial
from external import matrix
from prepare import shape
from score import classify, expression, score, submission_expression
from strata import eligibility


class RunnerTest(unittest.TestCase):
    def test_interpolation_abstains_on_disagreement_and_uses_only_training_coordinates(self):
        x = np.column_stack((np.arange(10) % 2, np.arange(10)))
        y = 13 * x[:, 1]**3 - 17
        self.assertEqual(sp.sympify(polynomial(x, y)), 13 * sp.Symbol("x_1")**3 - 17)
        self.assertEqual(polynomial(np.vstack((x, x[0])), np.append(y, 0)), "")
        self.assertEqual(polynomial(x / 3, y), "")

    def test_eligibility_uses_numeric_train_support_without_fitting_a_model(self):
        x = np.array([[0.5], [1.5], [2.5], [0.5]])
        y = np.array([1., 13., -9., 7.])
        self.assertEqual(eligibility(x, y), "eligible")
        self.assertEqual(eligibility(np.ones_like(x), y), "no_qualifying_coordinate")
        self.assertEqual(eligibility(x, y + 1 / 131072), "inexact_target")

    def test_multivariate_eligibility_and_independent_affine_controls(self):
        x = np.asarray([[i % 4, i // 4] for i in range(32)], dtype=float)
        y = 1 + 2*x[:, 0] - x[:, 1]/2
        self.assertEqual(eligibility(x, y, True), "eligible")
        self.assertEqual(eligibility(x[:, :1], y, True), "fewer_than_two_qualifying_coordinates")
        self.assertEqual(eligibility(x, y+1/131072, True), "inexact_target")
        model = exact_affine(x, y)
        self.assertEqual(expression(model, 2, True), expression("1+2*x_0-x_1/2", 2, True))
        fit = sp.lambdify(sp.symbols("x_0 x_1"), expression(least_squares(x,y), 2), "numpy")
        np.testing.assert_allclose(fit(*x.T), y, atol=1e-12)
        y[-1] += .5
        self.assertEqual(eligibility(x, y, True), "eligible")
        self.assertEqual(exact_affine(x, y), "")

    def test_folds_group_renamings_coefficients_and_commuted_products(self):
        def family(s):
            return shape(ast.parse(s, mode="eval").body)
        self.assertEqual(family("3*x_0*sin(x_1)+2"), family("sin(x_3)*x_2"))
        self.assertNotEqual(family("sin(x_0+x_1)"), family("sin(x_0)*x_1"))

    def test_numeric_domain_is_checked_even_when_simplification_cancels_a_pole(self):
        x = sp.Symbol("x_0")
        self.assertEqual(classify(x, x), "identity")
        self.assertEqual(classify(x+1, x), "offset")
        self.assertEqual(classify(x/2, x), "scale")
        r = score({"status":"ok", "expression":"x_0**2/x_0"},
                  {"task":"q","family":"f","seed":1,"expression":"x_0"},
                  np.array([[0.],[2.]]), np.array([0.,2.]), lambda a,b,x: a == b)
        self.assertEqual((r["recovery"], r["relation"], r["extrapolation"]), (1,"identity",0))
        for invalid in ("x_2", "sin", "1/0", "__import__('os')", "x_0.__class__"):
            with self.subTest(invalid=invalid), self.assertRaises((ValueError, TypeError)):
                expression(invalid, 1)
        formula = submission_expression("log1p(x_0)+expm1(-x_0)+1.123456789012345678901", 1)
        self.assertIn("1.123456789012345678901", formula)
        self.assertFalse(sp.sympify(formula).atoms(sp.core.function.AppliedUndef))

    def test_symbolic_memory_limit_preserves_numerical_and_official_scores(self):
        with patch("score.classify", side_effect=MemoryError):
            result = score({"status": "ok", "expression": "x_0"},
                           {"task": "q", "family": "f", "seed": 1, "expression": "x_0"},
                           np.array([[0.], [2.]]), np.array([0., 2.]), lambda ref, pred, x: ref == pred)
        self.assertEqual((result["recovery"], result["relation"], result["extrapolation"]), (1, "unconfirmed", 1))
        self.assertIn("MemoryError", result["diagnostic"])

    def test_private_round_trip_binds_models_to_each_original_matrix(self):
        def run(*args, check=True):
            return subprocess.run([sys.executable, str(Path(__file__).with_name("competition.py")), *args],
                                  capture_output=True, check=check)
        with tempfile.TemporaryDirectory() as temp:
            d = Path(temp)
            bundle, train, models, out = (d / k for k in ("input.json","train","models.tsv","submission.json"))
            bundle.write_text(json.dumps({"submission_id":"local-test","problems":{"0":{"X":[[1.],[2.]],"y":[3.,4.]}}}))
            run(bundle, train)
            x,y = matrix(train/"0.bin")
            np.testing.assert_array_equal(x, [[1.],[2.]])
            np.testing.assert_array_equal(y,[3.,4.])
            key = hashlib.sha256((train/"0.bin").read_bytes()).hexdigest()
            header = "id\tstatus\ttrain_sha256\texpression\n"
            models.write_text(header + "0\tok\twrong\tx_0+2\n")
            self.assertNotEqual(run(bundle, out, "--models", models, check=False).returncode, 0)
            self.assertFalse(out.exists())
            models.write_text(header + f"0\tok\t{key}\tx_0+2\n")
            run(bundle, out, "--models", models)
            result = json.loads(out.read_text())
            self.assertEqual(result["submission_id"], "local-test")
            self.assertEqual(sp.sympify(result["expressions"][0]), sp.Symbol("x_0") + 2)


if __name__ == "__main__":
    unittest.main()
