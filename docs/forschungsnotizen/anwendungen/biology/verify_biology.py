#!/usr/bin/env python3
"""Independent exact certificate checks and numerical HiGHS comparison.

This verifier never runs Regelsuche's recurrence or LP algorithms. It uses
Fraction scalar products, direct matrix iteration, and SciPy's numerical LP.
The independent negative controls reject altered witnesses and source data.
"""
from __future__ import annotations

import copy
from fractions import Fraction as Q
import hashlib
import json
import os
from pathlib import Path
import platform
import subprocess
import sys
import tempfile
import time
import unittest

HERE = Path(__file__).resolve().parent
RESULT = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "results.json"
FIXTURE = HERE / "models.json"
MODELS = json.loads(FIXTURE.read_text())


def dot(a, b):
    return sum((Q(x) * Q(y) for x, y in zip(a, b, strict=True)), Q(0))


def canonical(value):
    value = Q(value)
    return str(value.numerator) if value.denominator == 1 else str(value)


def matrix_for_mimulus():
    p = {key: Q(value) for key, value in MODELS["mimulus"]["parameters"].items()}
    d, a, g, o, f, s, r = (p[key] for key in ["D", "A", "G", "O", "F", "S", "R"])
    return [[d*(1-g), f*o*a*(1-g), f*o*a*(1-g)],
            [d*g, f*o*a*g, f*o*a*g], [Q(0), s*r, s*r]]


def source_for(scenario):
    network = copy.deepcopy(next(n for n in MODELS["metabolism"]["networks"]
                                 if n["id"] == scenario["network"]))
    for change in scenario["changes"]:
        reaction = next(r for r in network["reactions"] if r["id"] == change["reaction"])
        if "metabolite" in change:
            reaction["stoichiometry"][change["metabolite"]] = change["coefficient"]
        else:
            reaction["lower"] = change["lower"]
    reactions = network["reactions"]
    s = [[Q(r["stoichiometry"].get(m, "0")) for r in reactions]
         for m in network["metabolites"]]
    a, b, labels = [], [], []
    for metabolite, row in zip(network["metabolites"], s, strict=True):
        a.extend([row, [-x for x in row]])
        b.extend([Q(0), Q(0)])
        labels.extend([f"balance:{metabolite}:+", f"balance:{metabolite}:-"])
    for i, reaction in enumerate(reactions):
        for key, sign in [("lower", -1), ("upper", 1)]:
            if reaction[key] is not None:
                row = [Q(0)] * len(reactions)
                row[i] = Q(sign)
                a.append(row)
                b.append(sign * Q(reaction[key]))
                labels.append(f"bound:{reaction['id']}:{key}")
    c = [Q(r["id"] == scenario["objective"]) for r in reactions]
    source = {"A": [[canonical(x) for x in row] for row in a],
              "b": [canonical(x) for x in b], "c": [canonical(x) for x in c]}
    return source, labels, s, reactions


def certificate_valid(source, certificate):
    try:
        if certificate["source"] != source:
            return False
        a, b, c = source["A"], source["b"], source["c"]
        y = [Q(x) for x in certificate["y"]]
        if len(y) != len(a) or any(value < 0 for value in y):
            return False
        dual = [dot(column, y) for column in zip(*a)]
        if certificate["kind"] == "INFEASIBLE":
            return all(x == 0 for x in dual) and dot(b, y) < 0
        x = [Q(v) for v in certificate["x"]]
        return (certificate["kind"] == "OPTIMAL" and len(x) == len(c)
                and all(dot(row, x) <= Q(bound) for row, bound in zip(a, b, strict=True))
                and dual == list(map(Q, c)) and dot(c, x) == dot(b, y))
    except (KeyError, ValueError, TypeError, ZeroDivisionError):
        return False


