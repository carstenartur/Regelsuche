#!/usr/bin/env python3
"""Generate a standalone Java 25 Regelsuche discovery-domain starter."""

from __future__ import annotations

import argparse
import json
import re
import shutil
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

SOURCE_RELATIVE = Path("examples/external-consumers/geometric-sequence-domain-java25")
POM_NAMESPACE = "http://maven.apache.org/POM/4.0.0"
MAVEN_VERSION_RANGE = "[3.9.9,4)"
PACKAGE_SEGMENT = re.compile(r"[a-z][a-z0-9_]*\Z")
SLUG = re.compile(r"[a-z][a-z0-9-]*\Z")
JAVA_KEYWORDS = {
    "abstract", "assert", "boolean", "break", "byte", "case", "catch",
    "char", "class", "const", "continue", "default", "do", "double",
    "else", "enum", "extends", "final", "finally", "float", "for",
    "goto", "if", "implements", "import", "instanceof", "int",
    "interface", "long", "native", "new", "package", "private",
    "protected", "public", "return", "short", "static", "strictfp",
    "super", "switch", "synchronized", "this", "throw", "throws",
    "transient", "try", "void", "volatile", "while", "_",
    "true", "false", "null",
}


def fail(message: str) -> None:
    raise SystemExit(f"starter generation failed: {message}")


def validate_package(value: str) -> str:
    parts = value.split(".")
    if not parts or any(
        not PACKAGE_SEGMENT.fullmatch(part) or part in JAVA_KEYWORDS
        for part in parts
    ):
        fail(f"--package must contain lowercase Java identifier segments, got {value!r}")
    return value


def validate_slug(value: str, option: str) -> str:
    if not SLUG.fullmatch(value):
        fail(f"{option} must start with a lowercase letter and contain only "
             f"lowercase letters, digits and hyphens, got {value!r}")
    return value


def overlaps(left: Path, right: Path) -> bool:
    return left == right or left in right.parents or right in left.parents


def replace_text(path: Path, replacements: tuple[tuple[str, str], ...]) -> None:
    """Replace original template tokens once; never reinterpret user-supplied IDs."""
    mapping = dict(replacements)
    pattern = re.compile("|".join(
        re.escape(token) for token in sorted(mapping, key=len, reverse=True)
    ))
    value = pattern.sub(lambda match: mapping[match.group(0)],
                        path.read_text(encoding="utf-8"))
    path.write_text(value, encoding="utf-8")


def maven_template(path: Path) -> ET.Element:
    data = path.read_bytes()
    if b"<!DOCTYPE" in data:
        fail("starter Maven POM must not declare a DTD")
    try:
        model = ET.fromstring(data)
    except ET.ParseError as error:
        fail(f"starter Maven POM is invalid: {error}")
    if model.tag != f"{{{POM_NAMESPACE}}}project":
        fail("starter Maven POM must use the Maven project namespace")
    if any(next(model.iter(f"{{{POM_NAMESPACE}}}{name}"), None) is not None for name in ("parent", "modules", "systemPath")):
        fail("starter Maven POM must be an independent consumer")
    properties = model.findall(f"{{{POM_NAMESPACE}}}properties")
    if len(properties) != 1:
        fail("starter Maven POM must declare one properties section")
    for name in ("maven.compiler.release", "regelsuche.groupId", "regelsuche.version", "regelsuche.repository"):
        values = properties[0].findall(f"{{{POM_NAMESPACE}}}{name}")
        if len(values) != 1 or not values[0].text:
            fail(f"starter Maven POM must declare one {name}")
    if properties[0].findtext(f"{{{POM_NAMESPACE}}}maven.compiler.release") != "25":
        fail("starter Maven POM must compile for Java 25")
    if properties[0].findtext(f"{{{POM_NAMESPACE}}}regelsuche.groupId") != "io.github.carstenartur":
        fail("starter Maven POM must use the public SDK namespace")
    sdk = [dependency for dependency in model.findall(f"{{{POM_NAMESPACE}}}dependencies/{{{POM_NAMESPACE}}}dependency")
           if dependency.findtext(f"{{{POM_NAMESPACE}}}artifactId") == "regelsuche-discovery-sdk"]
    if len(sdk) != 1 or sdk[0].findtext(f"{{{POM_NAMESPACE}}}groupId") != "${regelsuche.groupId}":
        fail("starter Maven POM must consume the public discovery SDK")
    if len(properties[0].findall(f"{{{POM_NAMESPACE}}}regelsuche.snapshots.enabled")) > 1:
        fail("starter Maven POM has duplicate snapshot configuration")
    snapshots = model.findall(f"{{{POM_NAMESPACE}}}repositories/{{{POM_NAMESPACE}}}repository/"
                              f"{{{POM_NAMESPACE}}}snapshots/{{{POM_NAMESPACE}}}enabled")
    if len(snapshots) != 1:
        fail("starter Maven POM must declare its SDK repository snapshot policy")
    return model


