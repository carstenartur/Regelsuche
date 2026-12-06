import unittest
from types import SimpleNamespace
from unittest.mock import patch

import numpy as np

from confirmation import observation_error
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

    def test_degenerate_or_nonfinite_motion_cannot_confirm(self):
        empty_motion = np.zeros((3, 2))
        self.assertIsNone(observation_error(empty_motion, empty_motion))
        self.assertIsNone(observation_error([[float("nan"), 0]], [[1., 0]]))
