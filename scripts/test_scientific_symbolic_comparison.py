"""Regression checks for the conservative, domain-conditional symbolic comparison."""
import runpy
from pathlib import Path
import unittest

import numpy as np


HERE = Path(__file__).resolve().parent
AUDIT = runpy.run_path(str(HERE / "audit-scientific-comparison.py"))
FIT = runpy.run_path(str(HERE / "compare-scientific-pysr.py"))


def compare(reference, candidate, domain="real", samples=(0.4, 0.8, 1.)):
    return AUDIT["certify"](["u"], [domain], reference, candidate, [[v] for v in samples])[0]


class SymbolicComparisonTest(unittest.TestCase):
    def test_exact_decimal_and_free_global_factor(self):
        self.assertEqual(compare("u*u", "x0**2"), "identity")
        self.assertEqual(compare("2*u", "2.00000001*x0"), "proportional")
        self.assertEqual(compare("u + 1", "x0 + 1.000000000000000000001"), "not_proportional_proven")

    def test_square_root_depends_on_sign(self):
        self.assertEqual(compare("sqrt(u**2)", "x0", "positive"), "identity")
        self.assertEqual(compare("sqrt(u**2)", "x0", samples=(-2., 3.)), "not_proportional_numeric_witness")

    def test_unknown_function_and_witness_remain_separate(self):
        with self.assertRaises(KeyError):
            compare("u", "invented(x0)")
        self.assertEqual(compare("sin(u)", "cos(x0)"), "not_proportional_numeric_witness")
        self.assertEqual(compare("0.000000000000000000001*u", "x0**2"), "not_proportional_proven")

    def test_validation_handles_exact_zero_and_nonfinite(self):
        vec = np.array([0., -1., 2., 3.])
        self.assertEqual(FIT["tail"](vec, vec), 0.)
        self.assertEqual(FIT["tail"](np.array([1., 1., 2., 3.]), vec), 1.5)
        self.assertTrue(np.isinf(FIT["tail"](np.array([0., np.nan, 2., 3.]), vec)))


if __name__ == "__main__":
    unittest.main()
