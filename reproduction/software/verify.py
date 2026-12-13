#!/usr/bin/env python3
"""Run the released examples and retain an explicitly project-local receipt."""

import argparse
import hashlib
import json
import os
import platform
import subprocess
from datetime import datetime, timezone
from pathlib import Path
from xml.etree import ElementTree


REQUIRED = (
    "rule=hello-add-zero",
    "replay=VERIFIED",
    "negative=REJECTED",
    "proof=AUTHOR_SUPPLIED_IDENTITY",
    "pair=VERIFIED_ONE_PASS_54",
    "pair-counterexample=REJECTED",
    "pair-direct-comparisons=364",
    "pair-large-integers=EXACT",
    "equation=FOUND",
    "features=3",
    "rows=160",
    "unseen-points=VERIFIED_3",
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--maven", default="mvn", help="Maven executable or wrapper path")
    parser.add_argument("--offline", action="store_true", help="Use already resolved artifacts")
    args = parser.parse_args()
    root = Path(__file__).resolve().parent
    output = root / "target"
    output.mkdir(exist_ok=True)
    now = datetime.now(timezone.utc)
    attempt = output / "software-reproduction-runs" / now.strftime("%Y%m%dT%H%M%S.%fZ")
    attempt.mkdir(parents=True, exist_ok=False)
    inputs = [root / "pom.xml", Path(__file__).resolve(), *sorted((root / "src").rglob("*"))]
    hashes = {str(path.relative_to(root)): hashlib.sha256(path.read_bytes()).hexdigest()
              for path in inputs if path.is_file()}
    command = [args.maven, "--batch-mode", "--no-transfer-progress"]
    if args.offline:
        command.append("--offline")
    command.append("verify")
    started = now.isoformat()
    namespace = {"m": "http://maven.apache.org/POM/4.0.0"}
    release = ElementTree.parse(root / "pom.xml").findtext("m:properties/m:regelsuche.version", namespaces=namespace)
    try:
        versions = subprocess.run([args.maven, "--version"], cwd=root, text=True,
                                  stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
        completed = subprocess.run(command, cwd=root, text=True,
                                   stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
        log = completed.stdout
        exit_code = completed.returncode
        tool_versions = versions.stdout
    except OSError as error:
        log = f"{type(error).__name__}: {error}\n"
        exit_code = 127
        tool_versions = "unavailable"
    # Keep execution failures and missing output visible; markers alone cannot pass.
    missing = [line for line in REQUIRED if line not in log.splitlines()]
    unchanged = all((root / name).is_file()
                    and hashlib.sha256((root / name).read_bytes()).hexdigest() == digest
                    for name, digest in hashes.items())
    classpath = output / "runtime-classpath.txt"
    artifacts = []
    unavailable_artifacts = []
    if exit_code == 0 and classpath.is_file():
        for item in classpath.read_text(encoding="utf-8").strip().split(os.pathsep):
            path = Path(item)
            if path.is_file():
                artifacts.append({"file": path.name,
                                  "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                                  "bytes": path.stat().st_size})
            else:
                unavailable_artifacts.append(path.name)
    passed = exit_code == 0 and not missing and unchanged and bool(artifacts) and not unavailable_artifacts
    receipt = {
        "schema": "regelsuche-software-examples/v1",
        "status": "PASSED" if passed else "FAILED",
        "scope": "released API examples and their embedded assertions",
        "release": release,
        "independent_external_replication": False,
        "scientific_competition_qualification": False,
        "started_utc": started,
        "finished_utc": datetime.now(timezone.utc).isoformat(),
        "host": {"system": platform.system(), "architecture": platform.machine()},
        "command": command,
        "offline": args.offline,
        "tools": tool_versions,
        "input_sha256": hashes,
        "inputs_unchanged_during_execution": unchanged,
        "runtime_artifacts": artifacts,
        "unavailable_runtime_artifacts": unavailable_artifacts,
        "maven_exit_code": exit_code,
        "missing_expected_lines": missing,
        "log_sha256": hashlib.sha256(log.encode("utf-8")).hexdigest(),
    }
    serialized = json.dumps(receipt, indent=2, sort_keys=True) + "\n"
    (attempt / "software-reproduction.log").write_text(log, encoding="utf-8")
    (attempt / "software-reproduction-receipt.json").write_text(serialized, encoding="utf-8")
    # Convenience copies identify the latest attempt; the per-attempt files remain.
    (output / "software-reproduction.log").write_text(log, encoding="utf-8")
    receipt_path = output / "software-reproduction-receipt.json"
    receipt_path.write_text(serialized, encoding="utf-8")
    print(log, end="")
    print(f"receipt={receipt_path}")
    return 0 if passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