def recurrence_valid(source, certificate):
    try:
        if certificate["source"] != source:
            return False
        m, w = source["matrix"], list(map(Q, source["observation"]))
        first = [dot(w, col) for col in zip(*m)]
        second = [dot(first, col) for col in zip(*m)]
        coefficients = list(map(Q, certificate["coefficients"]))
        if (len(coefficients) != 2 or certificate["order"] != 2
                or certificate["kind"] != "UNIVERSAL_MINIMAL_RECURRENCE"
                or list(map(Q, certificate["wM"])) != first
                or list(map(Q, certificate["wM2"])) != second):
            return False
        i, j = certificate["minimality_minor_columns"]
        if not (0 <= i < len(w) and 0 <= j < len(w) and i != j):
            return False
        minor = w[i]*first[j] - w[j]*first[i]
        if minor == 0 or Q(certificate["minimality_minor"]) != minor:
            return False
        identity = all(v == coefficients[0]*a + coefficients[1]*b
                       for v, a, b in zip(second, w, first, strict=True))
        independent = any(w[i]*first[j] != w[j]*first[i]
                          for i in range(len(w)) for j in range(i))
        return identity and independent
    except (KeyError, ValueError, TypeError, ZeroDivisionError, IndexError):
        return False


class BiologicalConsumerTests(unittest.TestCase):
    def setUp(self):
        self.assertTrue(RESULT.is_file(), "missing actual Java consumer result: run run.sh first")
        self.report = json.loads(RESULT.read_text())

    def test_fixture_identity_and_exact_decimal_inputs(self):
        self.assertEqual(hashlib.sha256(FIXTURE.read_bytes()).hexdigest(), self.report["fixture_sha256"])
        m = matrix_for_mimulus()
        self.assertEqual([[Q(v) for v in row] for row in self.report["mimulus"]["source"]["matrix"]], m)
        self.assertEqual(MODELS["mimulus"]["observation"], self.report["mimulus"]["source"]["observation"])

    def test_mimulus_universal_minimum_and_corrupted_certificate(self):
        result = self.report["mimulus"]
        source, certificate = result["source"], result["certificate"]
        self.assertTrue(recurrence_valid(source, certificate))
        self.assertEqual([Q("-22104310293/50000000000"), Q("307206847/156250000")],
                         list(map(Q, certificate["coefficients"])))
        corrupted = copy.deepcopy(certificate)
        corrupted["coefficients"][0] = "0"
        self.assertFalse(recurrence_valid(source, corrupted))
        changed_source = copy.deepcopy(source)
        changed_source["matrix"][0][0] = "1"
        self.assertFalse(recurrence_valid(changed_source, certificate))
        self.assertEqual("BUDGET_INCONCLUSIVE", result["budget_stop"]["status"])
        self.assertFalse(result["budget_stop"]["has_value"])

    def test_all_mimulus_values_by_independent_direct_iteration(self):
        matrix = matrix_for_mimulus()
        weights = list(map(Q, MODELS["mimulus"]["observation"]))
        workloads = self.report["mimulus"]["workloads"]
        requested = MODELS["mimulus"]["workloads"]
        self.assertEqual([item["id"] for item in requested], [item["id"] for item in workloads])
        expected_starts = [[Q(value) for value in state] for state in MODELS["mimulus"]["initial_states"]]
        for workload, request in zip(workloads, requested, strict=True):
            self.assertEqual(request["indices"], workload["indices"])
            self.assertEqual(expected_starts, [[Q(value) for value in row["initial"]] for row in workload["starts"]])
            indices = workload["indices"]
            for row in workload["starts"]:
                state = list(map(Q, row["initial"]))
                values = {}
                for n in range(max(indices) + 1):
                    if n in indices:
                        values[n] = dot(weights, state)
                    state = [dot(mrow, state) for mrow in matrix]
                expected = "\n".join(canonical(values[n]) for n in indices)
                self.assertEqual(hashlib.sha256(expected.encode()).hexdigest(), row["values_sha256"])
                self.assertTrue(row["direct_equal"])
                self.assertLessEqual(row["maximum_value_bits"], 16384)

    def test_incomplete_or_altered_workloads_are_rejected(self):
        variants = []
        empty = copy.deepcopy(self.report)
        empty["mimulus"]["workloads"] = []
        variants.append(("empty workloads", empty))
        missing = copy.deepcopy(self.report)
        missing["mimulus"]["workloads"].pop()
        variants.append(("missing workload", missing))
        missing_start = copy.deepcopy(self.report)
        missing_start["mimulus"]["workloads"][0]["starts"].pop()
        variants.append(("missing initial state", missing_start))
        changed_id = copy.deepcopy(self.report)
        changed_id["mimulus"]["workloads"][0]["id"] = "different requests"
        variants.append(("changed workload identity", changed_id))
        changed_indices = copy.deepcopy(self.report)
        changed_indices["mimulus"]["workloads"][0]["indices"].pop()
        variants.append(("changed requested indices", changed_indices))
        for label, report in variants:
            with self.subTest(mutation=label):
                probe = BiologicalConsumerTests("test_all_mimulus_values_by_independent_direct_iteration")
                probe.report = report
                with self.assertRaises(AssertionError):
                    probe.test_all_mimulus_values_by_independent_direct_iteration()

    def test_lp_reverification_success_is_recorded(self):
        for row in self.report["metabolism"]:
            with self.subTest(scenario=row["id"]):
                self.assertEqual("VERIFIED", row.get("reverification_status"))

    def test_mimulus_rejects_corrupted_certificate_metadata(self):
        result = self.report["mimulus"]
        for key, value in [("order", 1), ("wM", ["0", "0", "0"]),
                           ("wM2", ["0", "0", "0"]), ("minimality_minor", "0"),
                           ("minimality_minor_columns", [0, 0])]:
            bad = copy.deepcopy(result["certificate"])
            bad[key] = value
            with self.subTest(field=key):
                self.assertFalse(recurrence_valid(result["source"], bad))

    @unittest.skipUnless(os.environ.get("BIO_TEST_CLASSPATH"), "run.sh supplies the compiled Java consumer")
    def test_java_observation_uses_the_actual_fixture_weights(self):
        fixture = copy.deepcopy(MODELS)
        fixture["mimulus"]["observation"] = ["1", "0", "0"]
        fixture["mimulus"]["workloads"] = [{"id": "changed_observation", "indices": [0, 1, 2]}]
        fixture["metabolism"]["scenarios"] = []
        with tempfile.TemporaryDirectory(prefix="biology-observation-test-") as directory:
            source = Path(directory) / "model.json"
            result = Path(directory) / "result.json"
            source.write_text(json.dumps(fixture))
            process = subprocess.run([os.environ["BIO_TEST_JAVA"], "-cp", os.environ["BIO_TEST_CLASSPATH"],
                                      "BiologyStudy", str(source), str(result), "test-fixture"],
                                     text=True, capture_output=True, check=False)
            self.assertEqual(0, process.returncode, process.stderr)
            output = json.loads(result.read_text())["mimulus"]
            self.assertTrue(recurrence_valid(output["source"], output["certificate"]))
            self.assertEqual(["1", "0", "0"], output["source"]["observation"])
            matrix = matrix_for_mimulus()
            for row in output["workloads"][0]["starts"]:
                state = list(map(Q, row["initial"]))
                values = []
                for _ in range(3):
                    values.append(state[0])
                    state = [dot(mrow, state) for mrow in matrix]
                text = "\n".join(canonical(value) for value in values)
                self.assertEqual(hashlib.sha256(text.encode()).hexdigest(), row["values_sha256"])

    def test_full_cost_ledgers_balance_and_direct_reuses_projections(self):
        for workload in self.report["mimulus"]["workloads"]:
            recurrence = workload["recurrence_cost"]
            direct = workload["direct_cost"]
            self.assertEqual(recurrence["prepare_and_proof"] + recurrence["prepare_indices_and_proof"]
                             + sum(row["recurrence_work"] for row in workload["starts"]), recurrence["total"])
            self.assertEqual(direct["prepare_indices"] + sum(row["direct_work"] for row in workload["starts"]),
                             direct["total"])
            self.assertEqual("DIRECT", direct["selected_strategy"])

    def test_lp_certificates_on_the_original_model_and_corruptions(self):
        expected = {"toy1_growth": "5", "toy2_growth": "10", "toy2_blocked": "0",
                    "toy2_requested_growth": None}
        self.assertEqual(set(expected), {row["id"] for row in self.report["metabolism"]})
        for row in self.report["metabolism"]:
            scenario = next(s for s in MODELS["metabolism"]["scenarios"] if s["id"] == row["id"])
            source, labels, stoichiometry, reactions = source_for(scenario)
            self.assertEqual(source, row["source"])
            self.assertEqual(labels, row["constraint_order"])
            self.assertEqual([r["id"] for r in reactions], row["reaction_order"])
            self.assertEqual("VERIFIED", row["status"])
            self.assertTrue(certificate_valid(source, row["certificate"]))
            if expected[row["id"]] is None:
                self.assertEqual("INFEASIBLE", row["certificate"]["kind"])
                self.assertEqual(-1, dot(source["b"], row["certificate"]["y"]))
            else:
                self.assertEqual("OPTIMAL", row["certificate"]["kind"])
                self.assertEqual(Q(expected[row["id"]]), dot(source["c"], row["certificate"]["x"]))
                self.assertTrue(all(dot(metabolite, row["certificate"]["x"]) == 0
                                    for metabolite in stoichiometry))
            bad = copy.deepcopy(row["certificate"])
            bad["y"][0] = "-1"
            self.assertFalse(certificate_valid(source, bad))
            changed = copy.deepcopy(source)
            changed["b"][0] = "1"
            self.assertFalse(certificate_valid(changed, row["certificate"]))
            self.assertEqual("INVALID", row["corrupt_witness_status"])
            self.assertEqual("INVALID", row["changed_source_status"])
            self.assertEqual("UNAVAILABLE", row["budget_stop"]["status"])
            self.assertFalse(row["budget_stop"]["has_certificate"])

    def test_scipy_highs_agrees_on_all_four_declared_cases(self):
        from scipy.optimize import linprog
        for row in self.report["metabolism"]:
            source = row["source"]
            result = linprog([-float(Q(x)) for x in source["c"]],
                             A_ub=[[float(Q(x)) for x in r] for r in source["A"]],
                             b_ub=[float(Q(x)) for x in source["b"]],
                             bounds=[(None, None)]*len(source["c"]), method="highs")
            if row["certificate"]["kind"] == "INFEASIBLE":
                self.assertEqual(2, result.status)
            else:
                self.assertTrue(result.success, result.message)
                self.assertAlmostEqual(float(dot(source["c"], row["certificate"]["x"])), -result.fun, places=9)


