"""Provider choices and complete CV pools cross the same strict estimator transport."""

import subprocess
import unittest
from unittest.mock import patch

import numpy as np
import regelsuche_srbench_regressor as bridge
from sklearn.base import clone
import worker


BIDIRECTIONAL = ("equation-providers/v1;provider=bidirectional;rows=96;forward=512;backward=512;"
                 "backwardDepth=3;matches=4096;proposals=32;localGeneration=5000000;candidates=768;"
                 "nodes=63;depth=12;parameters=12;iterations=20;fitting=20000000;population=32;"
                 "generations=6;seed=4721;allocation=FAIR;generation=20000000")


class ProviderTransportTest(unittest.TestCase):
    def setUp(self):
        self.x = np.arange(12.).reshape(-1, 1)
        self.fields = dict(PROFILE="joint", SELECTION="cv", FORMULA="2*x0+3", FAMILY="linear",
                           RANK="0", CANDIDATES="0", CV_WINNER="linear", CV_PREDICTIONS="24",
                           CV_MSE_linear="0", CV_MSE_best="1", EXPORT_CANDIDATES="true",
                           POOL_SIZE="3", POOL_SELECTED_INDEX="3", POOL_SYMBOLIC_COUNT="2",
                           CANDIDATE_1="x0", CANDIDATE_2="x0*x0", CANDIDATE_3="2*x0+3",
                           POOL_SOURCE_1="symbolic", POOL_SOURCE_2="symbolic", POOL_SOURCE_3="linear",
                           POOL_SYMBOLIC_RANK_1="1", POOL_SYMBOLIC_RANK_2="2", POOL_SYMBOLIC_RANK_3="0")

    def invoke(self, fields, estimator=None, extra=""):
        estimator = estimator or bridge.RegelsucheRegressor(selection="cv", export_candidates=True)
        data = ("".join(f"{key}\t{value}\n" for key, value in fields.items()) + extra).encode()
        result = subprocess.CompletedProcess([], 0, stdout=data, stderr=b"")
        with patch.object(bridge.subprocess, "run", return_value=result) as run:
            estimator.fit(self.x, 2*self.x[:, 0]+3)
        return estimator, run.call_args.args[0]

    def configured(self):
        fields = dict(self.fields, PROVIDER_CONFIGURATION=BIDIRECTIONAL, PROVIDER_NAMES="bidirectional", CV_SEARCHES="7")
        for i in range(1, 8):
            fields[f"CV_SEARCH_{i}_PROVIDER_CONFIGURATION"] = BIDIRECTIONAL
        return fields

    def test_worker_accepts_explicit_provider_with_cross_validation(self):
        try:
            config = worker._configuration({"provider": "projected-response,additive-knots", "selection": "cv"})
        except ValueError as exc:
            self.fail(f"The configured CV procedure must reach the estimator: {exc}")
        self.assertEqual(config["provider"], "projected-response,additive-knots")
        self.assertEqual(config["selection"], "cv")

    def test_reference_winner_has_distinct_pool_index_and_symbolic_rank(self):
        est, _ = self.invoke(self.fields)
        self.assertEqual((est.rank_, est.candidate_count_), (0, 0))
        self.assertEqual((est.selected_pool_index_, est.pool_count_), (3, 3))
        self.assertEqual(est.candidate_symbolic_ranks_, (1, 2, 0))
        self.assertEqual(est.candidate_sources_, ("symbolic", "symbolic", "linear"))
        self.assertEqual(bridge.candidates(est)[2], bridge.model(est))
        np.testing.assert_array_equal(est.predict([[2.], [3.]]), [7., 9.])

    def test_provider_choice_survives_clone_and_requires_java_confirmation(self):
        estimator = clone(bridge.RegelsucheRegressor(provider="bidirectional", selection="cv", export_candidates=True))
        fields = dict(self.configured(), CV_SEARCH_1_PROVIDER_GENERATION_1="bidirectional_equation\tbounded")
        est, command = self.invoke(fields, estimator)
        self.assertEqual(command[command.index("--provider")+1], "bidirectional")
        self.assertEqual(est.provider_configuration_, BIDIRECTIONAL)
        self.assertEqual(est.provider_names_, ("bidirectional",))
        self.assertIn("CV_SEARCH_1_PROVIDER_GENERATION_1", est.provider_evidence_)
        with self.assertRaises(ValueError):
            self.invoke(self.fields, estimator)
        self.assertFalse(hasattr(estimator, "provider_configuration_"))
        self.assertFalse(hasattr(estimator, "candidate_models_"))

    def test_exact_configuration_reaches_java_unchanged(self):
        fields = self.configured()
        estimator = clone(bridge.RegelsucheRegressor(provider_config=BIDIRECTIONAL, selection="cv", export_candidates=True))
        _, command = self.invoke(fields, estimator)
        self.assertEqual(command[command.index("--provider-config")+1], BIDIRECTIONAL)
        with self.assertRaises(ValueError):
            self.invoke(dict(fields, PROVIDER_CONFIGURATION=BIDIRECTIONAL.replace("rows=96", "rows=64")), estimator)

    def test_incomplete_or_inconsistent_pools_fail_without_partial_fitted_state(self):
        cases = [dict(self.fields, POOL_SELECTED_INDEX="2"), dict(self.fields, POOL_SYMBOLIC_COUNT="3"),
                 dict(self.fields, POOL_SYMBOLIC_RANK_3="3"), dict(self.fields, POOL_SOURCE_3="ridge"),
                 dict(self.fields, CANDIDATE_4="x0"), dict(self.fields, POOL_SOURCE_4="linear"),
                 {k: v for k, v in self.fields.items() if k != "CANDIDATE_2"},
                 {k: v for k, v in self.fields.items() if k != "POOL_SOURCE_1"}]
        for fields in cases:
            with self.subTest(fields=fields), self.assertRaises(ValueError):
                self.invoke(fields)
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            self.invoke(self.fields, extra="POOL_SIZE\t3\n")

    def test_ambiguous_provider_settings_fail_before_java(self):
        with patch.object(bridge.subprocess, "run") as run:
            for kwargs in ({"provider": "unknown"}, {"provider": "none,additive-knots"},
                           {"provider": "additive-knots,additive-knots"}, {"provider": ""},
                           {"provider": "bidirectional", "provider_config": BIDIRECTIONAL},
                           {"provider_config": {}}, {"provider_config": "equation-providers/v3;count=1"}):
                with self.subTest(kwargs=kwargs), self.assertRaises(ValueError):
                    bridge.RegelsucheRegressor(**kwargs).fit(self.x, self.x[:, 0])
            run.assert_not_called()


if __name__ == "__main__":
    unittest.main()
