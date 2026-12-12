#!/usr/bin/env python3
"""Verify the immutable preview artifact manifest and checksum sidecars."""

import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET


def main() -> None:
    root = Path(__file__).resolve().parent
    manifest = json.loads((root / "artifact-manifest.json").read_text())
    repository = root.parents[1] / "maven"
    version = manifest["previewVersion"]
    expected = set()
    ns = {"m": "http://maven.apache.org/POM/4.0.0"}
    for artifact in manifest["artifacts"]:
        path = repository / artifact["path"]
        data = path.read_bytes()
        if len(data) != artifact["size"]:
            raise ValueError(f"Size mismatch: {path}")
        for algorithm in ("sha1", "sha256"):
            actual = hashlib.new(algorithm, data).hexdigest()
            sidecar = Path(str(path) + "." + algorithm)
            if sidecar.read_text().strip() != actual:
                raise ValueError(f"Checksum mismatch: {sidecar}")
            if algorithm == "sha256" and actual != artifact[algorithm]:
                raise ValueError(f"Manifest checksum mismatch: {path}")
            expected.add(sidecar.relative_to(repository).as_posix())
        expected.add(artifact["path"])
        if path.suffix == ".pom":
            document = ET.fromstring(data)
            for dependency in document.findall(".//m:dependency", ns):
                if dependency.findtext("m:groupId", namespaces=ns) != "io.github.carstenartur":
                    continue
                dependency_version = dependency.findtext("m:version", namespaces=ns)
                if dependency_version not in (version, "${project.version}", None):
                    raise ValueError(f"Unexpected Regelsuche dependency version: {path}")
    actual_paths = {path.relative_to(repository).as_posix()
                    for path in repository.rglob("*") if path.is_file()}
    if actual_paths != expected:
        raise ValueError(f"Unexpected/missing repository files: {actual_paths ^ expected}")
    if len(manifest["artifacts"]) != manifest["fileCount"]:
        raise ValueError("Manifest file count does not match")
    print(f"Verified {manifest['fileCount']} primary files and both checksum sidecars "
          f"for {manifest['artifactCount']} Maven coordinates at {version}.")


if __name__ == "__main__":
    main()
