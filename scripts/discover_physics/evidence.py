"""Freeze and audit complete DiscoverPhysics trajectory comparisons (not official pass@k)."""
import argparse
from collections import Counter
import csv
from datetime import datetime, timezone
import hashlib
from importlib import metadata
from itertools import product
import json
import math
import os
from pathlib import Path
import platform
import subprocess


SCHEMA = "regelsuche-discoverphysics-evidence-v1"
POLICIES = ("active", "uniform")
STATUSES = ("scored", "unsupported-input-contract", "nonfinite-evaluation", "failed")
ARTIFACTS = (("law_sha256", ".py"), ("explanation_sha256", ".txt"),
             ("tape_sha256", ".json"), ("error_sha256", ".error.txt"))


def sha256(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def _git(root, *arguments):
    return subprocess.check_output(["git", "-C", str(root), *arguments], text=True).strip()


def _sources(root, paths):
    return {str(path.relative_to(root)): sha256(path) for path in sorted(paths) if path.is_file()}


def snapshot(upstream, revision, worlds, seeds, budget, variances, learner):
    """Capture source/runtime provenance for a declared comparison before acquisition."""
    from particle_adapter import runtime_evidence
    versions = {}
    for package in ("numpy", "scipy", "jax", "requests", "PyYAML"):
        try:
            versions[package] = metadata.version(package)
        except metadata.PackageNotFoundError:
            versions[package] = None
    scorer_paths = [upstream / p for p in _git(upstream, "ls-files").splitlines()
                    if p.endswith((".py", ".md"))]
    repository = learner.resolve().parent.parent
    scientific = repository / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific"
    java_paths = [scientific / name for name in
                  ("ParticleDynamics.java", "WeakPositionBalance.java", "CenteredLeastSquares.java")]
    java_paths.append(repository / "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java")
    manifest = {
        "schema": SCHEMA,
        "created_utc": datetime.now(timezone.utc).isoformat(),
        "protocol": {
            "worlds": list(worlds), "seeds": list(seeds), "policies": list(POLICIES),
            "budget": budget, "noise_fraction": 0.05, "trajectory_threshold": 0.1,
            "world_variances": {name: variances[name] for name in worlds},
            "explanation_scored": False,
        },
        "upstream": {"revision": revision, "sources": _sources(upstream, scorer_paths)},
        "learner": {
            "revision": _git(learner, "rev-parse", "HEAD"),
            "tracked_changes": bool(_git(learner, "status", "--porcelain", "--untracked-files=no")),
            "sources": _sources(learner, [*learner.glob("*.py"), *learner.glob("*.java"), learner / "requirements-public.txt"]),
            "particle_java_runtime": runtime_evidence(),
            "java_sources": _sources(repository, java_paths),
        },
        "environment": {
            "python": platform.python_version(), "implementation": platform.python_implementation(),
            "platform": platform.platform(), "machine": platform.machine(), "packages": versions,
            "cpu_count": os.cpu_count(),
            "cpu_affinity": sorted(os.sched_getaffinity(0)) if hasattr(os, "sched_getaffinity") else None,
            "threads": {name: os.environ.get(name) for name in
                        ("OPENBLAS_NUM_THREADS", "OMP_NUM_THREADS", "MKL_NUM_THREADS")},
        },
    }
    return manifest


def freeze(output, upstream, revision, worlds, seeds, budget, variances, learner):
    """Write the comparison protocol before acquisition; a local hash is not a trusted timestamp."""
    manifest = snapshot(upstream, revision, worlds, seeds, budget, variances, learner)
    path = output / "manifest.json"
    with path.open("x", encoding="utf-8") as stream:
        json.dump(manifest, stream, allow_nan=False, sort_keys=True, indent=2)
        stream.write("\n")
    (output / "manifest.sha256").write_text(sha256(path) + "\n", encoding="utf-8")
    return manifest


def _finite_nonnegative(value, name):
    try:
        result = float(value)
    except (TypeError, ValueError) as error:
        raise ValueError(f"missing or invalid {name}") from error
    if not math.isfinite(result) or result < 0:
        raise ValueError(f"{name} must be finite and nonnegative")
    return result


def _rows(manifest, rows, output):
    if manifest.get("schema") != SCHEMA:
        raise ValueError("unsupported evidence schema")
    protocol = manifest["protocol"]
    worlds, seeds, policies = (protocol[key] for key in ("worlds", "seeds", "policies"))
    if (not worlds or not seeds or tuple(policies) != POLICIES
            or len(set(worlds)) != len(worlds) or len(set(seeds)) != len(seeds)
            or protocol.get("explanation_scored") is not False):
        raise ValueError("invalid frozen comparison matrix")
    expected = set(product(worlds, seeds, policies))
    indexed = {}
    for row in rows:
        key = (row["world"], int(row["seed"]), row["policy"])
        if key not in expected or key in indexed:
            raise ValueError(f"unexpected or duplicate result: {key}")
        if int(row["budget"]) != protocol["budget"] or row["status"] not in STATUSES:
            raise ValueError(f"result disagrees with frozen protocol: {key}")
        noise = round(protocol["noise_fraction"] * round(math.sqrt(
            protocol["world_variances"][row["world"]]), 6), 6)
        if float(row["noise_std"]) != noise:
            raise ValueError(f"result noise disagrees with frozen protocol: {key}")
        prefix = output / f"{key[0]}-{key[1]}-{key[2]}"
        for column, suffix in ARTIFACTS:
            digest = row.get(column)
            if digest and (not prefix.with_suffix(suffix).is_file()
                           or sha256(prefix.with_suffix(suffix)) != digest):
                raise ValueError(f"missing or changed {column}: {key}")
        if row["status"] in ("scored", "nonfinite-evaluation"):
            if not all(row.get(column) for column, _ in ARTIFACTS[:3]):
                raise ValueError(f"completed fit lacks frozen artifacts: {key}")
            spent = int(row["spent"])
            if spent != protocol["budget"] or int(row["held_out_cases"]) <= 0:
                raise ValueError(f"incomplete acquired or evaluated cases: {key}")
            tape = json.loads(prefix.with_suffix(".json").read_text(encoding="utf-8"))
            if not isinstance(tape, list) or len(tape) != spent:
                raise ValueError(f"recorded acquisition count disagrees with tape: {key}")
        if row["status"] == "scored":
            raw = _finite_nonnegative(row.get("mean_particle_mse"), "mean_particle_mse")
            normalized = _finite_nonnegative(row.get("normalized_mse"), "normalized_mse")
            variance = protocol["world_variances"][row["world"]]
            if normalized != raw / variance:
                raise ValueError(f"normalization disagrees with frozen world variance: {key}")
        elif row.get("normalized_mse") not in (None, "") or row.get("mean_particle_mse") not in (None, ""):
            raise ValueError(f"unscored row contains a score: {key}")
        if row["status"] == "failed" and (not row.get("error_type") or not row.get("error_sha256")):
            raise ValueError(f"failed row lacks diagnostic evidence: {key}")
        indexed[key] = row
    if indexed.keys() != expected:
        raise ValueError(f"incomplete comparison: {len(expected - indexed.keys())} missing rows")
    return indexed


def summarize(manifest, rows, output):
    """Validate the entire declared matrix before counting scores; never drop failed runs."""
    indexed = _rows(manifest, rows, output)
    protocol = manifest["protocol"]
    summary = {"metric": "trajectory-only; not official pass@k", "expected_rows": len(indexed), "policies": {}}
    for policy in POLICIES:
        selected = [row for key, row in indexed.items() if key[2] == policy]
        summary["policies"][policy] = {
            "denominator": len(selected), "statuses": dict(Counter(row["status"] for row in selected)),
            "below_trajectory_threshold": sum(row["status"] == "scored"
                and float(row["normalized_mse"]) < protocol["trajectory_threshold"] for row in selected),
        }
    paired = Counter()
    for world, seed in product(protocol["worlds"], protocol["seeds"]):
        active, uniform = (indexed[world, seed, policy] for policy in POLICIES)
        if active["status"] == uniform["status"] == "scored":
            delta = float(active["normalized_mse"]) - float(uniform["normalized_mse"])
            paired["active_lower" if delta < 0 else "uniform_lower" if delta > 0 else "equal"] += 1
        else:
            paired["not_both_finite"] += 1
    summary["paired_errors"] = dict(paired)
    return summary


def audit(output):
    manifest_path = output / "manifest.json"
    if sha256(manifest_path) != (output / "manifest.sha256").read_text(encoding="utf-8").strip():
        raise ValueError("frozen manifest changed")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    with (output / "scores.tsv").open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    return summarize(manifest, rows, output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="directory containing manifest, scores and frozen artifacts")
    args = parser.parse_args()
    try:
        summary = audit(args.output)
    except (ValueError, KeyError, OSError) as error:
        parser.exit(1, f"evidence rejected: {error}\n")
    print(json.dumps(summary, allow_nan=False, sort_keys=True, indent=2))


if __name__ == "__main__":
    main()
