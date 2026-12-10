"""Check real public contracts, observed-only transport and the executable Java bridge."""
import json
import os
from pathlib import Path
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

from particle_adapter import ParticleModel, Runtime, acquire, collect_uniform, initial_state, observations, runtime_evidence
from run import evaluate, topology


class ParticleAdapterTest(unittest.TestCase):
    def test_contract_selection_and_observed_mass_transport(self):
        ring = topology("def discovered_law(positions, velocities, duration, **params): pass",
                        "PhysicsSchool/prompts/circle_instructions.md")
        mass = topology("def discovered_law(positions, velocities, masses, duration): pass",
                        "PhysicsSchool/prompts/probes_with_masses_instructions.md")
        self.assertIsNotNone(ring)
        self.assertIsNotNone(mass)
        self.assertIsNone(topology("def discovered_law(positions, velocities, duration): pass", "unknown.md"))
        response = dict(measurement_times=[0, 1, 2], positions=[[[0, 0], [1, 0]]] * 3,
                        velocities=[[[0, 0], [0, 0]]] * 3, particle_masses=[100, 2])
        self.assertEqual([100, 2], observations(response)["masses"])
        del response["velocities"]
        with self.assertRaises(KeyError):
            observations(response)

    def test_mass_initial_state_uses_only_observed_background_and_new_controls(self):
        observed = dict(background_initial_positions=[[1, 2]], background_initial_velocities=[[.1, .2]],
                        particle_masses=[100, 9])
        state = initial_state(dict(probe_positions=[[3, 4]], probe_velocities=[[.3, .4]], probe_masses=[2]), observed)
        self.assertEqual([100, 2], state["masses"])
        self.assertEqual([[1, 2], [3, 4]], state["positions"])
        self.assertEqual([[.1, .2], [.3, .4]], state["velocities"])

    def test_paid_budget_and_uniform_fallback_are_recorded(self):
        requests = []
        class FakeRuntime:
            command = ("java", "-cp", "fake", "ParticleBridge")
            def call(self, request):
                if request["mode"] == "select":
                    return dict(choice=-1)
                return dict(fit=dict(law={}, validationError=0), hypotheses=[])
        def run(experiments):
            requests.extend(experiments)
            return [dict(measurement_times=[0, 1, 2], positions=[[[0, 0], [1, 0], [-1, 0]]] * 3,
                         velocities=[[[0, 0], [0, 0], [0, 0]]] * 3) for _ in experiments]
        _, tape = acquire(run, 53, 5, True, False, FakeRuntime())
        self.assertEqual(5, len(requests))
        self.assertEqual(5, len(tape))
        self.assertEqual(["uniform-no-finite-disagreement"] * 3, [row["acquisition"] for row in tape[2:]])
        for masses in (False, True):
            _, reference = acquire(run, 53, 5, False, masses, FakeRuntime())
            shared = collect_uniform(run, 53, 5, masses)
            self.assertEqual(reference, shared)

    def test_export_executes_java_and_does_not_reimplement_a_force(self):
        model = ParticleModel(json.dumps(dict(fit=dict(law={"radialPower": 1}, validationError=0))),
                              Runtime(("java", "-cp", "runtime", "ParticleBridge")), True)
        namespace = {}
        exec(model.source(), namespace)
        with patch("subprocess.run", return_value=SimpleNamespace(stdout='{"positions":[[2,3]]}')) as call:
            self.assertEqual([[2, 3]], namespace["discovered_law"]([[0, 0]], [[0, 0]], [4], .5))
        request = json.loads(call.call_args.kwargs["input"])
        self.assertEqual([4], request["state"]["masses"])
        self.assertEqual("predict", request["mode"])

    def test_runtime_evidence_changes_with_compiled_classes(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "ParticleBridge.class"
            path.write_bytes(b"first")
            with patch.dict(os.environ, {"REGELSUCHE_PARTICLE_CLASSPATH": temporary}), \
                    patch("subprocess.run", return_value=SimpleNamespace(stdout="", stderr="java 25")):
                first = runtime_evidence()
                path.write_bytes(b"changed")
                second = runtime_evidence()
            self.assertNotEqual(first["classpath"][0]["sha256"], second["classpath"][0]["sha256"])

    def test_local_centered_normalization_matches_mean_particle_mse(self):
        class Single: pass
        class Ring: pass
        class Mass: pass
        class Expansion: pass
        class SingleGrade:
            def __init__(self, executor, test_cases): pass
            def evaluate(self, source, verbose):
                return dict(trajectories=[dict(gt=[[-1, 0], [1, 0]], error=1.)])
        class RingGrade(SingleGrade):
            def evaluate(self, source, verbose):
                return dict(trajectories=[dict(gt=[[[-1, 0]] * 11, [[1, 0]] * 11], error=1.)])
        class MassGrade(SingleGrade):
            PROBE_SLICE = slice(21, 26)
            def evaluate(self, source, verbose):
                return dict(trajectories=[dict(gt=[[[-100, 0]] * 21 + [[-1, 0]] * 5,
                                                  [[100, 0]] * 21 + [[1, 0]] * 5], error=1.)])
        modules = {"scienceagent.evaluator": SimpleNamespace(Evaluator=SingleGrade, CircleEvaluator=RingGrade,
                    EtherEvaluator=MassGrade, HubbleEvaluator=MassGrade),
                   "scienceagent.executor": SimpleNamespace(NBodyCircleExecutor=Ring, NBodyEtherExecutor=Mass,
                    NBodyHubbleExecutor=Expansion)}
        with patch.dict(sys.modules, modules):
            for kind in (Single, Ring, Mass, Expansion):
                with self.subTest(kind=kind.__name__):
                    self.assertEqual(1., evaluate(kind(), "unused", [{}])[0]["centered_nmse"])

    @unittest.skipUnless(os.environ.get("REGELSUCHE_PARTICLE_CLASSPATH"), "built Java SDK runtime not configured")
    def test_real_java_bridge_fits_and_exports_a_ballistic_control(self):
        trajectories = []
        for offset in [1, 2]:
            trajectories.append(dict(times=[0, 1, 2, 3, 4], masses=[1, 2],
                                     positions=[[[offset + .1 * t, 0], [-offset, .2 * t]] for t in range(5)],
                                     velocities=[[[.1, 0], [0, .2]]] * 5))
        runtime = Runtime.configured()
        result = runtime.call(dict(mode="fit", trajectories=trajectories))
        model = ParticleModel(json.dumps(result), runtime, True)
        namespace = {}
        exec(model.source(), namespace)
        actual = namespace["discovered_law"]([[3, 0], [-3, 0]], [[.1, 0], [0, .2]], [1, 2], 2)
        self.assertAlmostEqual(3.2, actual[0][0], places=10)
        self.assertAlmostEqual(.4, actual[1][1], places=10)
        self.assertEqual(0, result["fit"]["validationError"])
        choice = runtime.call(dict(mode="select", laws=result["hypotheses"], states=[dict(
            positions=[[3, 0], [-3, 0]], velocities=[[.1, 0], [0, .2]], masses=[1, 2])]))
        self.assertEqual(-1, choice["choice"])


if __name__ == "__main__":
    unittest.main()
