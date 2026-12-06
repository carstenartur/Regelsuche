import unittest

import numpy as np
from scipy.integrate import solve_ivp

from force_search import discover, intervals
from probe_search import ProbeLaw
from run import acquire, settings


class ForceSearchTest(unittest.TestCase):
    def test_blind_trajectory_refitting_recovers_a_displaced_oscillator(self):
        origin = np.array([.43, -.31])
        def simulator(requests):
            records = []
            for request in requests:
                p1, p2 = request["p1"], request["p2"]
                def derivative(t, state):
                    return np.r_[state[2:], .31 * p1 / p2 * (origin - state[:2])]
                times = request["measurement_times"]
                sol = solve_ivp(derivative, [0., times[-1]], request["pos2"] + request["velocity2"],
                                t_eval=times, atol=1e-11, rtol=1e-10)
                records.append(dict(measurement_times=times, pos2=sol.y[:2].T.tolist(),
                                    velocity2=sol.y[2:].T.tolist()))
            return records

        law, tape = acquire(simulator, seed=6721, budget=5, active=True)
        self.assertEqual(5, len(tape))
        np.testing.assert_allclose(law.center, origin, atol=.02)
        self.assertEqual(law.power.radius, 1.)
        self.assertEqual((law.power.source, law.power.probe), (1, -1))
        source = {}
        exec(law.source(), source)
        check, = settings(np.random.default_rng(8401), 1)
        observed, = simulator([check])
        predicted, velocity = source["discovered_law"]([0., 0.], check["pos2"], check["p1"], check["p2"],
                                                      check["velocity2"], check["duration"])
        np.testing.assert_allclose(predicted, observed["pos2"][-1], atol=.09)
        self.assertTrue(np.isfinite(velocity).all())
        self.assertIn("radial component", law.explanation())

    def test_observation_and_model_search_preconditions(self):
        with self.assertRaises(ValueError):
            intervals(dict(p1=1, p2=1), dict(measurement_times=[0, 0, 1], pos2=[[0, 0]] * 3,
                                              velocity2=[[0, 0]] * 3))
        with self.assertRaises(ValueError):
            discover([])

    def test_multi_particle_export_and_training_fields_share_symmetries(self):
        law = ProbeLaw(1, -1., 1., (.2, .3), 0.)
        pos = np.array([[1., .1], [-1., .1], [.2, 3.]])
        v = np.zeros_like(pos)
        shift = np.array([2., -3.])
        np.testing.assert_allclose(law.acceleration(pos + shift), law.acceleration(pos))
        namespace = {}
        exec(law.source(), namespace)
        propagate = namespace["discovered_law"]
        np.testing.assert_allclose(propagate(pos + shift, v, .4), np.array(propagate(pos, v, .4)) + shift)
        self.assertIn("centroid", law.explanation())


if __name__ == "__main__":
    unittest.main()
