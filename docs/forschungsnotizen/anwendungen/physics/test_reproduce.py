"""Mathematical cross-checks and regression witnesses; Python standard library."""

import unittest
from collections import Counter
from fractions import Fraction as F
from math import comb

import reproduce as r


class LatticeTests(unittest.TestCase):
    def test_classical_completeness_against_factorization(self):
        candidates, _ = r.classical_candidates(2001)
        counts = Counter(c.sigma for c in candidates)
        expected_indices = {n for n in range(2, 2002) if r.split_prime_support(n)}
        self.assertEqual(set(counts), expected_indices)
        # Baake's 2^omega CSL count is halved by identifying mirror rotations.
        for n, count in counts.items():
            distinct = sum(n % p == 0 for p in r.prime_list(n))
            self.assertEqual(count, 2**(distinct-1))
        self.assertEqual((len(counts), len(candidates)), (235, 319))

    def test_greedy_definition_known_prefix_and_missing_converse(self):
        offsets, _ = r.greedy_offsets(812)
        self.assertEqual((len(offsets), offsets[-1], offsets[9], offsets[48]),
                         (131, 812, 32, 242))
        self.assertNotIn(14, offsets)
        self.assertTrue(r.split_prime_support(29))
        self.assertTrue(all(r.split_prime_support(2*g+1) for g in offsets))
        self.assertTrue({30, 32, 242} <= set(offsets))

    def test_counts_and_scoring_comparison_contract(self):
        sets, _, _ = r.candidate_sets(485)
        self.assertEqual(len({c.sigma for c in sets["classical_all"]}), 63)
        self.assertEqual(len({c.sigma for c in sets["greedy_subset"]}), 48)
        self.assertEqual(len(sets["classical_all"]), 78)
        self.assertEqual(len(sets["greedy_subset"]), 61)
        self.assertEqual(len(sets["classical_index_prefix"]), 61)
        self.assertTrue(set(sets["greedy_subset"]) <= set(sets["classical_all"]))
        for _, angle in r.TARGETS:
            full = r.best_candidate(sets["classical_all"], angle)
            sub = r.best_candidate(sets["greedy_subset"], angle)
            self.assertLessEqual(abs(full.angle_deg-angle), abs(sub.angle_deg-angle))

    def test_one_index_can_have_multiple_angles(self):
        candidates, _ = r.classical_candidates(485)
        values = [c for c in candidates if c.sigma == 485]
        self.assertEqual(len(values), 2)
        self.assertNotEqual(values[0].angle_deg, values[1].angle_deg)
        self.assertEqual({(c.a, c.b) for c in values}, {(22, 1), (17, 14)})

    def test_exact_matrices_and_independent_residue_enumeration(self):
        for a, b, expected in [(22, 1, 485), (11, 1, 61)]:
            data, matrix, basis = r.rotation_case(a, b)
            self.assertEqual(data["sigma"], expected)
            self.assertEqual(matrix[0][0]**2+matrix[1][0]**2, 1)
            self.assertEqual(matrix[0][0]*matrix[0][1]+matrix[1][0]*matrix[1][1], 0)
            c, s = data["cos_numerator"], data["sin_numerator"]
            # Two independent congruences, with no modular-inverse shortcut.
            hits = sum((c*x-s*y) % expected == 0 and (s*x+c*y) % expected == 0
                       for x in range(expected) for y in range(expected))
            self.assertEqual(hits, expected)
        data, matrix, basis = r.rotation_case(11, 1)
        self.assertEqual(data["unreduced_norm"], 122)
        self.assertEqual(basis, ((6, -5), (5, 6)))
        inverse = ((matrix[0][0], matrix[1][0]), (matrix[0][1], matrix[1][1]))
        self.assertTrue(any(x.denominator != 1 for x in r.matrix_vector(inverse, (6, 5))))

    def test_exact_species_registry_and_separate_apical_projection(self):
        geometry = r.geometry_experiment()
        rows = geometry["registry"]["representatives"]
        self.assertEqual([x["same_projected_species"] for x in rows],
                         ["Sr", "O_apical,Ti", "O_planar", "none"])
        self.assertEqual(rows[-1]["upper_projected_species"], "none")
        self.assertEqual(rows[-1]["lower_projected_species"], "Ti,O_apical")
        self.assertEqual(geometry["registry"]["site_counts"]["O_planar"], 122)


class LogRobustnessTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.record, cls.states = r.riemann_experiment()

    def test_log_bounds_contain_independent_decimal_constant(self):
        lower, upper = r.log_fraction_bounds(F(2))
        # A known 64-place truncation, with an explicit decimal upper bound.
        known_lower = F("0.6931471805599453094172321214581765680755001343602552541206800094933936")
        known_upper = known_lower+F(1, 10**64)
        self.assertLess(known_lower, lower)
        self.assertLess(upper, known_upper)
        self.assertEqual(r.log_fraction_bounds(F(1)), (0, 0))
        self.assertEqual(r.log_fraction_bounds(F(1, 2)), (-upper, -lower))

    def test_state_set_exact_and_no_fixed_particle_sector(self):
        self.assertEqual(len(self.states), 706)
        self.assertEqual(comb(len(self.states), 2), 248865)
        for state in self.states:
            self.assertEqual(state["n"], 2**state["a_2"]*127**state["a_127"]*191**state["a_191"])
            self.assertLessEqual(state["n"], 191**7)
        self.assertEqual(self.record["lower_exponents"], [53, 0, 0])
        self.assertEqual(self.record["upper_exponents"], [0, 0, 7])
        self.assertNotEqual(sum(self.record["lower_exponents"]), sum(self.record["upper_exponents"]))

    def test_all_pair_certificate_and_direct_ratio_log(self):
        self.assertEqual(self.record["strict_winner_comparisons"], 248864)
        self.assertEqual(self.record["difference_upper_minus_lower"], [-53, 0, 7])
        self.assertEqual(self.record["norm_squared"], 2858)
        direct_lo, direct_hi = r.log_fraction_bounds(F(191**7, 2**53))
        self.assertLess(F(self.record["gap_lower"]), direct_lo)
        self.assertLess(direct_hi, F(self.record["gap_upper"]))
        self.assertLess(F(self.record["radius_upper"]), F(self.record["runner_up_radius_lower"]))

    def test_radius_and_crossing_identity(self):
        data = self.record
        lo, hi = F(data["radius_lower"]), F(data["radius_upper"])
        self.assertLess(lo, F("0.000544580658410269628070937044612645"))
        self.assertGreater(hi, F("0.000544580658410269628070937044612645"))
        d = data["difference_upper_minus_lower"]
        # The projection identity is algebraic for every positive gap g.
        for g in (F(1, 7), F(29113426649, 10**12)):
            delta = [-g*x/data["norm_squared"] for x in d]
            self.assertEqual(sum(x*y for x, y in zip(d, delta)), -g)
            self.assertEqual(sum(x*x for x in delta), g*g/data["norm_squared"])
            for t in (F(99, 100), F(1), F(101, 100)):
                self.assertEqual(g+sum(x*t*y for x, y in zip(d, delta)), (1-t)*g)

    def test_chemical_uncertainty_changes_direction_guarantee(self):
        cases = r.chemical_experiment()
        self.assertEqual([x["direction"] for x in cases],
                         ["reverse_favored", "reverse_favored", "uncertain",
                          "uncertain", "uncertain", "uncertain"])
        self.assertGreater(F(cases[1]["D_lower"]), 0)
        self.assertLess(F(cases[2]["D_lower"]), 0)
        self.assertLess(F(cases[3]["D_lower"]), 0)
        self.assertGreater(F(cases[3]["D_upper"]), 0)
        # An equilibrium point has zero distance if K is known exactly.
        exact = r.chemical_case("identity", "0.285", "0", "0.285", "0")
        self.assertEqual(F(exact["nominal_distance_lower"]), 0)
        self.assertEqual(F(exact["nominal_distance_upper"]), 0)

    def test_rejects_nonpositive_log_arguments(self):
        for x in (0, -1):
            with self.assertRaises(AssertionError):
                r.log_fraction_bounds(F(x))


if __name__ == "__main__":
    unittest.main()
