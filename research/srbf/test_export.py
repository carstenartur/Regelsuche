"""Controls for complete SDK candidate transport and unchanged default calls."""

import subprocess
import unittest
from unittest.mock import patch

import numpy as np
import pandas as pd
import regelsuche_srbench_regressor as bridge
from sklearn.base import clone
from sklearn.exceptions import NotFittedError


class CandidateExportTest(unittest.TestCase):
    def setUp(self):
        self.x = np.arange(12.).reshape(-1, 1)
        self.fields = {"PROFILE": "joint", "SELECTION": "parsimonious", "FORMULA": "x0+1",
                       "FAMILY": "control", "RANK": "2", "CANDIDATES": "2",
                       "EXPORT_CANDIDATES": "true", "CANDIDATE_1": "x0", "CANDIDATE_2": "x0+1"}

    def invoke(self, fields, estimator=None):
        data = "".join(f"{key}\t{value}\n" for key, value in fields.items()).encode()
        result = subprocess.CompletedProcess([], 0, stdout=data, stderr=b"")
        estimator = estimator or bridge.RegelsucheRegressor(export_candidates=True)
        with patch.object(bridge.subprocess, "run", return_value=result) as run:
            estimator.fit(self.x, self.x[:, 0]+1)
        return estimator, run.call_args.args[0]

    def test_complete_ordered_pool_and_clone_preserve_selected_rank(self):
        est, command = self.invoke(self.fields, clone(bridge.RegelsucheRegressor(export_candidates=True)))
        self.assertEqual(command[-2:], ["--export-candidates", "true"])
        self.assertEqual(est.raw_candidates_, ("x_0", "x_0+1"))
        self.assertEqual(bridge.candidates(est), ["x_0", "(x_0+1)"])
        self.assertEqual(bridge.candidates(est)[est.rank_-1], bridge.model(est))
        np.testing.assert_array_equal(est.predict([[2.], [3.]]), [3., 4.])

    def test_default_does_not_request_export_or_change_fields(self):
        fields = {k: v for k, v in self.fields.items() if not k.startswith("CANDIDATE_") and k != "EXPORT_CANDIDATES"}
        est, command = self.invoke(fields, bridge.RegelsucheRegressor())
        self.assertNotIn("--export-candidates", command)
        self.assertFalse(hasattr(est, "candidate_models_"))
        with self.assertRaises(NotFittedError):
            bridge.candidates(est)

    def test_missing_extra_or_inconsistent_candidates_fail_without_partial_pool(self):
        cases = []
        for key in ("EXPORT_CANDIDATES", "CANDIDATE_1", "CANDIDATE_2"):
            cases.append({k: v for k, v in self.fields.items() if k != key})
        cases.extend([dict(self.fields, CANDIDATE_3="x0"),
                      dict(self.fields, CANDIDATE_2="x0+2"),
                      dict(self.fields, EXPORT_CANDIDATES="false")])
        for fields in cases:
            with self.subTest(fields=fields), self.assertRaises(ValueError):
                self.invoke(fields)

    def test_failed_refit_clears_previous_candidate_export(self):
        est, _ = self.invoke(self.fields)
        with self.assertRaises(ValueError):
            est.fit(self.x[:7], self.x[:7, 0])
        self.assertFalse(hasattr(est, "raw_candidates_"))
        self.assertFalse(hasattr(est, "candidate_models_"))
        with self.assertRaises(NotFittedError):
            est.predict([[1.]])

    def test_cross_validation_export_requires_pool_provenance(self):
        for selection in bridge.CV_SELECTIONS:
            fields = dict(self.fields, SELECTION=selection, CV_WINNER="best", CV_PREDICTIONS="24", CV_MSE_best="0")
            if selection in ("cv_stable", "cv_regularized"):
                fields["CV_REJECTED"] = ""
            with self.subTest(selection=selection), self.assertRaises(ValueError):
                self.invoke(fields, bridge.RegelsucheRegressor(export_candidates=True, selection=selection))

    def test_candidate_variable_names_are_replaced_simultaneously(self):
        est = bridge.RegelsucheRegressor(export_candidates=True)
        est.n_features_in_ = 11
        est.candidate_models_ = ("x_1+x_10", "x_10-x_1")
        columns = ["v"+str(i) for i in range(11)]
        columns[1], columns[10] = "x_10", "position"
        x = pd.DataFrame(np.zeros((2, 11)), columns=columns)
        self.assertEqual(bridge.candidates(est, x), ["x_10+position", "position-x_10"])


if __name__ == "__main__":
    unittest.main()