def numerical_baselines():
    import scipy
    from scipy.optimize import linprog
    report = json.loads(RESULT.read_text())
    rows = []
    for row in report["metabolism"]:
        start = time.perf_counter_ns()
        source = row["source"]
        a = [[float(Q(x)) for x in r] for r in source["A"]]
        b = [float(Q(x)) for x in source["b"]]
        c = [-float(Q(x)) for x in source["c"]]
        convert_ns = time.perf_counter_ns() - start
        start = time.perf_counter_ns()
        result = linprog(c, A_ub=a, b_ub=b, bounds=[(None, None)]*len(c), method="highs")
        solve_ns = time.perf_counter_ns() - start
        rows.append({"id": row["id"], "status": int(result.status), "message": result.message,
                     "optimum": float(-result.fun) if result.success else None,
                     "conversion_ns": convert_ns, "solve_ns": solve_ns,
                     "total_ns": convert_ns + solve_ns, "nit": result.nit})
    return {"python": platform.python_version(), "scipy": scipy.__version__, "method": "highs",
            "timing_scope": "One diagnostic pass; imports, JVM startup and compilation excluded. Different arithmetic, implementations and warmup: no speed ratio justified.",
            "cases": rows}


if __name__ == "__main__":
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BiologicalConsumerTests)
    outcome = unittest.TextTestRunner(verbosity=2).run(suite)
    if not outcome.wasSuccessful():
        raise SystemExit(1)
    baseline = numerical_baselines()
    path = RESULT.with_name("scipy-baseline.json")
    path.write_text(json.dumps(baseline, indent=2) + "\n")
    print(f"Independent exact checks passed; numerical baseline written to {path.name}")