def configure_maven_project(path: Path) -> None:
    model = maven_template(path)
    properties = model.find(f"{{{POM_NAMESPACE}}}properties")
    snapshot_property = f"{{{POM_NAMESPACE}}}regelsuche.snapshots.enabled"
    values = properties.findall(snapshot_property)
    if len(values) > 1:
        fail("starter Maven POM has duplicate snapshot configuration")
    value = values[0] if values else ET.SubElement(properties, snapshot_property)
    value.text = str(properties.findtext(f"{{{POM_NAMESPACE}}}regelsuche.version").endswith("-SNAPSHOT")).lower()
    snapshots = model.findall(f"{{{POM_NAMESPACE}}}repositories/{{{POM_NAMESPACE}}}repository/"
                              f"{{{POM_NAMESPACE}}}snapshots/{{{POM_NAMESPACE}}}enabled")
    if len(snapshots) != 1:
        fail("starter Maven POM must declare its SDK repository snapshot policy")
    snapshots[0].text = "${regelsuche.snapshots.enabled}"
    ET.register_namespace("", POM_NAMESPACE)
    path.write_text(ET.tostring(model, encoding="unicode") + "\n", encoding="utf-8")


def relocate_package(output: Path, source_set: str, package_name: str) -> None:
    java_root = output / "src" / source_set / "java"
    old = java_root / "example"
    target = java_root.joinpath(*package_name.split("."))
    if old == target:
        return
    # Move out first so that example.child does not rename a directory into itself.
    with tempfile.TemporaryDirectory(prefix=".starter-package-", dir=java_root) as stage:
        staged = Path(stage) / "package"
        old.rename(staged)
        target.parent.mkdir(parents=True, exist_ok=True)
        staged.rename(target)


