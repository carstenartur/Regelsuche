#!/usr/bin/env python3
"""Maven v5 lifecycle, retaining all historical schema and receipt controls."""

import argparse
import copy
import importlib.util
import json
from pathlib import Path
import shutil
import tempfile

from independent_reproduction_environment import ARTIFACT_V5, environment_contract, repository_descriptor
from maven_reproduction_source import registration, verify_directory, verify_registration


def load_legacy(root: Path):
    spec = importlib.util.spec_from_file_location("legacy_reproduction_controls", root / "scripts/verify-independent-reproduction-lifecycle.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def verify_source_controls(root: Path, receipt: Path, revision: str) -> None:
    original = registration(receipt)
    verify_directory(root, original, revision)
    for label, change in (
        ("revision", lambda value: value.update(revision="0" * 40)),
        ("omitted member", lambda value: value["members"].pop()),
        ("changed blob", lambda value: value["members"][0].update(blob="0" * 40)),
        ("changed executable mode", lambda value: value["members"][0].update(mode=0o120000)),
        ("traversal", lambda value: value["members"][0].update(path="../outside")),
    ):
        changed = copy.deepcopy(original)
        change(changed)
        try:
            verify_registration(changed)
        except (ValueError, KeyError):
            continue
        raise ValueError(f"source registration negative passed: {label}")
    try:
        verify_directory(root, original, "0" * 40)
    except ValueError:
        pass
    else:
        raise ValueError("mismatched producing revision passed")
    source = root / "reproduction/README.md"
    data = source.read_bytes()
    try:
        source.write_bytes(data + b"\ndirty-Maven-source-control\n")
        try:
            verify_directory(root, original, revision)
        except ValueError:
            pass
        else:
            raise ValueError("changed source bytes passed source-tree verification")
    finally:
        source.write_bytes(data)
    verify_directory(root, original, revision)


def main() -> None:
    parser = argparse.ArgumentParser()
    for name in ("repository-root", "artifact-a", "artifact-b", "archive-a", "archive-b", "source-registration", "report-directory"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--source-revision", required=True)
    args = parser.parse_args()
    root = args.repository_root.resolve()
    legacy = load_legacy(root)
    descriptor = repository_descriptor(root, ARTIFACT_V5)
    contract = environment_contract(ARTIFACT_V5)
    for field, checksum in (("dockerfile", "containerDefinitionSha256"), ("artifactSchemaSource", "artifactSchemaSha256"),
                            ("receiptSchemaSource", "receiptSchemaSha256")):
        legacy.require(legacy.sha256_file(root / contract[field]) == descriptor[checksum], "Maven environment bytes differ")
    legacy.verify_launcher_environment(root)
    legacy.require_identical_trees(args.artifact_a, args.artifact_b)
    legacy.require(args.archive_a.read_bytes() == args.archive_b.read_bytes(), "Maven artifact archive bytes differ")
    for archive in (args.archive_a, args.archive_b):
        legacy.require_safe_archive(archive)
    manifests = []
    for artifact in (args.artifact_a, args.artifact_b):
        legacy.run([__import__("sys").executable, str(root / "scripts/verify-independent-reproduction.py"),
                    "verify-artifact", "--root", str(artifact)], cwd=root)
        manifest = legacy.load_unique(artifact / "artifact-manifest.json")
        legacy.require(manifest["schema"] == ARTIFACT_V5 and manifest["source"]["revision"] == args.source_revision,
                       "Maven artifact has a different schema or source revision")
        legacy.require(manifest["artifactStatus"] == "DEVELOPMENT_READY_FOR_INDEPENDENT_EXECUTION"
                       and manifest["externalAttestationStatus"] == "NOT_COLLECTED", "claim boundary changed")
        manifests.append(manifest)
    legacy.require(manifests[0] == manifests[1], "Maven manifests differ")
    reports = args.report_directory.resolve()
    if reports.exists():
        shutil.rmtree(reports)
    reports.mkdir(parents=True)
    with tempfile.TemporaryDirectory(prefix="maven-reproduction-controls-") as temporary:
        temporary = Path(temporary)
        # Historic identities and wrong-version controls are unchanged. No
        # historical Gradle product build is started by any of these controls.
        legacy.verify_receipt_version_dispatch(root, temporary)
        legacy.verify_source_environment_dispatch(root, temporary)
        verify_source_controls(root, args.source_registration, args.source_revision)
        legacy.verify_packaged_launcher(root, args.archive_a, manifests[0], temporary)
        legacy.verify_marker_negatives(root, args.artifact_a, temporary)
        legacy.verify_environment_negatives(root, args.artifact_a, temporary)
        hashes = legacy.verify_receipt_semantics(root, args.artifact_a, reports, temporary)
    legacy.write_reports(reports, args.source_revision, legacy.sha256_file(args.archive_a), hashes)
    summary = json.loads((reports / "lifecycle-verification.json").read_text())
    summary.update(artifactSchema=ARTIFACT_V5, buildSystem="MAVEN", sourceRegistration="VERIFIED_GIT_COMMIT_AND_TREE")
    (reports / "lifecycle-verification.json").write_text(json.dumps(summary, indent=2, sort_keys=True) + "\n")
    print("Maven independent reproduction lifecycle: VERIFIED")


if __name__ == "__main__":
    main()
