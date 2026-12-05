#!/usr/bin/env python3
"""Stage the dependency-free Java 25 measurement library for testing across repositories."""
import argparse
import hashlib
import re
import shutil
import subprocess
import tempfile
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZIP_STORED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
ARTIFACT = "regelsuche-measurement-core"
GROUP = "io.github.carstenartur"


def pom(version):
    project = ET.Element("project", xmlns="http://maven.apache.org/POM/4.0.0")
    for key, value in (("modelVersion", "4.0.0"), ("groupId", GROUP), ("artifactId", ARTIFACT),
                       ("version", version), ("name", "Regelsuche Measurement Core"),
                       ("url", "https://github.com/carstenartur/Regelsuche")):
        ET.SubElement(project, key).text = value
    license_element = ET.SubElement(ET.SubElement(project, "licenses"), "license")
    ET.SubElement(license_element, "name").text = "MIT License"
    ET.SubElement(license_element, "url").text = "https://opensource.org/license/mit"
    ET.SubElement(ET.SubElement(project, "properties"), "maven.compiler.release").text = "25"
    ET.indent(project)
    return ET.tostring(project, encoding="utf-8", xml_declaration=True) + b"\n"


def archive(path, files, entries):
    with ZipFile(path, "w", compression=ZIP_STORED) as jar:
        for name, data in sorted({**files, **entries}.items()):
            header = ZipInfo(name, date_time=(2000, 1, 1, 0, 0, 0))
            header.create_system = 3
            header.external_attr = 0o100644 << 16
            jar.writestr(header, data)


def stage(repository, version, javac):
    source = ROOT / ARTIFACT / "src/main/java"
    sources = sorted(source.rglob("*.java"))
    metadata = f"META-INF/maven/{GROUP}/{ARTIFACT}/"
    model = pom(version)
    entries = {"META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\n\r\n",
               "META-INF/LICENSE": (ROOT / "LICENSE").read_bytes(),
               metadata + "pom.xml": model,
               metadata + "pom.properties": f"groupId={GROUP}\nartifactId={ARTIFACT}\nversion={version}\n".encode()}
    destination = repository.joinpath(*GROUP.split("."), ARTIFACT, version)
    destination.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=destination.parent) as tmp:
        build = Path(tmp)
        classes = build / "classes"
        classes.mkdir()
        subprocess.run([javac, "--release", "25", "-encoding", "UTF-8", "-g", "-parameters", "-Xlint:all",
                        "-Werror", "-d", str(classes), *(str(p) for p in sources)], check=True)
        output = build / "package"
        output.mkdir()
        stem = ARTIFACT + "-" + version
        (output / (stem + ".pom")).write_bytes(model)
        archive(output / (stem + ".jar"),
                {p.relative_to(classes).as_posix(): p.read_bytes() for p in classes.rglob("*.class")}, entries)
        archive(output / (stem + "-sources.jar"),
                {p.relative_to(source).as_posix(): p.read_bytes() for p in sources}, entries)
        for p in list(output.iterdir()):
            data = p.read_bytes()
            for name in ("sha1", "sha256"):
                (output / (p.name + "." + name)).write_text(hashlib.new(name, data).hexdigest() + "\n", encoding="ascii")
        if destination.exists():
            expected = {p.name: p.read_bytes() for p in output.iterdir()}
            actual = {p.name: p.read_bytes() for p in destination.iterdir()}
            if actual != expected:
                raise SystemExit("Version already exists with different contents; choose another preview version.")
        else:
            output.rename(destination)
    print(destination)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repository", type=Path)
    parser.add_argument("version", help="for example 0.5.5-preview.1")
    parser.add_argument("--javac", default=shutil.which("javac") or "javac")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+-preview\.[0-9]+", args.version):
        parser.error("expected a numbered preview version")
    stage(args.repository, args.version, args.javac)
