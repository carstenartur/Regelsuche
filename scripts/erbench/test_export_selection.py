"""Regression cases for guarded selection, independent of the public benchmark corpus."""
import unittest

import numpy as np

from equations import predict
from export_selection import Candidate, checked, probes, risk, select


class ExportSelectionTest(unittest.TestCase):
    def fit(self, raw, values, mode="guarded", noise=0.):
        x = np.asarray(values, dtype=float)[:, None]
        native = predict(raw.replace('x0', 'x_0'), x)
        return select([Candidate(raw, native)], x, native + noise, mode=mode)

    def test_sign_is_opt_in(self):
        result = self.fit("log(Abs(x0))", range(100, 111), "stable")
        self.assertIn("Abs", result.formula)
        self.assertFalse(result.assumptions)

    def test_narrow_positive(self):
        result = self.fit("log(Abs(x0))", range(100, 111))
        self.assertEqual(("x_0 > 0",), result.assumptions)
        self.assertEqual("log(x_0)", result.formula)

    def test_narrow_negative(self):
        result = self.fit("sqrt(Abs(x0))", range(-110, -99))
        self.assertEqual(("x_0 < 0",), result.assumptions)
        self.assertEqual(10., predict(result.formula, np.array([[-100.]]))[0])

    def test_ambiguous_sign(self):
        for values in (range(-8, 9), range(1, 11), [88, 89] * 10, range(0, 10)):
            with self.subTest(values=values):
                result = self.fit("sqrt(Abs(x0))", values)
                self.assertFalse(result.assumptions)
                self.assertIn('Abs', result.formula)

    def test_approximation_preserves_domain(self):
        result = self.fit("sqrt(Abs(x0))", range(100, 111), noise=1e-8)
        self.assertFalse(result.assumptions)

    def test_small_constants_matter(self):
        result = self.fit("x0+1e-14", np.arange(10)*1e-14)
        self.assertEqual(1e-14, predict(result.formula, np.array([[0.]]))[0])

    def test_log1p_near_zero(self):
        result = self.fit("log1p(Abs(x0))", np.linspace(1e-25, 1e-24, 10))
        self.assertIn('asinh', result.formula)

    def test_small_roundoff(self):
        result = self.fit("sqrt(x0-1.0000000000001223)", range(100, 111))
        self.assertEqual("sqrt((x_0-1))", result.formula)

    def test_repeating_fraction_preserves_distinct_decimal(self):
        for literal in ("4.73333333333333", "0.6666666666666665", "2.33333333333333"):
            with self.subTest(literal=literal):
                result = self.fit(literal + "*x0", range(1, 21), "stable")
                self.assertIn(literal, result.formula)

    def test_terminating_fraction_may_compact(self):
        result = self.fit("2.849999999999999*x0", range(1, 21), "stable")
        self.assertIn("57/20", result.formula)

    def test_alternative_from_same_search(self):
        x = np.linspace(0, 1, 16)[:, None]
        y = x[:, 0]
        raw = 'x_0+exp(100*x_0-112)'
        self.assertTrue(risk(raw, probes(x), y))
        start = Candidate(raw, predict(raw, x))
        result = select([start, Candidate('x0', y)], x, y)
        self.assertEqual(1, result.rank)
        self.assertIn('rerank', result.actions)
        np.testing.assert_array_equal(predict(result.formula, x), y)

    def test_native_mismatch_reverts_to_original(self):
        x = np.linspace(0, 1, 16)[:, None]
        y = x[:, 0]
        raw = 'x_0+exp(100*x_0-112)'
        result = select([Candidate(raw, predict(raw, x)), Candidate('x0', y + 1)], x, y)
        self.assertEqual(0, result.rank)
        self.assertEqual(('reject-native',), result.actions)

    def test_exact_fit_retained(self):
        x = np.linspace(0, 1, 16)[:, None]
        raw = 'exp(100*x_0-112)'
        y = predict(raw, x)
        result = select([Candidate(raw, y), Candidate('x0', x[:, 0])], x, y)
        self.assertNotIn('rerank', result.actions)
        np.testing.assert_array_equal(predict(result.formula, x), y)

    def test_invalid_leader_skipped(self):
        x = np.linspace(0, 1, 16)[:, None]
        y = x[:, 0]
        bad = [Candidate('sqrt(-1)', y), Candidate('x0', y*np.nan), Candidate('unknown(x0)', y)]
        result = select(bad + [Candidate('x0', y)], x, y)
        self.assertEqual(len(bad), result.rank)
        self.assertEqual(('median',), select(bad, x, y).actions)

    def test_missing_or_misaligned_candidates_fail(self):
        x = np.arange(10.)[:, None]
        for candidates in ([], [Candidate("x0", np.zeros(2))]):
            with self.assertRaises(ValueError):
                select(candidates, x, x[:, 0])

    def test_real_part_from_symbolic_simplification(self):
        x = np.linspace(0, 1, 16)[:, None]
        self.assertTrue(checked('Abs(exp(x_0))', x, np.exp(x[:, 0])))

    def test_column_ten(self):
        x = np.arange(110.).reshape(10, 11)
        result = select([Candidate("x10", x[:, 10])], x, x[:, 10])
        self.assertEqual("x_10", result.formula)


if __name__ == '__main__':
    unittest.main()
