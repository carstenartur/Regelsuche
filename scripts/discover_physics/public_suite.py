"""Evaluate the frozen learner on the 11 published DiscoverPhysics worlds (trajectory metric only)."""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path
import runpy
import subprocess
import sys
import traceback

from evidence import audit, freeze, sha256
from run import topology


UPSTREAM = "33b7fa9df96de9c35744efd181ca7e5a8dd60ad5"
PUBLIC_WORLDS = ("gravity", "yukawa", "hubble", "ether", "oscillator", "circle", "extra_dimensions",
                 "fractional", "dark_matter", "three_species", "coulomb_easy")
COLUMNS = ("world", "seed", "policy", "budget", "noise_std", "status", "spent", "held_out_cases",
           "mean_particle_mse", "normalized_mse", "law_sha256", "explanation_sha256", "tape_sha256",
           "error_type", "error_sha256")


def trial(name, seed, policy, budget, world_variance, output):
    from scienceagent.evaluator import (CircleEvaluator, DarkMatterEvaluator, EtherEvaluator, Evaluator,
                                        HubbleEvaluator, ThreeSpeciesEvaluator)
    from scienceagent.worlds import get_world

    # Match the two six-decimal conversions in upstream's generated benchmark shell runner.
    noise_std = round(0.05 * round(math.sqrt(world_variance), 6), 6)
    world = get_world(name, engine="nbody", noise_std=noise_std, noise_seed=seed)
    row = dict(world=name, seed=seed, policy=policy, budget=budget, noise_std=noise_std)
    adapter = topology(world["law_stub"], world["instructions"])
    if adapter is None:
        return dict(row, status="unsupported-input-contract", spent=0)
    acquire, _, _ = adapter
    model, tape = acquire(world["executor"].run, seed, budget, policy == "active")
    source = model.source()
    explanation = model.explanation() + "\n"
    prefix = output / f"{name}-{seed}-{policy}"
    for data, suffix, column in [(source, ".py", "law_sha256"), (explanation, ".txt", "explanation_sha256")]:
        written = data.encode("utf-8")
        prefix.with_suffix(suffix).write_bytes(written)
        row[column] = hashlib.sha256(written).hexdigest()
    prefix.with_suffix(".json").write_text(json.dumps(tape, allow_nan=False) + "\n", encoding="utf-8")
    row["tape_sha256"] = sha256(prefix.with_suffix(".json"))
    # Only the grading side knows the world name. Mirror ScienceAgent/run_discovery.py dispatch.
    evaluator = {"dark_matter": DarkMatterEvaluator, "three_species": ThreeSpeciesEvaluator,
                 "circle": CircleEvaluator, "ether": EtherEvaluator, "hubble": HubbleEvaluator}.get(name, Evaluator)
    result = evaluator(world["executor"]).evaluate(source, verbose=False)
    error = result["mean_pos_error"]
    row.update(spent=len(tape), held_out_cases=len(result["per_case"]))
    if not math.isfinite(error):
        return dict(row, status="nonfinite-evaluation")
    return dict(row, status="scored", mean_particle_mse=error, normalized_mse=error / world_variance)


def recorded_trial(name, seed, policy, budget, world_variance, output):
    """Keep a failed run in the declared denominator and preserve its diagnostic separately."""
    try:
        return trial(name, seed, policy, budget, world_variance, output)
    except MemoryError:
        raise  # A resource-exhausted process cannot reliably continue producing evidence.
    except Exception as error:
        path = output / f"{name}-{seed}-{policy}.error.txt"
        path.write_text(traceback.format_exc(), encoding="utf-8")
        return dict(world=name, seed=seed, policy=policy, budget=budget,
                    noise_std=round(0.05 * round(math.sqrt(world_variance), 6), 6),
                    status="failed", error_type=type(error).__name__, error_sha256=sha256(path))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--upstream", type=Path, required=True, help="checkout of the pinned public simulator")
    parser.add_argument("--output", type=Path, required=True, help="empty directory for measurements and frozen laws")
    parser.add_argument("--worlds", nargs="+", choices=PUBLIC_WORLDS, default=PUBLIC_WORLDS)
    parser.add_argument("--seeds", nargs="+", type=int, default=[0, 1])
    parser.add_argument("--budget", type=int, default=5)
    args = parser.parse_args()
    if not 2 <= args.budget <= 18 or min(args.seeds) < 0:
        parser.error("budget must be 2..18 and seeds must be nonnegative")
    if len(set(args.worlds)) != len(args.worlds) or len(set(args.seeds)) != len(args.seeds):
        parser.error("each world and seed must occur once")
    root = args.upstream.resolve()
    git = ["git", "-C", str(root)]
    revision = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
    if revision != UPSTREAM or subprocess.check_output(git + ["status", "--porcelain", "--untracked-files=no"]):
        parser.error(f"public simulator and scorer must match revision {UPSTREAM}")
    sys.path[:0] = [str(root / "ScienceAgent"), str(root / "PhysicsSchool")]
    variance = runpy.run_path(str(root / "scripts" / "run_benchmark.py"))["_WORLD_VARS"]
    args.output.mkdir(parents=True, exist_ok=True)
    if any(args.output.iterdir()):
        parser.error("select an empty output directory to avoid mixing runs")
    freeze(args.output, root, revision, args.worlds, args.seeds, args.budget, variance, Path(__file__).parent)
    with (args.output / "scores.tsv").open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=COLUMNS, delimiter="\t", lineterminator="\n")
        writer.writeheader()
        for name in args.worlds:
            for seed in args.seeds:
                for policy in ("active", "uniform"):
                    row = recorded_trial(name, seed, policy, args.budget, variance[name], args.output)
                    writer.writerow(row)
                    stream.flush()
                    print(name, seed, policy, row["status"], row.get("normalized_mse", ""), flush=True)
    (args.output / "summary.json").write_text(
        json.dumps(audit(args.output), allow_nan=False, sort_keys=True, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
