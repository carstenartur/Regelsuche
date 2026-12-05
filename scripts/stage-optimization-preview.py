#!/usr/bin/env python3
"""Stage the full Maven optimization SDK from a Git revision in a new repository directory."""

import argparse
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAVEN = "{http://maven.apache.org/POM/4.0.0}"


def export_source(revision, source):
    with subprocess.Popen(["git", "archive", "--format=tar", revision], cwd=ROOT,
                          stdout=subprocess.PIPE) as archive:
        subprocess.run(["tar", "-x", "-C", str(source)], stdin=archive.stdout, check=True)
        if archive.wait():
            raise ValueError(f"Cannot export revision {revision}")


def set_preview_version(source, version):
    parent = ET.parse(source / "pom.xml").getroot()
    group = parent.findtext(MAVEN + "groupId")
    original = parent.findtext(MAVEN + "version")
    if version.split("-preview.")[0] != original.removesuffix("-SNAPSHOT"):
        raise ValueError(f"Preview version must use the product line of {original}")
    for pom in source.rglob("pom.xml"):
        project = ET.parse(pom).getroot()
        owner = project.find(MAVEN + "parent")
        if pom != source / "pom.xml" and (owner is None or owner.findtext(MAVEN + "groupId") != group):
            continue
        old = f"<version>{original}</version>"
        model = pom.read_text(encoding="utf-8")
        if old not in model:
            raise ValueError(f"Expected {original} in {pom.relative_to(source)}")
        pom.write_text(model.replace(old, f"<version>{version}</version>"), encoding="utf-8")


def stage(repository, revision, version, mvn):
    repository = repository.resolve()
    repository.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as work, tempfile.TemporaryDirectory(dir=repository.parent) as staged:
        source = Path(work)
        export_source(revision, source)
        set_preview_version(source, version)
        deployment = Path(staged, "maven")
        subprocess.run([mvn, "--batch-mode", "--no-transfer-progress", "-Psdk-release",
                        "-pl", "regelsuche-optimization-sdk,regelsuche-bom", "-am", "-DskipTests",
                        "-Dmaven.install.skip=true", "-Dproject.build.outputTimestamp=2000-01-01T00:00:00Z",
                        "-DaltDeploymentRepository=preview::" + deployment.as_uri(), "deploy"],
                       cwd=source, check=True)
        # The pinned repository serves exact version paths. Omit mutable 'latest' metadata.
        for path in deployment.rglob("maven-metadata.xml*"):
            path.unlink()
        for artifact in sorted(deployment.rglob("*")):
            if artifact.suffix in (".pom", ".jar"):
                artifact.with_name(artifact.name + ".sha256").write_text(
                    hashlib.sha256(artifact.read_bytes()).hexdigest() + "\n", encoding="ascii")
        if repository.exists():
            raise FileExistsError(f"Choose a new directory for the complete staged repository: {repository}")
        deployment.rename(repository)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repository", type=Path)
    parser.add_argument("version", help="for example 0.5.5-preview.2")
    parser.add_argument("--revision", default="HEAD", help="source Git revision (default: HEAD)")
    parser.add_argument("--maven", default=shutil.which("mvn") or "mvn")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+-preview\.[0-9]+", args.version):
        parser.error("Expected a numbered preview version")
    stage(args.repository, args.revision, args.version, args.maven)
