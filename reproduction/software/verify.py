#!/usr/bin/env python3
"""Run the released examples and retain an explicitly project-local receipt."""

import argparse
import hashlib
import json
import os
import platform
import subprocess
import tempfile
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

REQUIRED_INPUTS = (
    "pom.xml",
    "verify.py",
    "src/main/java/example/HelloRule.java",
    "src/main/java/example/CheckedPairReduction.java",
    "src/main/java/example/EquationDiscovery.java",
    "src/main/resources/META-INF/services/de.regelsuche.plugin.RegelsuchePlugin",
)


def input_snapshot(root):
    paths = [root / "pom.xml", root / "verify.py", *sorted((root / "src").rglob("*"))]
    return {str(path.relative_to(root)): path.read_bytes() for path in paths if path.is_file()}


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
    inputs = input_snapshot(root)
    hashes = {name: hashlib.sha256(content).hexdigest() for name, content in inputs.items()}
    missing_inputs = [name for name in REQUIRED_INPUTS if name not in inputs]
    executable = str(Path(args.maven).expanduser().resolve()) if os.sep in args.maven else args.maven
    command = [executable, "--batch-mode", "--no-transfer-progress"]
    if args.offline:
        command.append("--offline")
    command.append("verify")
    started = now.isoformat()
    namespace = {"m": "http://maven.apache.org/POM/4.0.0"}
    release = None
    artifacts = []
    unavailable_artifacts = []
    tool_versions = "unavailable"
    try:
        if missing_inputs:
            raise ValueError("Missing required inputs: " + ", ".join(missing_inputs))
        release = ElementTree.fromstring(inputs["pom.xml"]).findtext(
            "m:properties/m:regelsuche.version", namespaces=namespace)
        # Compile exactly the captured input bytes in a fresh directory. In
        # particular, old target/classes and their timestamps cannot authorize a
        # new receipt. Attempt history stays outside this disposable build.
        with tempfile.TemporaryDirectory(prefix="regelsuche-software-build-") as temporary:
            build = Path(temporary)
            for name, content in inputs.items():
                path = build / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(content)
            versions = subprocess.run([executable, "--version"], cwd=build, text=True,
                                      stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
            tool_versions = versions.stdout
            completed = subprocess.run(command, cwd=build, text=True,
                                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
            log = completed.stdout
            exit_code = completed.returncode
            classpath = build / "target/runtime-classpath.txt"
            if exit_code == 0 and classpath.is_file():
                for item in classpath.read_text(encoding="utf-8").strip().split(os.pathsep):
                    path = Path(item)
                    if path.is_file():
                        artifacts.append({"file": path.name,
                                          "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                                          "bytes": path.stat().st_size})
                    else:
                        unavailable_artifacts.append(path.name)
    except (OSError, ValueError, ElementTree.ParseError) as error:
        log = f"{type(error).__name__}: {error}\n"
        exit_code = 127
    # Keep execution failures and missing output visible; markers alone cannot pass.
    missing = [line for line in REQUIRED if line not in log.splitlines()]
    unchanged = input_snapshot(root) == inputs
    passed = (exit_code == 0 and not missing and not missing_inputs and unchanged
              and bool(artifacts) and not unavailable_artifacts)
    receipt = {
        "schema": "regelsuche-software-examples/v2",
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
        "missing_required_inputs": missing_inputs,
        "build_isolation": "fresh temporary directory containing captured inputs only",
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
