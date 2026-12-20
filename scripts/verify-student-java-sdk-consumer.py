#!/usr/bin/env python3
"""Verify the student-facing SDK through clean external consumers."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
from pathlib import Path
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from typing import Callable, Mapping
from student_sdk_source import current_sdk_consumer_files

SDK_MODULES = (
    "regelsuche-core",
    "regelsuche-egraph",
    "regelsuche-search",
    "regelsuche-validation",
    "regelsuche-solver-ir",
    "regelsuche-discovery",
    "regelsuche-discovery-sdk",
    "regelsuche-measurement-core",
    "regelsuche-math-algorithms",
    "regelsuche-optimization-sdk",
    "regelsuche-extension-api",
    "regelsuche-extension-runtime",
)
SOURCE_DOC_MODULES = (
    "regelsuche-solver-ir",
    "regelsuche-optimization-sdk",
    "regelsuche-discovery-sdk",
    "regelsuche-extension-api",
    "regelsuche-extension-runtime",
)
FORBIDDEN_RUNTIME_MARKERS = (
    "regelsuche-app",
    "regelsuche-solver-portfolio",
    "regelsuche-persistence",
    "regelsuche-persistence-hibernate",
    "spring-boot",
    "spring-context",
    "hibernate-core",
    "jakarta.persistence",
)
OUTPUT_RELATIVE = Path("build/reports/student-java-sdk")
GENERATOR_RELATIVE = Path("scripts/create-student-discovery-domain.py")
GENERATED_PACKAGE = "org.example.generated"
GENERATED_PROJECT = "generated-regelsuche-domain"
GENERATED_DOMAIN = "generated-geometric-sequence"
GENERATED_PROVIDER = "generated-geometric-sequence-provider"
GENERATED_MAVEN_RANGE = "[3.9.9,4)"
MAVEN_NAMESPACE = "http://maven.apache.org/POM/4.0.0"
DISCOVERY_RUNTIME_MODULES = frozenset((
    "regelsuche-core", "regelsuche-egraph", "regelsuche-search", "regelsuche-validation",
    "regelsuche-discovery", "regelsuche-discovery-sdk", "regelsuche-extension-api",
    "regelsuche-measurement-core", "regelsuche-math-algorithms", "regelsuche-solver-ir",
))


HELLO_RULE_RUNTIME_MODULES = frozenset((
    "regelsuche-core", "regelsuche-egraph", "regelsuche-search", "regelsuche-plugin-api",
))
HELLO_RULE_TESTS = frozenset((
    ("example.HelloRuleTest", "loadsAndReplaysExactIdentity"),
    ("example.HelloRuleTest", "refusesDifferentRightOperand"),
))
FINITE_DIFFERENCE_TESTS = frozenset((
    ("example.FiniteDifferenceDomainTest", "findsQuadraticAndRetainsRefutedDegrees"),
    ("example.FiniteDifferenceDomainTest", "preservesInvalidSeedAndBudgetOutcomes"),
    ("example.MeasurementRateTest", "recoversRateFromIndependentChangesAndTimeIntervals"),
))

SOLVER_ADAPTER_TESTS = frozenset((
    ("example.FactorProposalDomainTest", "verifiesAConcreteFactor"),
    ("example.FactorProposalDomainTest", "noCounterexampleDoesNotAuthorizeWrongSolverOutput"),
))

EXTENSION_RUNTIME_MODULES = frozenset((
    "regelsuche-core", "regelsuche-extension-api", "regelsuche-extension-runtime",
))
EXTENSION_RUNTIME_TESTS = frozenset((
    ("example.ExtensionRuntimeConsumerTest", "classpathPluginContributesTypedExtensionWithStableReloadIdentity"),
))

OPTIMIZATION_RUNTIME_MODULES = frozenset((
    "regelsuche-core", "regelsuche-egraph", "regelsuche-search", "regelsuche-validation",
    "regelsuche-measurement-core", "regelsuche-math-algorithms", "regelsuche-optimization-sdk",
))
OPTIMIZATION_TESTS = frozenset((
    ("example.JavaOptimizationTest", "replaysOriginalOptimizationExamples"),
))

NUMBER_THEORY_TESTS = frozenset((
    ("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", "findsAndExhaustivelyCertifiesBasesTwoAndThree"),
    ("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", "independentlyRechecksThePublishedFinitePlan"),
    ("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", "acceptsAPrimeThatEqualsOneOfTheConfiguredBases"),
    ("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", "exposesBudgetExhaustionWithoutACertificate"),
    ("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", "providerLoadsThroughTheExternalSpi"),
))

# Main class, exact executed JUnit identities, and exact SDK module boundary.
MAVEN_PROGRESSIVE_CONSUMERS = {
    "hello-rule-java25": ("example.HelloRule", HELLO_RULE_TESTS, HELLO_RULE_RUNTIME_MODULES),
    "finite-difference-domain-java25": (
        "example.FiniteDifferenceDomain", FINITE_DIFFERENCE_TESTS, DISCOVERY_RUNTIME_MODULES),
    "solver-adapter-java25": (
        "example.FactorProposalDomain", SOLVER_ADAPTER_TESTS, DISCOVERY_RUNTIME_MODULES),
    "extension-runtime-java25": (
        "example.Main", EXTENSION_RUNTIME_TESTS, EXTENSION_RUNTIME_MODULES),
    "java-optimization-java25": (
        "example.JavaOptimization", OPTIMIZATION_TESTS, OPTIMIZATION_RUNTIME_MODULES),
    "number-theory-plan-java25": (
        "org.primachsenraum.regelsuche.BoundedWitnessPlanExample", NUMBER_THEORY_TESTS, DISCOVERY_RUNTIME_MODULES),
}


def run(
        command: list[str],
        cwd: Path,
        extra_environment: Mapping[str, str] | None = None,
) -> str:
    environment = {**os.environ, "LC_ALL": "C.UTF-8"}
    if extra_environment:
        environment.update(extra_environment)
    print(f"running in {cwd}: {' '.join(command)}", file=sys.stderr, flush=True)
    lines = []
    with subprocess.Popen(command, cwd=cwd, text=True, stdout=subprocess.PIPE,
                          stderr=subprocess.STDOUT, env=environment) as process:
        assert process.stdout is not None
        for line in process.stdout:
            lines.append(line)
            print(line, end="", file=sys.stderr, flush=True)
        status = process.wait()
    if status:
        raise RuntimeError(f"command failed ({status}): {' '.join(command)}")
    return "".join(lines)


def read_version(root: Path) -> str:
    entries = [
        line.strip().removeprefix("version=").strip()
        for line in (root / "product-version.properties").read_text(encoding="utf-8").splitlines()
        if line.strip().startswith("version=")
    ]
    if len(entries) != 1 or not entries[0]:
        raise RuntimeError("product-version.properties must declare one version")
    return entries[0]


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def overlaps(left: Path, right: Path) -> bool:
    return left == right or left in right.parents or right in left.parents


def checkout_owned_output(root: Path) -> Path:
    """Return the only removable output tree and reject symlink escapes."""
    output = root / OUTPUT_RELATIVE
    for candidate in (root / "build", root / "build/reports", output):
        if candidate.is_symlink():
            raise RuntimeError(
                f"checkout-owned output path must not traverse symlinks: {candidate}"
            )
    resolved = output.resolve()
    if resolved != output:
        raise RuntimeError(
            f"checkout-owned output escaped its fixed location: {resolved}"
        )
    return output


def one_artifact(
        directory: Path,
        pattern: str,
        accept: Callable[[Path], bool] = lambda path: True,
) -> Path:
    candidates = sorted(path for path in directory.glob(pattern) if accept(path))
    if len(candidates) != 1:
        raise RuntimeError(
            f"expected one {pattern} artifact in {directory}, got "
            f"{[path.name for path in candidates]}"
        )
    return candidates[0]


def artifact_files(repository: Path, version: str) -> dict[str, Path]:
    base = repository / "io/github/carstenartur"
    artifacts: dict[str, Path] = {}
    for module in SDK_MODULES:
        directory = base / module / version
        artifacts[f"{module}:jar"] = one_artifact(
            directory,
            f"{module}-*.jar",
            lambda path: not path.name.endswith(("-sources.jar", "-javadoc.jar")),
        )
        artifacts[f"{module}:pom"] = one_artifact(directory, f"{module}-*.pom")
    for module in SOURCE_DOC_MODULES:
        directory = base / module / version
        for classifier in ("sources", "javadoc"):
            artifacts[f"{module}:{classifier}"] = one_artifact(
                directory,
                f"{module}-*-{classifier}.jar",
            )
    return artifacts


def external_dependency_arguments(output: Path, cache: Path) -> list[str]:
    """Use only the explicitly filtered Maven stage, never the host Maven repository."""
    init = output / "external-dependencies.init.gradle"
    init.write_text("""gradle.beforeProject { p ->
    p.repositories.mavenLocal {
        name = 'qualifiedExternalMavenDependencies'
        url = p.uri(System.getProperty('regelsuche.externalMavenCache'))
        content {
            excludeGroup 'io.github.carstenartur'
            excludeGroup 'de.regelsuche'
        }
    }
}
""", encoding="utf-8")
    return ["--init-script", str(init), f"-Dregelsuche.externalMavenCache={cache}"]


def execute_consumer(
    gradle: str,
    consumer: Path,
    repository: Path,
    version: str,
    gradle_user_home: Path,
    *,
    external_arguments: tuple[str, ...] = (),
) -> tuple[str, str, list[str]]:
    environment = {"GRADLE_USER_HOME": str(gradle_user_home)}
    properties = [
        f"-PregelsucheRepository={repository}",
        f"-PregelsucheVersion={version}",
    ]
    execution = run(
        [
            gradle,
            "--no-daemon",
            "--refresh-dependencies",
            *external_arguments,
            "clean",
            "test",
            "run",
            *properties,
        ],
        consumer,
        environment,
    )
    dependencies = run(
        [
            gradle,
            "--no-daemon",
            *external_arguments,
            "dependencies",
            "--configuration",
            "runtimeClasspath",
            *properties,
        ],
        consumer,
        environment,
    )
    lowered = dependencies.lower()
    forbidden = [
        marker for marker in FORBIDDEN_RUNTIME_MARKERS if marker in lowered
    ]
    return execution, dependencies, forbidden


def require_output(execution: str, expected: tuple[str, ...], label: str) -> None:
    missing = [value for value in expected if value not in execution]
    if missing:
        raise RuntimeError(f"{label} output is incomplete: {missing}")
    if label == "extension-runtime-java25":
        identities = [token.removeprefix("catalog=") for token in execution.split()
                      if token.startswith("catalog=")]
        if len(identities) != 1 or re.fullmatch(r"sha256:[0-9a-f]{64}", identities[0]) is None:
            raise RuntimeError(f"{label} output has an invalid or ambiguous catalog hash")


def verify_generated_maven_runtime(consumer: Path, repository: Path, version: str,
                                   expected_modules: frozenset[str] = DISCOVERY_RUNTIME_MODULES) -> str:
    """Keep the former exact Gradle runtime boundary and bind executed SDK bytes."""
    graph = (consumer / "target/runtime-dependencies.tgf").read_text(encoding="utf-8")
    lines = graph.splitlines()
    if "#" not in lines:
        raise RuntimeError("generated starter Maven runtime graph is invalid")
    modules: set[str] = set()
    jars: set[str] = set()
    for line in lines[1:lines.index("#")]:
        coordinate = line.partition(" ")[2].split(":")
        if len(coordinate) != 5 or coordinate[2] != "jar":
            raise RuntimeError(f"unsupported generated starter runtime coordinate: {line}")
        group, artifact, _, resolved_version, scope = coordinate
        if scope not in ("compile", "runtime"):
            raise RuntimeError(f"unexpected generated starter runtime scope: {scope}")
        name = f"{artifact}-{resolved_version}.jar"
        binary = consumer / "target/dependency" / name
        if name in jars or binary.is_symlink() or not binary.is_file():
            raise RuntimeError(f"missing or duplicate generated starter runtime JAR: {name}")
        jars.add(name)
        if artifact.startswith("regelsuche-"):
            if group != "io.github.carstenartur" or resolved_version != version or artifact in modules:
                raise RuntimeError(f"generated starter resolved a different SDK namespace/version: {line}")
            modules.add(artifact)
            packaged = repository / "io/github/carstenartur" / artifact / version / name
            if packaged.is_symlink() or not packaged.is_file() or sha256(binary) != sha256(packaged):
                raise RuntimeError(f"generated starter did not execute packaged SDK bytes: {name}")
    if modules != expected_modules:
        raise RuntimeError(f"unexpected generated starter SDK runtime modules: {sorted(modules)}")
    copied = {path.name for path in (consumer / "target/dependency").glob("*.jar")}
    if copied != jars:
        raise RuntimeError("generated starter copied runtime differs from its Maven graph")
    return graph


def verify_maven_test_inventory(consumer: Path, expected: set[tuple[str, str]] | frozenset[tuple[str, str]],
                                description: str) -> None:
    cases: set[tuple[str, str]] = set()
    for report in (consumer / "target/surefire-reports").glob("TEST-*.xml"):
        tree = ET.parse(report).getroot()
        if any(next(tree.iter(name), None) is not None for name in ("failure", "error", "skipped")):
            raise RuntimeError("Maven consumer has unsuccessful Maven tests")
        for case in tree.iter("testcase"):
            identity = (case.get("classname", ""), case.get("name", ""))
            if identity in cases or not all(identity):
                raise RuntimeError("Maven consumer has duplicate or unnamed Maven tests")
            cases.add(identity)
    if cases != expected:
        raise RuntimeError(f"{description}: {sorted(cases)}")


def verify_generated_maven_tests(consumer: Path, package: str = GENERATED_PACKAGE) -> None:
    expected = {
        (f"{package}.GeometricSequenceDomainTest", name) for name in (
            "confirmsTheHeldOutMultiplierAndRetainsEarlierCounterexamples", "refutesAnIncompatibleHoldout",
            "exposesBudgetExhaustionInsteadOfReturningAPartialSuccess", "providerIsDiscoveredWithoutApplicationInternals")
    } | {
        (f"{package}.GeometricSequenceTypedInputTest", name) for name in (
            "typedAndSerializedInputsHaveIdenticalEvidence", "typedInputRetainsRefutationAndBudgetSemantics",
            "codecPreservesLegacyPayloadAndTheDocumentedDefault", "rejectsUnknownMalformedDuplicateAndTruncatedFields",
            "rejectsTrailingEmptyFields")
    }
    verify_maven_test_inventory(consumer, expected, "generated starter must execute all nine registered tests")


def execute_maven_starter(maven: str, consumer: Path, repository: Path, version: str,
                          local_repository: Path, *, external_cache: Path | None = None,
                          package: str = GENERATED_PACKAGE, main_class: str | None = None,
                          required_tests: frozenset[tuple[str, str]] | None = None,
                          expected_modules: frozenset[str] = DISCOVERY_RUNTIME_MODULES) -> tuple[str, str, list[str]]:
    if (main_class is None) != (required_tests is None):
        raise RuntimeError("an alternate Maven consumer requires both a main class and an exact test inventory")
    if required_tests is not None and not required_tests:
        raise RuntimeError("an alternate Maven consumer requires a nonempty test inventory")
    if not expected_modules:
        raise RuntimeError("Maven consumer requires a nonempty SDK runtime module inventory")
    if local_repository.exists() or local_repository.is_symlink():
        raise RuntimeError("generated starter Maven cache must initially be absent")
    local_repository.mkdir(parents=True)
    settings = consumer / "verification-settings.xml"
    empty = consumer / "verification-global-settings.xml"
    empty.write_text('<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0"/>\n', encoding="utf-8")
    if external_cache is None:
        settings.write_bytes(empty.read_bytes())
    else:
        url = external_cache.as_uri().replace("&", "&amp;")
        # Override the super-POM Central repository in the controlled staged run.
        # A separate repository ID leaves Central active, causing repeated remote
        # prefix discovery even when every dependency is available in the stage.
        policy = (f"<id>central</id><url>{url}</url>"
                  "<releases><enabled>true</enabled><checksumPolicy>fail</checksumPolicy></releases>"
                  "<snapshots><enabled>false</enabled></snapshots>")
        # A profile alone does not stop repository declarations reintroduced by
        # dependency POMs. Mirror remote repositories as well as Central (even
        # when its profile URL is already a file URI); leave the packaged SDK's
        # separate file repository untouched.
        mirror = (f"<mirrors><mirror><id>sdk-external-stage-mirror</id><url>{url}</url>"
                  "<mirrorOf>central,external:*</mirrorOf></mirror></mirrors>")
        settings.write_text('<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">'
            f'{mirror}<profiles><profile>'
            f'<id>sdk-external-stage</id><repositories><repository>{policy}</repository></repositories>'
            f'<pluginRepositories><pluginRepository>{policy}</pluginRepository></pluginRepositories>'
            '</profile></profiles><activeProfiles><activeProfile>sdk-external-stage</activeProfile>'
            '</activeProfiles></settings>\n', encoding="utf-8")
    environment = {name: "" for name in ("MAVEN_ARGS", "MAVEN_OPTS", "MAVEN_PROJECTBASEDIR",
                                           "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")}
    arguments = [maven, "--batch-mode", "--no-transfer-progress", "--settings", str(settings),
                 "--global-settings", str(empty), f"-Dmaven.repo.local={local_repository}",
                 "-DskipTests=false", "-Dmaven.test.skip=false", f"-Dregelsuche.version={version}",
                 f"-Dregelsuche.repository={repository.as_uri()}",
                 f"-Dregelsuche.snapshots.enabled={str(version.endswith('-SNAPSHOT')).lower()}"]
    build = run([*arguments, "clean", "verify"], consumer, environment)
    if required_tests is None:
        verify_generated_maven_tests(consumer, package)
    else:
        verify_maven_test_inventory(consumer, required_tests, f"{main_class} must execute its registered tests")
    run([*arguments, "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree", "-Dscope=runtime",
         "-DoutputType=tgf", "-DoutputFile=target/runtime-dependencies.tgf"], consumer, environment)
    dependencies = verify_generated_maven_runtime(consumer, repository, version, expected_modules)
    forbidden = [marker for marker in FORBIDDEN_RUNTIME_MARKERS if marker in dependencies.lower()]
    if forbidden:
        raise RuntimeError(f"generated starter has forbidden runtime dependencies: {forbidden}")
    execution = run(["java", "-cp", f"target/classes{os.pathsep}target/dependency/*",
                     main_class or f"{package}.GeometricSequenceExample"], consumer, environment)
    return build + "\n" + execution, dependencies, forbidden


def verify_generated_project_shape(starter: Path) -> dict:
    manifest_path = starter / "regelsuche-starter.json"
    if not manifest_path.is_file():
        raise RuntimeError("generated starter manifest is missing")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    expected = {
        "schema": "regelsuche.student-discovery-starter/v2",
        "projectName": GENERATED_PROJECT,
        "package": GENERATED_PACKAGE,
        "domainId": GENERATED_DOMAIN,
        "providerId": GENERATED_PROVIDER,
        "javaFeature": 25,
        "buildTool": "MAVEN",
        "mavenVersionRange": GENERATED_MAVEN_RANGE,
        "sdkArtifact": "io.github.carstenartur:regelsuche-discovery-sdk",
    }
    observed = {key: manifest.get(key) for key in expected}
    if observed != expected:
        raise RuntimeError(
            f"generated starter manifest mismatch: expected {expected}, got {observed}"
        )

    for name in ("gradlew", "gradlew.bat", "gradle", "build.gradle", "settings.gradle"):
        if (starter / name).exists() or (starter / name).is_symlink():
            raise RuntimeError(f"generated Maven starter retains a Gradle input: {name}")
    pom = starter / "pom.xml"
    if pom.is_symlink() or not pom.is_file() or b"<!DOCTYPE" in pom.read_bytes():
        raise RuntimeError("generated starter Maven POM is missing or unsafe")
    model = ET.parse(pom).getroot()
    namespace = {"m": MAVEN_NAMESPACE}
    if model.tag != f"{{{MAVEN_NAMESPACE}}}project":
        raise RuntimeError("generated starter Maven POM has an invalid namespace")
    if any(model.findall(f".//m:{name}", namespace) for name in ("parent", "modules", "systemPath")):
        raise RuntimeError("generated starter contains internal Maven build shortcuts")
    expected_fields = {"m:groupId": GENERATED_PACKAGE, "m:artifactId": GENERATED_PROJECT,
                       "m:properties/m:maven.compiler.release": "25",
                       "m:properties/m:regelsuche.groupId": "io.github.carstenartur",
                       "m:repositories/m:repository/m:snapshots/m:enabled": "${regelsuche.snapshots.enabled}"}
    for field, expected_value in expected_fields.items():
        values = model.findall(field, namespace)
        if len(values) != 1 or values[0].text != expected_value:
            raise RuntimeError(f"generated starter Maven contract differs at {field}")
    return manifest


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repository-root", type=Path, default=Path.cwd())
    parser.add_argument("--published-repository", type=Path, required=True)
    parser.add_argument("--gradle", default="gradle")
    parser.add_argument("--maven", default="mvn.cmd" if os.name == "nt" else "mvn")
    parser.add_argument("--external-maven-cache", type=Path)
    parser.add_argument("--publication-mode", choices=("CHECKOUT_OWNED_TASK_DEPENDENCIES", "MAVEN_STAGED_JAVA_ARCHIVE"),
                        default="CHECKOUT_OWNED_TASK_DEPENDENCIES")
    arguments = parser.parse_args()

    root = arguments.repository_root.resolve()
    repository = arguments.published_repository.resolve()
    output = checkout_owned_output(root)
    source = root / "examples/external-consumers/geometric-sequence-domain-java25"
    generator = root / GENERATOR_RELATIVE
    if not repository.is_dir():
        raise RuntimeError(f"SDK repository does not exist: {repository}")
    if not source.is_dir():
        raise RuntimeError(f"external consumer example is missing: {source}")
    if not generator.is_file() or generator.is_symlink():
        raise RuntimeError(f"starter generator is missing or unsafe: {generator}")
    if overlaps(repository, output):
        raise RuntimeError("published repository and rebuilt output must be disjoint")
    if overlaps(source, output):
        raise RuntimeError("external consumer source and rebuilt output must be disjoint")
    external_cache = arguments.external_maven_cache
    if external_cache is not None:
        if arguments.publication_mode != "MAVEN_STAGED_JAVA_ARCHIVE":
            raise RuntimeError("external dependency seed is only valid for Maven archive qualification")
        if external_cache.is_symlink() or not external_cache.is_dir():
            raise RuntimeError("external dependency seed must be a real directory")
        external_cache = external_cache.resolve()
        if any(overlaps(external_cache, other) for other in (root, repository, output)):
            raise RuntimeError("external dependency seed must be disjoint from checkout and SDK repository")
        if (external_cache / "io/github/carstenartur").exists():
            raise RuntimeError("external dependency seed contains project artifacts")
    if output.exists():
        shutil.rmtree(output)
    output.mkdir(parents=True)
    external_arguments = tuple(external_dependency_arguments(output, external_cache)) if external_cache else ()

    version = read_version(root)
    artifacts = artifact_files(repository, version)

    consumer = output / "external-consumer"
    shutil.copytree(source, consumer)
    execution, dependencies, forbidden = execute_maven_starter(
        arguments.maven,
        consumer,
        repository,
        version,
        output / "external-maven-local-repository",
        external_cache=external_cache,
        package="example",
    )
    require_output(
        execution,
        (
            "provider=example-geometric-sequence-provider",
            "outcome=CONFIRMED",
            "multiplier=2",
        ),
        "external consumer",
    )
    if forbidden:
        raise RuntimeError(f"forbidden runtime dependencies: {forbidden}")

    starter = output / "generated-starter"
    generator_output = run(
        [
            sys.executable,
            str(generator),
            "--repository-root",
            str(root),
            "--output",
            str(starter),
            "--package",
            GENERATED_PACKAGE,
            "--project-name",
            GENERATED_PROJECT,
            "--domain-id",
            GENERATED_DOMAIN,
            "--provider-id",
            GENERATED_PROVIDER,
        ],
        root,
    )
    generated_manifest = verify_generated_project_shape(starter)
    generated_execution, generated_dependencies, generated_forbidden = execute_maven_starter(
        arguments.maven,
        starter,
        repository,
        version,
        output / "generated-maven-local-repository",
        external_cache=external_cache,
    )
    require_output(
        generated_execution,
        (
            f"provider={GENERATED_PROVIDER}",
            "outcome=CONFIRMED",
            "multiplier=2",
        ),
        "generated starter",
    )
    if generated_forbidden:
        raise RuntimeError(
            f"generated starter has forbidden runtime dependencies: "
            f"{generated_forbidden}"
        )

    progressive = {}
    adaptations = {}
    for name, expected in (
        ("hello-rule-java25", ("rule=hello-add-zero", "before=x + 0", "after=x", "replay=VERIFIED",
                              "negative=REJECTED", "proof=AUTHOR_SUPPLIED_IDENTITY")),
        ("finite-difference-domain-java25", ("outcome=CONFIRMED", "sdk.provider.artifactSha256")),
        ("solver-adapter-java25", ("outcome=CONFIRMED", "outcome=REFUTED", "sdk.provider.artifactSha256")),
        ("number-theory-plan-java25", ("provider=primachsenraum-number-theory-provider", "bases=[2, 3]", "2047", "falsePrimes=0", "falseCompositeDecisions=0")),
        ("java-optimization-java25",
         ("optimization=VERIFIED", "checked=ORIGINAL_OVERFLOW_DETECTED", "pair=VERIFIED_ONE_PASS_54")),
        ("extension-runtime-java25", ("extension=hello", "origin=greeting-plugin", "catalog=sha256:")),
    ):
        project = output / name
        if name == "number-theory-plan-java25":
            files = current_sdk_consumer_files(root / "examples/external-consumers" / name, version)
            for relative, data in files.items():
                target = project / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
            adaptations[name] = json.loads(files["SDK-ADAPTATION.json"])
        else:
            shutil.copytree(root / "examples/external-consumers" / name, project)
        if name in MAVEN_PROGRESSIVE_CONSUMERS:
            main_class, required_tests, expected_modules = MAVEN_PROGRESSIVE_CONSUMERS[name]
            consumer_log, dependency_log, rejected = execute_maven_starter(
                arguments.maven, project, repository, version, output / (name + "-maven-local-repository"),
                external_cache=external_cache, main_class=main_class,
                required_tests=required_tests, expected_modules=expected_modules)
        else:
            consumer_log, dependency_log, rejected = execute_consumer(
                arguments.gradle, project, repository, version, output / (name + "-gradle-cache"),
                external_arguments=external_arguments)
        require_output(consumer_log, expected, name)
        if rejected:
            raise RuntimeError(f"{name} has forbidden runtime dependencies: {rejected}")
        (output / (name + ".log")).write_text(consumer_log, encoding="utf-8")
        (output / (name + "-dependencies.log")).write_text(dependency_log, encoding="utf-8")
        progressive[name] = "success"

    java_feature = int(
        run(["java", "-XshowSettings:properties", "-version"], root)
        .split("java.specification.version = ", 1)[1]
        .splitlines()[0]
        .strip()
    )
    if java_feature != 25:
        raise RuntimeError(f"consumer verification requires Java 25, got {java_feature}")

    ledger = {
        name: {
            "path": "repository/" + path.relative_to(repository).as_posix(),
            "bytes": path.stat().st_size,
            "sha256": sha256(path),
        }
        for name, path in sorted(artifacts.items())
    }
    report = {
        "schema": "regelsuche.student-java-sdk-consumer-verification/v3",
        "sdkVersion": version,
        "publicationMode": arguments.publication_mode,
        "dependencyCacheMode": "ISOLATED_EMPTY_BUILD_CACHE_PER_CONSUMER",
        "externalDependencySource": "FILTERED_MAVEN_STAGE" if external_cache else "DECLARED_REPOSITORIES",
        "javaFeature": java_feature,
        "externalConsumer": "geometric-sequence-domain-java25",
        "externalConsumerBuildTool": "MAVEN",
        "provider": "example-geometric-sequence-provider",
        "confirmedCandidate": "multiplier=2",
        "requiredOutcomes": ["CONFIRMED", "REFUTED", "BUDGET_EXHAUSTED"],
        "generatedStarter": generated_manifest,
        "progressiveConsumers": progressive,
        "progressiveConsumerBuildTools": {
            name: "MAVEN" if name in MAVEN_PROGRESSIVE_CONSUMERS else "GRADLE"
            for name in progressive
        },
        "consumerBuildAdaptations": adaptations,
        "generatedBuildTool": "MAVEN",
        "forbiddenRuntimeDependenciesObserved": sorted(
            set(forbidden + generated_forbidden)
        ),
        "artifacts": ledger,
        "result": "success",
    }
    (output / "consumer-report.json").write_text(
        json.dumps(report, indent=2, sort_keys=True) + "\n",
        encoding="utf-8",
    )
    publication_description = {
        "CHECKOUT_OWNED_TASK_DEPENDENCIES": "checkout-owned Gradle task dependencies",
        "MAVEN_STAGED_JAVA_ARCHIVE": "Maven artifacts extracted from the Java-assembled Student SDK ZIP",
    }[arguments.publication_mode]
    markdown = (
        "# Student Java SDK consumer verification\n\n"
        f"- SDK version: `{version}`\n"
        f"- Publication: {publication_description}\n"
        "- Dependency caches: isolated and initially empty per consumer\n"
        f"- External dependency source: {report['externalDependencySource']}\n"
        "- Java: `25`\n"
        "- External consumer: `geometric-sequence-domain-java25` (Maven)\n"
        "- Hello-rule consumer: `hello-rule-java25` (Maven)\n"
        "- Finite-difference consumer: `finite-difference-domain-java25` (Maven)\n"
        "- Solver-adapter consumer: `solver-adapter-java25` (Maven)\n"
        "- Primachsenraum: Maven with five original tests and a verified upstream snapshot; generated build hashes in `number-theory-plan-java25/SDK-ADAPTATION.json`.\n"
        "- ServiceLoader provider: `example-geometric-sequence-provider`\n"
        "- Confirmed candidate: `multiplier=2`\n"
        "- Negative paths: `REFUTED`, `BUDGET_EXHAUSTED`\n"
        "- Generic extension runtime consumer: `extension-runtime-java25` (Maven)\n"
        "- Java optimization consumer: `java-optimization-java25` (Maven)\n"
        f"- Generated project: `{GENERATED_PROJECT}`\n"
        f"- Generated package: `{GENERATED_PACKAGE}`\n"
        f"- Generated provider: `{GENERATED_PROVIDER}`\n"
        f"- Generated Maven version range: `{GENERATED_MAVEN_RANGE}`\n"
        "- Generated project built through its Maven POM without modification: `yes`\n"
        "- App/Spring/Hibernate/Persistence dependencies: none observed\n"
        "- Result: `success`\n"
    )
    (output / "consumer-report.md").write_text(markdown, encoding="utf-8")
    (output / "consumer.log").write_text(execution, encoding="utf-8")
    (output / "dependencies.log").write_text(dependencies, encoding="utf-8")
    (output / "generator.log").write_text(generator_output, encoding="utf-8")
    (output / "generated-starter.log").write_text(
        generated_execution,
        encoding="utf-8",
    )
    (output / "generated-dependencies.log").write_text(
        generated_dependencies,
        encoding="utf-8",
    )
    print(markdown)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
