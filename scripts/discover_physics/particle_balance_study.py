"""Frozen three-arm comparison on identical new-seed public particle observation tapes."""
import argparse
from collections import Counter
import csv
from itertools import product
import json
import math
from pathlib import Path
import runpy
import subprocess
import sys
import time
import traceback

from evidence import sha256, snapshot
from particle_adapter import ParticleModel, Runtime, collect_uniform, observations, runtime_evidence
from public_suite import UPSTREAM


WORLDS = ("circle", "ether", "hubble")
SEEDS = (2, 3)
BUDGET = 5
ARMS = {"velocity_w2": (2, False), "velocity_w8": (8, False), "weak_position_w8": (8, True)}
SCHEMA = "regelsuche-particle-balance-study-v1"
COLUMNS = ("world", "seed", "arm", "budget", "noise_std", "status", "spent", "tape_sha256",
           "held_out_cases", "mean_particle_mse", "normalized_mse", "fit_seconds", "validation_error",
           "fit_sha256", "law_sha256", "explanation_sha256", "error_sha256")


def write_json(path, value):
    path.write_text(json.dumps(value, sort_keys=True, indent=2, allow_nan=False) + "\n", encoding="utf-8")


def check_options(result, arm):
    options = result["options"]
    window, weak = ARMS[arm]
    expected = dict(radialPowers=[-2, -1.5, -1, -.5, 0, .5, 1], softenings=[0, .1],
                    windowIntervals=window, maximumCandidates=512, relativeTolerance=.05,
                    heterogeneousSources=True, affineField=True, weakPosition=weak)
    if options != expected:
        raise ValueError("fitting options differ from the frozen comparison arm")


def fit_and_score(row, tape, executor, evaluator, runtime, output, variance):
    prefix = output / f"{row['world']}-{row['seed']}-{row['arm']}"
    window, weak = ARMS[row["arm"]]
    started = time.monotonic()
    fitted = runtime.call(dict(mode="fit", trajectories=[observations(record["response"]) for record in tape],
                               windowIntervals=window, weakPosition=weak))
    row["fit_seconds"] = time.monotonic() - started
    check_options(fitted, row["arm"])
    write_json(prefix.with_suffix(".fit.json"), fitted)
    row["fit_sha256"] = sha256(prefix.with_suffix(".fit.json"))
    if fitted.get("status") == "abstained":
        return dict(row, status="abstained")
    model = ParticleModel(json.dumps(fitted, allow_nan=False, sort_keys=True), runtime, row["world"] != "circle")
    source = model.source()
    prefix.with_suffix(".py").write_text(source, encoding="utf-8")
    prefix.with_suffix(".txt").write_text(model.explanation() + "\n", encoding="utf-8")
    row.update(law_sha256=sha256(prefix.with_suffix(".py")), explanation_sha256=sha256(prefix.with_suffix(".txt")),
               validation_error=fitted["fit"]["validationError"])
    # The only evaluator access happens after this arm's executable law is frozen.
    scored = evaluator(executor).evaluate(source, verbose=False)
    row["held_out_cases"] = len(scored["per_case"])
    error = scored["mean_pos_error"]
    normalized = error / variance
    if not math.isfinite(error) or not math.isfinite(normalized):
        return dict(row, status="nonfinite-evaluation")
    return dict(row, status="scored", mean_particle_mse=error, normalized_mse=normalized)


