"""Compare active and uniform experiments with public DiscoverPhysics particle executors."""
import argparse
import ast
import json
from pathlib import Path

import numpy as np

from confirmation import ConfirmationSeries

from force_search import discover, intervals, select
import probe_search
import particle_adapter


def settings(rng, count):
    menu = []
    for _ in range(count):
        radius = rng.uniform(1.8, 5.5)
        angle = rng.uniform(-np.pi, np.pi)
        unit = np.array([np.cos(angle), np.sin(angle)])
        velocity = rng.uniform(.25, .85) * np.array([-unit[1], unit[0]]) + rng.uniform(-.1, .1) * unit
        menu.append(dict(p1=float(rng.uniform(.5, 2.)), p2=float(rng.uniform(.6, 2.)),
                         pos2=(radius * unit).tolist(), velocity2=velocity.tolist(), duration=5.,
                         measurement_times=np.linspace(0., 5., 10).tolist()))
    return menu


def acquire(run, seed, budget, active, stop_nmse=None, confirmations=1):
    """The learner receives only a sampling function. World metadata and evaluator stay with the caller."""
    rng = np.random.default_rng(seed)
    initial = settings(rng, 2)
    menu = settings(rng, 16)
    choices = np.random.default_rng(seed + 1)
    tape, observations = [], []
    series = ConfirmationSeries(stop_nmse, confirmations)
    for request in initial:
        response, = run([request])
        tape.append(dict(request=request, response=response, calibration=True))
        observations.append(intervals(request, response))
    for _ in range(budget - len(initial)):
        models = discover(observations)
        choice = select(menu, models) if active else choices.integers(len(menu))
        request = menu.pop(choice)
        response, = run([request])
        tape.append(dict(request=request, response=response, forecast_cv_error=models[0].cv_error))
        confirmed = series.observe(models[0], tape[-1], len(tape), budget)
        if confirmed is not None:
            return confirmed, tape
        observations.append(intervals(request, response))
    return discover(observations)[0], tape


def evaluate(executor, source, cases):
    from scienceagent.evaluator import CircleEvaluator, EtherEvaluator, Evaluator, HubbleEvaluator
    from scienceagent.executor import NBodyCircleExecutor, NBodyEtherExecutor, NBodyHubbleExecutor
    evaluator = next((grade for kind, grade in ((NBodyCircleExecutor, CircleEvaluator),
                     (NBodyEtherExecutor, EtherEvaluator), (NBodyHubbleExecutor, HubbleEvaluator))
                      if isinstance(executor, kind)), Evaluator)
    result = evaluator(executor, test_cases=cases).evaluate(source, verbose=False)
    scores = []
    for trajectory in result["trajectories"]:
        actual = np.asarray(trajectory["gt"])
        if hasattr(evaluator, "PROBE_SLICE"):
            actual = actual[:, evaluator.PROBE_SLICE, :]
        # Match the evaluator's squared-distance sum per particle, then its mean over particles.
        spread = np.mean(np.sum(np.var(actual, axis=0), axis=-1))
        # Normalization uses centered ground-truth motion on this independent trajectory.
        # Preserve failed/degenerate cases explicitly in strict JSON.
        error = trajectory["error"]
        scores.append(dict(mse=float(error) if np.isfinite(error) else None,
                           centered_nmse=float(error / spread) if np.isfinite(error) and spread > 0 else None))
    return scores


def topology(law_stub, instructions):
    """Select the adapter from the public input contract given to the learner."""
    signature = ast.parse(law_stub).body[0].args
    parameters = [arg.arg for arg in signature.args]
    if parameters == ["pos1", "pos2", "p1", "p2", "velocity2", "duration"]:
        return acquire, evaluate, settings
    if (parameters == ["positions", "velocities", "duration"]
            and instructions == "PhysicsSchool/prompts/probes_instructions.md"):
        return probe_search.acquire, probe_search.evaluate, probe_search.settings
    if (parameters == ["positions", "velocities", "duration"]
            and instructions == "PhysicsSchool/prompts/circle_instructions.md"):
        return particle_adapter.acquire_ring, evaluate, particle_adapter.ring_settings
    if (parameters == ["positions", "velocities", "masses", "duration"]
            and instructions == "PhysicsSchool/prompts/probes_with_masses_instructions.md"):
        return particle_adapter.acquire_masses, evaluate, particle_adapter.mass_settings
    return None


def main():
    from scienceagent.worlds import get_world
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--world", required=True)
    parser.add_argument("--seeds", type=int, nargs="+", default=[2141, 9029])
    parser.add_argument("--budget", type=int, default=5)
    parser.add_argument("--noise", type=float, default=.002)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--stop-nmse", type=float, help="return the frozen model when a new paid trajectory confirms it")
    parser.add_argument("--confirmations", type=int, choices=(1, 2), default=1,
                        help="number of consecutive paid trajectories confirming the same frozen model")
    args = parser.parse_args()
    if args.confirmations == 2 and args.stop_nmse is None:
        parser.error("two confirmations require --stop-nmse")
    if args.stop_nmse is not None and (not np.isfinite(args.stop_nmse) or args.stop_nmse < 0):
        parser.error("the optional confirmation threshold must be finite and nonnegative")
    if not 2 <= args.budget <= 18 or not np.isfinite(args.noise) or args.noise < 0 or min(args.seeds) < 0:
        parser.error("budget must be 2..18, noise and seeds must be nonnegative")
    args.output.mkdir(exist_ok=True, parents=True)
    for seed in args.seeds:
        for policy in ("active", "uniform"):
            world = get_world(args.world, engine="nbody", noise_std=args.noise, noise_seed=seed)
            adapter = topology(world["law_stub"], world["instructions"])
            if adapter is None:
                parser.error("the public input contract has no supported observation adapter")
            learn, grade, conditions = adapter
            executor = world["executor"]
            model, tape = learn(executor.run, seed, args.budget, policy == "active", args.stop_nmse, args.confirmations)
            source = model.source()
            # Independent seeds and observations enter only after the full model and acquisition tape are frozen.
            with executor.noise_disabled():
                comparison = grade(executor, source, conditions(np.random.default_rng(seed + 100_000), 4))
            prefix = args.output / f"{args.world}-{seed}-{policy}"
            prefix.with_suffix(".py").write_text(source)
            prefix.with_suffix(".txt").write_text(model.explanation() + "\n")
            prefix.with_suffix(".json").write_text(json.dumps(dict(
                world=args.world, seed=seed, policy=policy, budget=args.budget,
                stop_nmse=args.stop_nmse, confirmations=args.confirmations, spent=len(tape), noise=args.noise, cv_error=model.cv_error, test=comparison, acquisitions=tape
            ), allow_nan=False, indent=2) + "\n")
            print(prefix.name, [round(v["centered_nmse"], 6) if v["centered_nmse"] is not None else None
                                for v in comparison], flush=True)


if __name__ == "__main__":
    main()
