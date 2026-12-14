"""Run the installer source guard up to a deliberately stopped Maven boundary.

These are source-compatibility controls, not a build or mathematical validation.
The qualification copies and hashes the actual CLI source alongside this test.
"""

import os
from pathlib import Path
import shutil
import subprocess

import pytest


ROOT = Path(__file__).resolve().parents[2]
INSTALLER = ROOT / "research/srbench/algorithms/regelsuche/install.sh"
CLI = Path("regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java")
UNSUPPORTED = "The selected SDK lacks SRBench profiles, refit stability checks or regularized models."


@pytest.fixture
def install_attempt(tmp_path):
    source = tmp_path / "source"
    cli = source / CLI
    cli.parent.mkdir(parents=True)
    record = tmp_path / "maven-arguments.txt"
    maven = tmp_path / "stop-at-maven"
    maven.write_text('#!/usr/bin/env bash\nprintf "%s\\n" "$@" > "$INSTALL_TEST_RECORD"\nexit 73\n')
    maven.chmod(0o755)
    env = dict(os.environ, REGELSUCHE_SOURCE=str(source), REGELSUCHE_REVISION="",
               CONDA_PREFIX=str(tmp_path / "prefix"), VIRTUAL_ENV="",
               REGELSUCHE_MAVEN=str(maven), REGELSUCHE_MAVEN_REPO="",
               REGELSUCHE_OFFLINE="1", INSTALL_TEST_RECORD=str(record))

    def run(text, copied_adapter=False):
        cli.write_text(text, encoding="utf-8")
        installer = INSTALLER
        if copied_adapter:
            installer = tmp_path / "copied-cava-adapter/install.sh"
            installer.parent.mkdir()
            shutil.copyfile(INSTALLER, installer)
        result = subprocess.run(["bash", str(installer)], env=env, capture_output=True,
                                text=True, timeout=30)
        return result, record

    return run


@pytest.mark.parametrize("copied_adapter", [False, True])
def test_current_cli_reaches_build_without_obsolete_direct_validation_calls(install_attempt, copied_adapter):
    result, record = install_attempt((ROOT / CLI).read_text(encoding="utf-8"), copied_adapter)
    assert result.returncode == 73, result.stderr
    assert UNSUPPORTED not in result.stderr
    arguments = record.read_text().splitlines()
    assert arguments[:8] == [
        "-B", "-ntp", "-o", "-pl", "regelsuche-discovery-sdk", "-am", "-DskipTests=true",
        "-DincludeScope=runtime",
    ]
    assert arguments[8].startswith("-DoutputDirectory=")
    assert arguments[9:] == [
        "package", "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies",
    ]


@pytest.mark.parametrize("before,after", [
    ("case CV_STABLE -> RepeatedEquationValidation.Mode.STABLE;",
     "case CV_STABLE -> RepeatedEquationValidation.Mode.LINEAR;"),
    ("case CV_REGULARIZED -> RepeatedEquationValidation.Mode.REGULARIZED;",
     "case CV_REGULARIZED -> RepeatedEquationValidation.Mode.STABLE;"),
    ("RegelsucheDiscovery.validateConfiguredEquations(", "RegelsucheDiscovery.unavailableValidation("),
    ('"--profile"', '"--unavailable-profile"'),
    ('"--selection"', '"--unavailable-selection"'),
    ("CV_SYMBOLIC", "UNAVAILABLE_SYMBOLIC"),
    ("CV_STABLE", "UNAVAILABLE_STABLE"),
    ("CV_REGULARIZED", "UNAVAILABLE_REGULARIZED"),
    ("CV_MODEL_", "UNAVAILABLE_MODEL_"),
])
def test_missing_surface_or_validation_route_stops_before_build(install_attempt, before, after):
    text = (ROOT / CLI).read_text(encoding="utf-8")
    assert before in text, "The negative fixture must change the actual source"
    # Unused mode names cannot substitute for correct selection-to-mode routes.
    changed = text.replace(before, after) + (
        "\n// Unused: RepeatedEquationValidation.Mode.STABLE, RepeatedEquationValidation.Mode.REGULARIZED\n")
    result, record = install_attempt(changed)
    assert result.returncode == 2, result.stderr
    assert UNSUPPORTED in result.stderr
    assert not record.exists(), "An unsupported source must not start Maven"