def audit(output):
    output = Path(output)
    path = output / "manifest.json"
    if sha256(path) != (output / "manifest.sha256").read_text(encoding="utf-8").strip():
        raise ValueError("comparison manifest changed")
    manifest = json.loads(path.read_text(encoding="utf-8"))
    protocol = manifest["protocol"]
    if manifest["schema"] != SCHEMA or protocol["worlds"] != list(WORLDS) or protocol["seeds"] != list(SEEDS) \
            or protocol["arms"] != list(ARMS) or protocol["budget"] != BUDGET \
            or protocol["acquisition"] != "uniform" or protocol["explanation_scored"] is not False \
            or protocol["noise_fraction"] != .05 or protocol["trajectory_threshold"] != .1:
        raise ValueError("comparison protocol differs from declared matrix")
    expected = set(product(WORLDS, SEEDS, ARMS))
    with (output / "scores.tsv").open(encoding="utf-8") as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    indexed, shared = {}, {}
    for row in rows:
        key = (row["world"], int(row["seed"]), row["arm"])
        if key not in expected or key in indexed or int(row["budget"]) != BUDGET:
            raise ValueError("unexpected, duplicate or wrong-budget result")
        indexed[key] = row
        pair = key[:2]
        tape_path = output / f"{key[0]}-{key[1]}-uniform.json"
        tape = json.loads(tape_path.read_text(encoding="utf-8"))
        tape_hash = sha256(tape_path)
        if row["tape_sha256"] != tape_hash or not len(tape) <= int(row["spent"]) <= BUDGET:
            raise ValueError("changed tape or incorrect acquisition count")
        if pair in shared and shared[pair] != tape_hash:
            raise ValueError("arms used different acquisition tapes")
        shared[pair] = tape_hash
        variance = protocol["world_variances"][row["world"]]
        if not math.isfinite(variance) or variance <= 0:
            raise ValueError("invalid public world variance")
        noise = round(.05 * round(math.sqrt(variance), 6), 6)
        if float(row["noise_std"]) != noise:
            raise ValueError("noise differs from public rule")
        prefix = output / f"{key[0]}-{key[1]}-{key[2]}"
        for field, suffix in (("fit_sha256", ".fit.json"), ("law_sha256", ".py"),
                              ("explanation_sha256", ".txt"), ("error_sha256", ".error.txt")):
            if row[field] and sha256(prefix.with_suffix(suffix)) != row[field]:
                raise ValueError("changed result artifact")
        status = row["status"]
        if status in ("scored", "nonfinite-evaluation", "abstained"):
            if len(tape) != BUDGET or int(row["spent"]) != BUDGET or not row["fit_sha256"]:
                raise ValueError("fit lacks complete observations or metadata")
            fitted = json.loads(prefix.with_suffix(".fit.json").read_text(encoding="utf-8"))
            check_options(fitted, key[2])
            if status == "abstained" and fitted.get("status") != "abstained":
                raise ValueError("abstention disagrees with fitting metadata")
            if status != "abstained" and fitted.get("status") != "fitted":
                raise ValueError("evaluated row does not contain a fitted model")
            if status != "abstained" and (not row["law_sha256"] or not row["explanation_sha256"]
                                           or int(row["held_out_cases"]) < 1):
                raise ValueError("scored fit lacks executable law or evaluation cases")
        elif status in ("failed-acquisition", "failed-fit-or-evaluation"):
            if not row["error_sha256"]:
                raise ValueError("failure lacks diagnostic")
        else:
            raise ValueError("unknown comparison result status")
        if status == "scored":
            mse, normalized = float(row["mean_particle_mse"]), float(row["normalized_mse"])
            if not all(math.isfinite(v) and v >= 0 for v in (mse, normalized)) \
                    or not math.isclose(normalized, mse / variance, rel_tol=1e-12, abs_tol=1e-15):
                raise ValueError("invalid or incorrectly normalized score")
        elif row["mean_particle_mse"] or row["normalized_mse"]:
            raise ValueError("unscored row contains a numeric outcome")
    if set(indexed) != expected:
        raise ValueError("incomplete declared comparison matrix")
    summary = dict(expected_rows=len(expected), metric="trajectory-only; not official pass@k", arms={}, paired={})
    for arm in ARMS:
        selected = [row for key, row in indexed.items() if key[2] == arm]
        summary["arms"][arm] = dict(denominator=len(selected), statuses=dict(Counter(row["status"] for row in selected)),
                                    below_trajectory_threshold=sum(row["status"] == "scored" and float(row["normalized_mse"]) < .1
                                                                   for row in selected))
    for baseline in ("velocity_w2", "velocity_w8"):
        count = Counter()
        for world, seed in product(WORLDS, SEEDS):
            left, right = indexed[world, seed, "weak_position_w8"], indexed[world, seed, baseline]
            if left["status"] != "scored" or right["status"] != "scored":
                count["not_both_finite"] += 1
            else:
                a, b = float(left["normalized_mse"]), float(right["normalized_mse"])
                count["weak_lower" if a < b else "baseline_lower" if b < a else "equal"] += 1
                if a < .1 <= b: count["gained_threshold"] += 1
                if b < .1 <= a: count["lost_threshold"] += 1
        summary["paired"][baseline] = dict(count)
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--upstream", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    upstream = args.upstream.resolve()
    git = ["git", "-C", str(upstream)]
    revision = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
    if revision != UPSTREAM or subprocess.check_output(git + ["status", "--porcelain", "--untracked-files=no"]):
        parser.error("original simulator/scorer must match the pinned unchanged commit")
    sys.path[:0] = [str(upstream / "ScienceAgent"), str(upstream / "PhysicsSchool")]
    from scienceagent.evaluator import CircleEvaluator, EtherEvaluator, HubbleEvaluator
    from scienceagent.worlds import get_world
    evaluators = dict(circle=CircleEvaluator, ether=EtherEvaluator, hubble=HubbleEvaluator)
    variances = runpy.run_path(str(upstream / "scripts/run_benchmark.py"))["_WORLD_VARS"]
    output = args.output
    output.mkdir(parents=True, exist_ok=True)
    if any(output.iterdir()):
        parser.error("an empty evidence directory is required")
    manifest = snapshot(upstream, revision, WORLDS, SEEDS, BUDGET, variances, Path(__file__).parent)
    manifest["schema"] = SCHEMA
    manifest["protocol"].pop("policies")
    manifest["protocol"].update(arms=list(ARMS), acquisition="uniform")
    write_json(output / "manifest.json", manifest)
    (output / "manifest.sha256").write_text(sha256(output / "manifest.json") + "\n", encoding="utf-8")
    runtime = Runtime.configured()
    with (output / "scores.tsv").open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=COLUMNS, delimiter="\t", lineterminator="\n")
        writer.writeheader()
        for world, seed in product(WORLDS, SEEDS):
            noise = round(.05 * round(math.sqrt(variances[world]), 6), 6)
            tape_path = output / f"{world}-{seed}-uniform.json"
            write_json(tape_path, [])
            acquisition_failure = None
            purchases = [0]
            try:
                executor = get_world(world, engine="nbody", noise_std=noise, noise_seed=seed)["executor"]
                def sample(requests):
                    purchases[0] += len(requests)
                    return executor.run(requests)
                collect_uniform(sample, seed, BUDGET, world != "circle", observer=lambda tape: write_json(tape_path, tape))
            except MemoryError:
                raise
            except Exception:
                acquisition_failure = traceback.format_exc()
            tape = json.loads(tape_path.read_text(encoding="utf-8"))
            for arm in ARMS:
                row = dict(world=world, seed=seed, arm=arm, budget=BUDGET, noise_std=noise,
                           spent=purchases[0], tape_sha256=sha256(tape_path))
                prefix = output / f"{world}-{seed}-{arm}"
                if acquisition_failure is not None:
                    prefix.with_suffix(".error.txt").write_text(acquisition_failure, encoding="utf-8")
                    row.update(status="failed-acquisition", error_sha256=sha256(prefix.with_suffix(".error.txt")))
                else:
                    try:
                        row = fit_and_score(row, tape, executor, evaluators[world], runtime, output, variances[world])
                    except MemoryError:
                        raise
                    except Exception:
                        prefix.with_suffix(".error.txt").write_text(traceback.format_exc(), encoding="utf-8")
                        row.update(status="failed-fit-or-evaluation", error_sha256=sha256(prefix.with_suffix(".error.txt")))
                writer.writerow(row)
                stream.flush()
                print(world, seed, arm, row["status"], row.get("normalized_mse", ""), flush=True)
    if runtime_evidence() != manifest["learner"]["particle_java_runtime"]:
        raise ValueError("Java runtime changed during comparison")
    write_json(output / "runtime-confirmation.json", dict(unchanged_after_all_trials=True))
    write_json(output / "summary.json", audit(output))


if __name__ == "__main__":
    main()
