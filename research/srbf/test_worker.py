"""Boundary controls; real Java and the upstream wire protocol use verify_protocol.py."""

import subprocess
import unittest
from unittest.mock import patch

import worker


class WorkerContractTest(unittest.TestCase):
    def setUp(self):
        self.options = {"profile": "joint", "selection": "parsimonious", "max_time": 5}
        self.state = {"configuration": worker._configuration(self.options), "java_version": "test"}
        self.x = [[float(i)] for i in range(12)]
        self.y = [2*i + 3 for i in range(12)]

    def invoke(self, **changes):
        args = dict(x=self.x, y=self.y, x_val=[], variables=["position"],
                    meta={}, options=self.options, state=self.state)
        args.update(changes)
        return worker.fit(**args)

    def test_support_only_reaches_existing_estimator(self):
        with patch.object(worker.bridge, "RegelsucheRegressor") as cls, \
                patch.object(worker.bridge, "model", return_value="2*position+3"), \
                patch.object(worker.bridge, "candidates", return_value=["position", "2*position+3"]):
            est = cls.return_value.fit.return_value
            est.candidate_count_, est.rank_, est.family_ = 2, 2, "affine"
            est.candidate_symbolic_ranks_, est.candidate_sources_ = (1, 2), ("symbolic", "symbolic")
            est.pool_count_, est.selected_pool_index_ = 2, 2
            est.provider_configuration_, est.provider_evidence_ = None, {}
            result = self.invoke(x_val=object(), meta=object())
            data, targets = cls.return_value.fit.call_args.args
            self.assertEqual(list(data.columns), ["position"])
            self.assertEqual(data.values.tolist(), self.x)
            self.assertIs(targets, self.y)
            self.assertEqual(cls.call_args.kwargs["profile"], "joint")
            self.assertEqual(cls.call_args.kwargs["selection"], "parsimonious")
            self.assertTrue(cls.call_args.kwargs["export_candidates"])
            self.assertGreater(cls.call_args.kwargs["max_time"], 0)
            self.assertLessEqual(cls.call_args.kwargs["max_time"], 5)
            self.assertEqual(result["expression"], "2*position+3")
            self.assertEqual(result["extra"]["sdk_candidate_count"], 2)
            self.assertEqual(result["extra"]["candidate_export"], "complete_final_ranking")
            self.assertNotIn("y_pred_val", result)
            self.assertEqual(result["candidates"], ["position", "2*position+3"])
            self.assertEqual(result["candidate_extras"], {
                "sdk_rank": [1, 2],
                "pool_index": [1, 2], "source": ["symbolic", "symbolic"],
                "expression_before_judge_spelling": ["position", "2*position+3"]})

    def test_judge_spelling_preserves_pool_and_selected_rank(self):
        originals = ["position", "sign(position-1.0)"]
        with patch.object(worker.bridge, "RegelsucheRegressor") as cls, \
                patch.object(worker.bridge, "model", return_value=originals[1]), \
                patch.object(worker.bridge, "candidates", return_value=originals):
            est = cls.return_value.fit.return_value
            est.candidate_count_, est.rank_, est.family_ = 2, 2, "signed"
            est.candidate_symbolic_ranks_, est.candidate_sources_ = (1, 2), ("symbolic", "symbolic")
            est.pool_count_, est.selected_pool_index_ = 2, 2
            est.provider_configuration_, est.provider_evidence_ = None, {}
            result = self.invoke()
            self.assertEqual(len(result["candidates"]), 2)
            self.assertEqual(result["candidates"][0], originals[0])
            self.assertEqual(result["expression"], result["candidates"][1])
            self.assertNotIn("sign(", result["expression"])
            self.assertEqual(result["candidate_extras"]["expression_before_judge_spelling"], originals)
            self.assertEqual(result["candidate_extras"]["sdk_rank"], [1, 2])

    def test_judge_spelling_keeps_other_bytes_and_nested_calls(self):
        unchanged = "((1.0000000000000002E-09*α)+exp(α))"
        self.assertEqual(worker._judge_expression(unchanged), unchanged)
        prefix, suffix = "((1.0000000000000002E-09*α)+", ")"
        converted = worker._judge_expression(prefix + "sign(sign(α))" + suffix)
        self.assertTrue(converted.startswith(prefix))
        self.assertTrue(converted.endswith(suffix))
        self.assertNotIn("sign(", converted)
        self.assertIn("(-0.0)", converted)
        for invalid in ("sign()", "sign(x,y)", "sign(x=1)"):
            with self.subTest(invalid=invalid), self.assertRaisesRegex(ValueError, "exactly one"):
                worker._judge_expression(invalid)

    def test_unknown_options_and_nonfinite_budgets_are_rejected(self):
        for options in ({"profil": "joint"}, {"profile": "secret-answer"}, {"selection": "oracle"},
                        {"provider": "unknown"}, {"provider": "additive-knots,additive-knots"},
                        {"max_time": 0}, {"max_time": -1}, {"max_time": True},
                        {"max_time": float("inf")}, {"max_time": float("nan")}, {"max_time": "5"}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                worker._configuration(options)

    def test_settings_cannot_change_after_startup(self):
        with self.assertRaisesRegex(ValueError, "initialized state"):
            self.invoke(options=dict(self.options, profile="recovered"))

    def test_ambiguous_names_fail_before_estimator(self):
        with patch.object(worker.bridge, "RegelsucheRegressor") as cls:
            for names in ([], ["pi"], ["x", "x"], ["x+y"], ["class"], ["sin"], ["ceil"], ["max"]):
                with self.subTest(names=names), self.assertRaises(ValueError):
                    self.invoke(variables=names)
            cls.assert_not_called()

    def test_fit_failure_propagates_without_fabricated_answer(self):
        with patch.object(worker.bridge, "RegelsucheRegressor") as cls:
            cls.return_value.fit.side_effect = TimeoutError("bounded")
            with self.assertRaisesRegex(TimeoutError, "bounded"):
                self.invoke()

    def test_java_21_rejected_and_java_25_recorded(self):
        for major in (21, 25):
            run = subprocess.CompletedProcess([], 0, stdout="", stderr=f'openjdk version "{major}.0.1"\n')
            with patch.object(worker.subprocess, "run", return_value=run):
                if major < 25:
                    with self.assertRaisesRegex(RuntimeError, "Java 25"):
                        worker.load({})
                else:
                    state = worker.load({})
                    self.assertIn("25.0.1", worker.info(state)["java_version"])
                    self.assertEqual(state["configuration"]["max_time"], 45)


if __name__ == "__main__":
    unittest.main()