def generate(
    repository_root: Path,
    output: Path,
    package_name: str,
    project_name: str,
    domain_id: str,
    provider_id: str,
) -> None:
    # Enforce the same contract for CLI and imported callers, before creating output.
    validate_package(package_name)
    validate_slug(project_name, "--project-name")
    validate_slug(domain_id, "--domain-id")
    validate_slug(provider_id, "--provider-id")
    repository_root = repository_root.resolve()
    source = repository_root / SOURCE_RELATIVE
    output = output.expanduser().absolute()
    if output.exists() or output.is_symlink():
        fail(f"output already exists; refusing to overwrite it: {output}")
    output = output.resolve()
    if source.is_symlink() or not source.is_dir():
        fail(f"verified starter source is missing or unsafe: {source}")
    if overlaps(source.resolve(), output):
        fail("output must not overlap the verified starter source")
    for path in source.rglob("*"):
        if path.is_symlink():
            fail(f"starter source must not contain symlinks: {path}")
    required = [source / name for name in ("pom.xml", "README.md")]
    for path in required:
        if not path.is_file():
            fail(f"starter source file is missing: {path}")
    for source_set in ("main", "test"):
        old = source / "src" / source_set / "java" / "example"
        if not old.is_dir() or not list(old.rglob("*.java")):
            fail(f"starter source package is missing or empty: {old}")
    maven_template(source / "pom.xml")

    output.parent.mkdir(parents=True, exist_ok=True)
    shutil.copytree(source, output,
                    ignore=shutil.ignore_patterns("build", ".gradle", "repository", "target", "gradle",
                                                  "gradlew", "gradlew.bat", "*.gradle", "*.gradle.kts"))
    for source_set in ("main", "test"):
        relocate_package(output, source_set, package_name)

    replacements = (
        ("example-geometric-sequence-provider", provider_id),
        ("example-geometric-sequence", domain_id),
        ("external-geometric-sequence", project_name),
        ("Regelsuche external-consumer example", "Generated Regelsuche student discovery starter"),
        ("package example;", f"package {package_name};"),
        ("example.GeometricSequenceExample", f"{package_name}.GeometricSequenceExample"),
        ("example.GeometricSequenceDomainProvider", f"{package_name}.GeometricSequenceDomainProvider"),
        ("<groupId>example</groupId>", f"<groupId>{package_name}</groupId>"),
        ("<artifactId>geometric-sequence-domain</artifactId>",
         f"<artifactId>{project_name}</artifactId>"),
        ("file://${project.basedir}/../../../repository", "file://${project.basedir}/repository"),
        ("# Geometric sequence discovery domain", f"# {project_name} — Regelsuche discovery starter"),
    )
    text_files = [output / "pom.xml", *sorted((output / "src").rglob("*.java"))]
    for path in text_files:
        replace_text(path, replacements)
    configure_maven_project(output / "pom.xml")
    (output / "README.md").write_text(
        f"# {project_name} — Regelsuche discovery starter\n\n"
        "Use JDK 25 and Maven 3.9.9 or newer in the 3.x line.\n\n"
        "```sh\nmvn --batch-mode --no-transfer-progress clean verify\n"
        f'java -cp "target/classes:target/dependency/*" {package_name}.GeometricSequenceExample\n```\n\n'
        "The POM retains the template's SDK version. For an SDK archive, point\n"
        "`-Dregelsuche.repository=file:///absolute/path/to/repository` at its extracted repository.\n"
        "To verify a different SDK version, pass `-Dregelsuche.version=<version>`;\n"
        "a development snapshot also needs `-Dregelsuche.snapshots.enabled=true`.\n"
        "On Windows use `;` between the Java classpath entries.\n\n"
        "The tests exercise confirmed and refuted candidates, exhausted budgets,\n"
        "ServiceLoader discovery, and the content-addressed evidence.\n",
        encoding="utf-8")
    service = output / ("src/main/resources/META-INF/services/"
                        "de.regelsuche.sdk.discovery.DiscoveryDomainProvider")
    service.parent.mkdir(parents=True, exist_ok=True)
    service.write_text(f"{package_name}.GeometricSequenceDomainProvider\n", encoding="utf-8")
    manifest = {
        "schema": "regelsuche.student-discovery-starter/v2",
        "template": SOURCE_RELATIVE.as_posix(),
        "projectName": project_name,
        "package": package_name,
        "domainId": domain_id,
        "providerId": provider_id,
        "javaFeature": 25,
        "buildTool": "MAVEN",
        "mavenVersionRange": MAVEN_VERSION_RANGE,
        "sdkArtifact": "io.github.carstenartur:regelsuche-discovery-sdk",
    }
    (output / "regelsuche-starter.json").write_text(
        json.dumps(manifest, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    # The original package or original ID may be an intentional user choice.
    for path in (output / "src").rglob("*.java"):
        expected = f"package {package_name};"
        if expected not in path.read_text(encoding="utf-8"):
            fail(f"generated Java source lacks {expected!r}: {path.relative_to(output)}")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository-root", type=Path, default=Path.cwd(),
                        help="Regelsuche checkout containing the verified external example")
    parser.add_argument("--output", type=Path, required=True,
                        help="new output directory; existing paths are never overwritten")
    parser.add_argument("--package", dest="package_name", default="org.example.discovery",
                        help="lowercase Java package for the generated sources")
    parser.add_argument("--project-name", default="my-regelsuche-domain",
                        help="Maven artifact ID for the generated project")
    parser.add_argument("--domain-id", default="my-discovery-domain",
                        help="stable Regelsuche discovery-domain identifier")
    parser.add_argument("--provider-id", default="my-discovery-provider",
                        help="stable ServiceLoader provider identifier")
    return parser.parse_args()


def main() -> int:
    arguments = parse_args()
    generate(arguments.repository_root, arguments.output, arguments.package_name,
             arguments.project_name, arguments.domain_id, arguments.provider_id)
    print(f"created={arguments.output.expanduser().resolve()}")
    print(f"package={arguments.package_name}")
    print(f"domainId={arguments.domain_id}")
    print(f"providerId={arguments.provider_id}")
    print(f"maven={MAVEN_VERSION_RANGE}")
    print("next=mvn --batch-mode --no-transfer-progress clean verify "
          "-Dregelsuche.repository=file:///path/to/sdk-repository -Dregelsuche.version=<version> "
          "-Dregelsuche.snapshots.enabled=true")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
