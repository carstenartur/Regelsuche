import unittest
from types import SimpleNamespace
from unittest.mock import patch

import numpy as np

from confirmation import ConfirmationSeries, observation_error
from run import acquire


def linear_law():
    return "import numpy as np\ndef discovered_law(pos1, pos2, p1, p2, velocity, t):\n    return np.array(pos2) + t*np.array(velocity), velocity\n"


def constant_velocity(requests):
    return [dict(measurement_times=q["measurement_times"],
                 pos2=[(np.array(q["pos2"]) + t*np.array(q["velocity2"])).tolist()
                       for t in q["measurement_times"]]) for q in requests]


class ConfirmationTest(unittest.TestCase):
    def test_frozen_model_returns_only_after_paying_for_an_independent_confirmation(self):
        model = SimpleNamespace(source=linear_law, cv_error=0)
        with patch("run.discover", return_value=[model]) as fit, patch("run.intervals", return_value=None):
            selected, tape = acquire(constant_velocity, 19, 5, False, .01)
        self.assertIs(model, selected)
        self.assertEqual(3, len(tape))
        fit.assert_called_once()
        self.assertEqual(0., tape[-1]["prospective_nmse"])

    def test_two_confirmations_use_one_frozen_model_while_selection_refits(self):
        first, second = [SimpleNamespace(source=linear_law, cv_error=0) for _ in range(2)]
        sizes = []
        def refit(observations):
            sizes.append(len(observations))
            return [first if len(sizes) == 1 else second]
        with patch("run.discover", side_effect=refit), patch("run.intervals", return_value=None):
            selected, tape = acquire(constant_velocity, 19, 5, False, .01, 2)
        self.assertIs(first, selected)
        self.assertEqual([2, 3], sizes)
        self.assertEqual([2, 2], [r["confirmation_training_buys"] for r in tape[2:]])
        self.assertEqual([1, 2], [r["confirmation_count"] for r in tape[2:]])

    def test_full_budget_refits_even_when_last_purchase_confirms(self):
        laws = [SimpleNamespace(source=linear_law, cv_error=0) for _ in range(3)]
        with patch("run.discover", side_effect=[[m] for m in laws]), patch("run.intervals", return_value=None):
            selected, tape = acquire(constant_velocity, 19, 4, False, .01, 2)
        self.assertIs(laws[-1], selected)
        self.assertEqual(4, len(tape))

    def test_failed_repeat_resets_the_frozen_model(self):
        series = ConfirmationSeries(.01, 2)
        a, b, c = object(), object(), object()
        with patch("confirmation.confirm", side_effect=[.001, None, .002]) as check:
            records = [dict(request={}, response={}) for _ in range(3)]
            for i, model in enumerate([a, b, c]):
                self.assertIsNone(series.observe(model, records[i], 3+i, 9))
        self.assertEqual([a, a, c], [call.args[0] for call in check.call_args_list])
        self.assertEqual([1, 0, 1], [r["confirmation_count"] for r in records])

    def test_degenerate_or_nonfinite_motion_cannot_confirm(self):
        empty_motion = np.zeros((3, 2))
        self.assertIsNone(observation_error(empty_motion, empty_motion))
        self.assertIsNone(observation_error([[float("nan"), 0]], [[1., 0]]))
