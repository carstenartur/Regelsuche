"""Exercise cleanup boundaries; subprocess stubs are not Java qualification."""

from contextlib import redirect_stderr, redirect_stdout
import importlib.util
import io
import json
import os
from pathlib import Path
import re
import subprocess
import shutil
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

SCRIPT = Path(__file__).with_name("verify-student-java-sdk-consumer.py")
spec = importlib.util.spec_from_file_location("student_consumer_verifier", SCRIPT)
verifier = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verifier)


class StopBeforeBuild(Exception):
    """Stop after cleanup without invoking a compiler or downloading artifacts."""


class StudentDiscoveryConsumerTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.base = Path(self.temporary.name).resolve()
        self.outside = self.base / "outside"
        self.write(self.outside / "keep.txt", "outside must survive")
        self.workspace("default")

    @staticmethod
    def write(path, content):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def workspace(self, name):
        self.root = self.base / name / "checkout"
        self.repository = self.root / "build/student-sdk-repository"
        self.source = self.root / "examples/external-consumers/geometric-sequence-domain-java25"
        self.output = self.root / verifier.OUTPUT_RELATIVE
        self.write(self.repository / "keep.txt", "published artifacts")
        self.write(self.source / "keep.txt", "maintained consumer")
        for name in ("hello-rule-java25", "finite-difference-domain-java25", "solver-adapter-java25", "number-theory-plan-java25",
                     "java-optimization-java25", "extension-runtime-java25"):
            if name == "number-theory-plan-java25":
                shutil.copytree(SCRIPT.parent.parent / "examples/external-consumers" / name,
                                self.root / "examples/external-consumers" / name)
            else:
                self.write(self.root / "examples/external-consumers" / name / "keep.txt", "maintained consumer")
        self.write(self.root / verifier.GENERATOR_RELATIVE, "# fixture generator\n")
        self.write(self.root / "product-version.properties", "version=0.4.0-SNAPSHOT\n")

    def argv(self, repository=None):
        return [str(SCRIPT), "--repository-root", str(self.root),
                "--published-repository", str(repository or self.repository),
                "--maven", "mvn-must-not-be-invoked"]

    def symlink(self, link, target):
        link.parent.mkdir(parents=True, exist_ok=True)
        try:
            link.symlink_to(target, target_is_directory=True)
        except (OSError, NotImplementedError):
            self.skipTest("symbolic links are unavailable")

    def assert_inputs_survive(self):
        self.assertEqual("outside must survive", (self.outside / "keep.txt").read_text())
        self.assertEqual("published artifacts", (self.repository / "keep.txt").read_text())
        self.assertEqual("maintained consumer", (self.source / "keep.txt").read_text())

    def test_artifact_inventory_resolves_the_public_sdk_namespace(self):
        version = "0.5.3"
        base = self.repository / "io/github/carstenartur"
        for module in verifier.SDK_MODULES:
            directory = base / module / version
            self.write(directory / f"{module}-{version}.jar", "binary")
            self.write(directory / f"{module}-{version}.pom", "model")
            if module in verifier.SOURCE_DOC_MODULES:
                self.write(directory / f"{module}-{version}-sources.jar", "sources")
                self.write(directory / f"{module}-{version}-javadoc.jar", "documentation")
        artifacts = verifier.artifact_files(self.repository, version)
        self.assertEqual(
            base / "regelsuche-core" / version / f"regelsuche-core-{version}.jar",
            artifacts["regelsuche-core:jar"],
        )
        self.assertEqual(
            2 * len(verifier.SDK_MODULES) + 2 * len(verifier.SOURCE_DOC_MODULES),
            len(artifacts),
        )

    def test_cli_rejects_caller_output_before_cleanup(self):
        self.write(self.output / "stale.txt", "not yet removable")
        for extra in (["--output", str(self.outside)], [f"--output={self.outside}"]):
            with self.subTest(extra=extra):
                result = subprocess.run([sys.executable, *self.argv(), *extra],
                                        capture_output=True, text=True, check=False,
                                        timeout=10)
                self.assertEqual(2, result.returncode, result.stderr)
                self.assertIn("unrecognized arguments: --output", result.stderr)
                self.assertEqual("not yet removable", (self.output / "stale.txt").read_text())
                self.assert_inputs_survive()

    def test_retired_gradle_option_is_rejected_before_cleanup(self):
        self.write(self.output / "stale.txt", "not yet removable")
        result = subprocess.run([sys.executable, *self.argv(), "--gradle", "must-not-be-invoked"],
                                capture_output=True, text=True, check=False, timeout=10)
        self.assertEqual(2, result.returncode, result.stderr)
        self.assertIn("unrecognized arguments: --gradle", result.stderr)
        self.assertEqual("not yet removable", (self.output / "stale.txt").read_text())
        self.assert_inputs_survive()

    def test_incomplete_or_extra_maven_inventory_fails_before_cleanup(self):
        self.write(self.output / "stale.txt", "not yet removable")
        complete = verifier.MAVEN_PROGRESSIVE_CONSUMERS
        missing = dict(complete)
        missing.pop("hello-rule-java25")
        extra = {**complete, "unregistered-java25": complete["hello-rule-java25"]}
        for inventory in (missing, extra):
            with self.subTest(inventory=sorted(inventory)), \
                    patch.object(sys, "argv", self.argv()), \
                    patch.object(verifier, "MAVEN_PROGRESSIVE_CONSUMERS", inventory), \
                    patch.object(verifier.shutil, "rmtree") as cleanup, \
                    patch.object(verifier, "execute_maven_starter") as build, \
                    self.assertRaisesRegex(RuntimeError, "Maven consumer inventory differs"):
                verifier.main()
            cleanup.assert_not_called()
            build.assert_not_called()
            self.assertEqual("not yet removable", (self.output / "stale.txt").read_text())
            self.assert_inputs_survive()

    def test_output_and_ancestor_symlinks_are_rejected_before_cleanup(self):
        for relative in ("build", "build/reports", "build/reports/student-java-sdk"):
            for dangling in (False, True):
                with self.subTest(relative=relative, dangling=dangling):
                    root = self.base / f"links-{relative.replace('/', '-')}-{dangling}"
                    target = self.base / "missing" if dangling else self.outside
                    link = root / relative
                    self.symlink(link, target)
                    with patch.object(sys, "argv", [str(SCRIPT), "--repository-root", str(root),
                            "--published-repository", str(self.repository)]), \
                            patch.object(verifier.shutil, "rmtree") as cleanup, \
                            self.assertRaisesRegex(RuntimeError, "must not traverse symlinks"):
                        verifier.main()
                    cleanup.assert_not_called()
                    self.assertTrue(link.is_symlink())
                    self.assertEqual(not dangling, target.exists())
                    self.assert_inputs_survive()

    def test_published_repository_overlap_is_rejected_before_cleanup(self):
        for relation in ("same", "child", "parent"):
            with self.subTest(relation=relation):
                self.workspace(relation)
                self.write(self.output / "stale.txt", "not yet removable")
                repository = {"same": self.output, "child": self.output / "repository",
                              "parent": self.output.parent}[relation]
                repository.mkdir(parents=True, exist_ok=True)
                with patch.object(sys, "argv", self.argv(repository)), \
                        patch.object(verifier.shutil, "rmtree") as cleanup, \
                        self.assertRaisesRegex(RuntimeError, "must be disjoint"):
                    verifier.main()
                cleanup.assert_not_called()
                self.assertEqual("not yet removable", (self.output / "stale.txt").read_text())
                self.assert_inputs_survive()

    def test_cleanup_removes_only_the_fixed_checkout_output(self):
        self.write(self.output / "stale.txt", "removable report")
        with patch.object(sys, "argv", self.argv()), \
                patch.object(verifier.shutil, "rmtree", wraps=verifier.shutil.rmtree) as cleanup, \
                patch.object(verifier, "artifact_files", side_effect=StopBeforeBuild), \
                self.assertRaises(StopBeforeBuild):
            verifier.main()
        cleanup.assert_called_once_with(self.output)
        self.assertTrue(self.output.is_dir())
        self.assertFalse((self.output / "stale.txt").exists())
        self.assert_inputs_survive()

    def test_cleanup_does_not_follow_symlinks_inside_owned_output(self):
        self.symlink(self.output / "linked", self.outside)
        with patch.object(sys, "argv", self.argv()), \
                patch.object(verifier, "artifact_files", side_effect=StopBeforeBuild), \
                self.assertRaises(StopBeforeBuild):
            verifier.main()
        self.assertEqual([], list(self.output.iterdir()))
        self.assert_inputs_survive()

    def test_internal_generator_uses_fixed_child_and_separate_caches(self):
        # This verifies orchestration, not the result of a real Java build.
        with patch.object(sys, "argv", self.argv()), \
                patch.object(verifier, "artifact_files", return_value={}), \
                patch.object(verifier, "execute_maven_starter",
                             side_effect=self.consumer_results()) as generated, \
                patch.object(verifier, "verify_generated_project_shape", return_value={}), \
                patch.object(verifier, "run", side_effect=[
                    "generated", "java.specification.version = 25\n"]) as commands, \
                redirect_stdout(io.StringIO()):
            self.assertEqual(0, verifier.main())
        command = commands.call_args_list[0].args[0]
        self.assertEqual([sys.executable, str(self.root / verifier.GENERATOR_RELATIVE)], command[:2])
        self.assertEqual(str(self.output / "generated-starter"), command[command.index("--output") + 1])
        self.assertEqual(self.root, commands.call_args_list[0].args[1])
        self.assertEqual(8, generated.call_count)
        first_call, second_call, hello_call, finite_call, solver_call, number_theory_call, optimization_call, extension_call = [
            call.args for call in generated.call_args_list]
        self.assertEqual("example", generated.call_args_list[0].kwargs["package"])
        self.assertNotIn("package", generated.call_args_list[1].kwargs)
        caches = [call.args[4] for call in generated.call_args_list]
        self.assertEqual(8, len(set(caches)))
        self.assertEqual(self.output / "external-maven-local-repository", first_call[4])
        self.assertEqual(self.output / "generated-maven-local-repository", second_call[4])
        self.assertEqual("mvn-must-not-be-invoked", first_call[0])
        self.assertEqual("mvn-must-not-be-invoked", second_call[0])
        self.assertEqual(self.repository, second_call[2])
        self.assertEqual(self.output / "hello-rule-java25", hello_call[1])
        self.assertEqual(self.output / "hello-rule-java25-maven-local-repository", hello_call[4])
        self.assertEqual("mvn-must-not-be-invoked", hello_call[0])
        self.assertEqual("example.HelloRule", generated.call_args_list[2].kwargs["main_class"])
        self.assertEqual(verifier.HELLO_RULE_TESTS, generated.call_args_list[2].kwargs["required_tests"])
        self.assertEqual(verifier.HELLO_RULE_RUNTIME_MODULES, generated.call_args_list[2].kwargs["expected_modules"])
        self.assertEqual(self.consumer_results()[2][0],
                         (self.output / "hello-rule-java25.log").read_text())
        self.assertEqual(self.output / "finite-difference-domain-java25", finite_call[1])
        self.assertEqual(self.output / "finite-difference-domain-java25-maven-local-repository", finite_call[4])
        self.assertEqual("mvn-must-not-be-invoked", finite_call[0])
        self.assertEqual("example.FiniteDifferenceDomain", generated.call_args_list[3].kwargs["main_class"])
        self.assertEqual(verifier.FINITE_DIFFERENCE_TESTS, generated.call_args_list[3].kwargs["required_tests"])
        self.assertEqual(self.consumer_results()[3][0],
                         (self.output / "finite-difference-domain-java25.log").read_text())
        self.assertEqual(self.output / "solver-adapter-java25", solver_call[1])
        self.assertEqual(self.output / "solver-adapter-java25-maven-local-repository", solver_call[4])
        self.assertEqual("mvn-must-not-be-invoked", solver_call[0])
        self.assertEqual("example.FactorProposalDomain", generated.call_args_list[4].kwargs["main_class"])
        self.assertEqual({("example.FactorProposalDomainTest", "verifiesAConcreteFactor"),
                          ("example.FactorProposalDomainTest", "noCounterexampleDoesNotAuthorizeWrongSolverOutput")},
                         generated.call_args_list[4].kwargs["required_tests"])
        self.assertEqual(verifier.DISCOVERY_RUNTIME_MODULES, generated.call_args_list[4].kwargs["expected_modules"])
        self.assertEqual(self.consumer_results()[4][0],
                         (self.output / "solver-adapter-java25.log").read_text())
        self.assertEqual(self.output / "number-theory-plan-java25", number_theory_call[1])
        self.assertEqual(self.output / "number-theory-plan-java25-maven-local-repository", number_theory_call[4])
        number_theory = generated.call_args_list[5].kwargs
        self.assertEqual("org.primachsenraum.regelsuche.BoundedWitnessPlanExample", number_theory["main_class"])
        self.assertEqual({("org.primachsenraum.regelsuche.BoundedMillerRabinPlanProviderTest", name) for name in (
            "findsAndExhaustivelyCertifiesBasesTwoAndThree", "independentlyRechecksThePublishedFinitePlan",
            "acceptsAPrimeThatEqualsOneOfTheConfiguredBases", "exposesBudgetExhaustionWithoutACertificate",
            "providerLoadsThroughTheExternalSpi")}, number_theory["required_tests"])
        self.assertEqual(verifier.DISCOVERY_RUNTIME_MODULES, number_theory["expected_modules"])
        self.assertEqual(self.consumer_results()[5][0],
                         (self.output / "number-theory-plan-java25.log").read_text())
        self.assertEqual(self.output / "java-optimization-java25", optimization_call[1])
        self.assertEqual(self.output / "java-optimization-java25-maven-local-repository", optimization_call[4])
        self.assertEqual("mvn-must-not-be-invoked", optimization_call[0])
        self.assertEqual("example.JavaOptimization", generated.call_args_list[-2].kwargs["main_class"])
        self.assertEqual({("example.JavaOptimizationTest", "replaysOriginalOptimizationExamples")},
                         generated.call_args_list[-2].kwargs["required_tests"])
        self.assertEqual({"regelsuche-core", "regelsuche-egraph", "regelsuche-search", "regelsuche-validation",
                          "regelsuche-measurement-core", "regelsuche-math-algorithms", "regelsuche-optimization-sdk"},
                         generated.call_args_list[-2].kwargs["expected_modules"])
        self.assertEqual(self.consumer_results()[6][0],
                         (self.output / "java-optimization-java25.log").read_text())
        report = json.loads((self.output / "consumer-report.json").read_text())
        self.assertEqual("success", report["result"])
        self.assertEqual("MAVEN", report["generatedBuildTool"])
        self.assertEqual("MAVEN", report["externalConsumerBuildTool"])
        self.assertEqual("regelsuche.student-java-sdk-consumer-verification/v3", report["schema"])
        derived = verifier.current_sdk_consumer_files(self.root / "examples/external-consumers/number-theory-plan-java25", "0.4.0-SNAPSHOT")
        for name, data in derived.items():
            self.assertEqual(data, (self.output / "number-theory-plan-java25" / name).read_bytes())
        self.assertEqual(json.loads(derived["SDK-ADAPTATION.json"]),
                         report["consumerBuildAdaptations"]["number-theory-plan-java25"])

        self.assertEqual({
            "hello-rule-java25": "success",
            "finite-difference-domain-java25": "success",
            "solver-adapter-java25": "success",
            "number-theory-plan-java25": "success",
            "extension-runtime-java25": "success",
            "java-optimization-java25": "success",
        }, report["progressiveConsumers"])
        self.assertEqual({name: "MAVEN" for name in report["progressiveConsumers"]}, report["progressiveConsumerBuildTools"])
        self.assertEqual(self.output / "extension-runtime-java25", extension_call[1])
        self.assertEqual(self.output / "extension-runtime-java25-maven-local-repository", extension_call[4])
        self.assertEqual("mvn-must-not-be-invoked", extension_call[0])
        self.assertEqual("example.Main", generated.call_args_list[-1].kwargs["main_class"])
        self.assertEqual({("example.ExtensionRuntimeConsumerTest",
                           "classpathPluginContributesTypedExtensionWithStableReloadIdentity")},
                         generated.call_args_list[-1].kwargs["required_tests"])
        self.assertEqual({"regelsuche-core", "regelsuche-extension-api", "regelsuche-extension-runtime"},
                         generated.call_args_list[-1].kwargs["expected_modules"])
        self.assertEqual("maintained consumer",
                         (extension_call[1] / "keep.txt").read_text())
        self.assertEqual(self.consumer_results()[-1][0],
                         (self.output / "extension-runtime-java25.log").read_text())
        self.assert_inputs_survive()

    def test_external_maven_seed_is_explicit_and_shared_only_as_dependency_source(self):
        cache = self.base / "external cache"
        self.write(cache / "org/junit/junit-bom/6.1.3/junit-bom-6.1.3.pom", "cached external POM")
        arguments = [*self.argv(), "--publication-mode", "MAVEN_STAGED_JAVA_ARCHIVE",
                     "--external-maven-cache", str(cache)]
        with patch.object(sys, "argv", arguments), \
                patch.object(verifier, "artifact_files", return_value={}), \
                patch.object(verifier, "execute_maven_starter",
                             side_effect=self.consumer_results()) as generated, \
                patch.object(verifier, "verify_generated_project_shape", return_value={}), \
                patch.object(verifier, "run", side_effect=["generated", "java.specification.version = 25\n"]), \
                redirect_stdout(io.StringIO()):
            self.assertEqual(0, verifier.main())
        self.assertFalse((self.output / "external-dependencies.init.gradle").exists())
        homes = {call.args[4] for call in generated.call_args_list}
        self.assertEqual(8, len(homes))
        self.assertEqual(8, generated.call_count)
        for call in generated.call_args_list:
            self.assertEqual(cache, call.kwargs["external_cache"])
        report = json.loads((self.output / "consumer-report.json").read_text())
        self.assertEqual("FILTERED_MAVEN_STAGE", report["externalDependencySource"])

    def test_external_seed_with_project_artifacts_is_rejected_before_cleanup(self):
        cache = self.base / "contaminated"
        self.write(cache / "io/github/carstenartur/regelsuche-core/old.jar", "stale")
        self.write(self.output / "stale.txt", "not yet removable")
        arguments = [*self.argv(), "--publication-mode", "MAVEN_STAGED_JAVA_ARCHIVE",
                     "--external-maven-cache", str(cache)]
        with patch.object(sys, "argv", arguments), \
                patch.object(verifier.shutil, "rmtree") as cleanup, \
                self.assertRaisesRegex(RuntimeError, "contains project artifacts"):
            verifier.main()
        cleanup.assert_not_called()
        self.assert_inputs_survive()

    @staticmethod
    def consumer_results():
        # Independent expected outputs of all eight consumers; no Java work is simulated
        # as evidence. This list only lets the real orchestration code reach each check.
        return [
            ("provider=example-geometric-sequence-provider outcome=CONFIRMED multiplier=2",
             "external dependencies", []),
            (f"provider={verifier.GENERATED_PROVIDER} outcome=CONFIRMED multiplier=2",
             "generated dependencies", []),
            ("rule=hello-add-zero\nbefore=x + 0\nafter=x\nreplay=VERIFIED\nnegative=REJECTED\n"
             "proof=AUTHOR_SUPPLIED_IDENTITY", "plugin dependencies", []),
            ("outcome=CONFIRMED sdk.provider.artifactSha256", "domain dependencies", []),
            ("outcome=CONFIRMED outcome=REFUTED sdk.provider.artifactSha256", "solver dependencies", []),
            ("provider=primachsenraum-number-theory-provider bases=[2, 3] 2047 falsePrimes=0 falseCompositeDecisions=0",
             "number theory dependencies", []),
            ("optimization=VERIFIED checked=ORIGINAL_OVERFLOW_DETECTED pair=VERIFIED_ONE_PASS_54",
             "optimizer dependencies", []),
            ("extension=hello origin=greeting-plugin catalog=sha256:" + "a" * 64,
             "extension dependencies", []),
        ]

    def assert_extension_rejected(self, result, message):
        results = self.consumer_results()
        results[-1] = result
        # A stale successful campaign must not survive a failed re-qualification.
        self.write(self.output / "consumer-report.json", '{"result":"success"}')
        with patch.object(sys, "argv", self.argv()), \
                patch.object(verifier, "artifact_files", return_value={}), \
                patch.object(verifier, "execute_maven_starter", side_effect=results), \
                patch.object(verifier, "verify_generated_project_shape", return_value={}), \
                patch.object(verifier, "run", return_value="generated"), \
                redirect_stdout(io.StringIO()), \
                self.assertRaisesRegex(RuntimeError, message):
            verifier.main()
        self.assertFalse((self.output / "consumer-report.json").exists())
        self.assertFalse((self.output / "consumer-report.md").exists())
        self.assert_inputs_survive()

    def test_incomplete_extension_output_prevents_success_report(self):
        execution, dependencies, rejected = self.consumer_results()[-1]
        for marker in ("extension=hello", "origin=greeting-plugin", "catalog=sha256:"):
            with self.subTest(missing=marker):
                self.assert_extension_rejected(
                    (execution.replace(marker, ""), dependencies, rejected),
                    "extension-runtime-java25 output is incomplete")

    def test_extension_runtime_dependency_failure_prevents_success_report(self):
        execution, _, _ = self.consumer_results()[-1]
        self.assert_extension_rejected(
            (execution, "spring-context", ["spring-context"]),
            "extension-runtime-java25 has forbidden runtime dependencies")


class GeneratedMavenContractTest(unittest.TestCase):
    """Negative controls for the real Maven consumer's report and artifact checks."""

    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.consumer = self.root / "generated"
        self.repository = self.root / "repository"
        self.version = "0.5.6-SNAPSHOT"
        self.dependencies = self.consumer / "target/dependency"
        self.dependencies.mkdir(parents=True)
        lines = ["1 org.example.generated:generated-regelsuche-domain:jar:1.0.0"]
        for index, module in enumerate(sorted(verifier.DISCOVERY_RUNTIME_MODULES), 2):
            name = f"{module}-{self.version}.jar"
            artifact = self.repository / "io/github/carstenartur" / module / self.version / name
            artifact.parent.mkdir(parents=True)
            artifact.write_bytes(module.encode())
            (self.dependencies / name).write_bytes(module.encode())
            lines.append(f"{index} io.github.carstenartur:{module}:jar:{self.version}:compile")
        self.graph = self.consumer / "target/runtime-dependencies.tgf"
        self.graph.write_text("\n".join([*lines, "#", ""]))

    def test_runtime_requires_the_exact_sdk_closure_and_packaged_bytes(self):
        self.assertEqual(self.graph.read_text(),
                         verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version))
        original = self.graph.read_text()
        self.graph.write_text("\n".join(original.splitlines()[:1] + original.splitlines()[2:]))
        with self.assertRaisesRegex(RuntimeError, "unexpected.*modules"):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version)
        self.graph.write_text(original)
        next(self.dependencies.glob('*.jar')).write_bytes(b'altered')
        with self.assertRaisesRegex(RuntimeError, "packaged SDK bytes"):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version)

    def test_runtime_rejects_untracked_jars_and_test_only_dependencies(self):
        extra = self.dependencies / 'hidden.jar'
        extra.write_bytes(b'not in graph')
        with self.assertRaisesRegex(RuntimeError, "copied runtime differs"):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version)
        extra.unlink()
        self.graph.write_text(self.graph.read_text().replace(':compile', ':test', 1))
        with self.assertRaisesRegex(RuntimeError, "runtime scope"):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version)

    def test_all_actual_template_tests_must_execute_without_skip_or_duplicate(self):
        reports = self.consumer / 'target/surefire-reports'
        reports.mkdir()
        source = SCRIPT.parent.parent / 'examples/external-consumers/geometric-sequence-domain-java25/src/test/java/example'
        suite = ET.Element('testsuite')
        for java in sorted(source.glob('*Test.java')):
            for method in re.findall(r'@Test\s+void\s+(\w+)\(', java.read_text()):
                ET.SubElement(suite, 'testcase', classname=f'{verifier.GENERATED_PACKAGE}.{java.stem}', name=method)
        report = reports / 'TEST-starter.xml'
        ET.ElementTree(suite).write(report)
        verifier.verify_generated_maven_tests(self.consumer)
        first = suite[0]
        ET.SubElement(first, 'skipped')
        ET.ElementTree(suite).write(report)
        with self.assertRaisesRegex(RuntimeError, 'unsuccessful'):
            verifier.verify_generated_maven_tests(self.consumer)
        first.remove(first[0])
        suite.append(ET.fromstring(ET.tostring(first)))
        ET.ElementTree(suite).write(report)
        with self.assertRaisesRegex(RuntimeError, 'duplicate'):
            verifier.verify_generated_maven_tests(self.consumer)
        suite.remove(suite[-1])
        suite.remove(first)
        ET.ElementTree(suite).write(report)
        with self.assertRaisesRegex(RuntimeError, 'all nine'):
            verifier.verify_generated_maven_tests(self.consumer)

    def test_maven_execution_uses_an_isolated_cache_and_keeps_tests_enabled(self):
        cache = self.root / 'fresh-cache'
        external = self.root / 'external cache'
        external.mkdir()
        with patch.object(verifier, 'run', side_effect=['build', 'tree', 'program']) as commands, \
                patch.object(verifier, 'verify_generated_maven_tests') as tests, \
                patch.object(verifier, 'verify_generated_maven_runtime', return_value='graph') as runtime:
            result = verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version,
                                                   cache, external_cache=external)
        self.assertEqual(('build\nprogram', 'graph', []), result)
        tests.assert_called_once_with(self.consumer, verifier.GENERATED_PACKAGE)
        runtime.assert_called_once_with(self.consumer, self.repository, self.version, verifier.DISCOVERY_RUNTIME_MODULES)
        build, tree, program = [call.args[0] for call in commands.call_args_list]
        self.assertEqual(['clean', 'verify'], build[-2:])
        for command in (build, tree):
            self.assertIn(f'-Dmaven.repo.local={cache}', command)
            self.assertIn(f'-Dregelsuche.repository={self.repository.as_uri()}', command)
            self.assertIn('-DskipTests=false', command)
            self.assertIn('-Dmaven.test.skip=false', command)
            self.assertIn('-Dregelsuche.snapshots.enabled=true', command)
        self.assertEqual(['java', '-cp', f'target/classes{os.pathsep}target/dependency/*',
                          f'{verifier.GENERATED_PACKAGE}.GeometricSequenceExample'], program)
        settings = (self.consumer / 'verification-settings.xml').read_text()
        self.assertIn(external.as_uri(), settings)
        self.assertIn('<checksumPolicy>fail</checksumPolicy>', settings)
        ns = {'s': 'http://maven.apache.org/SETTINGS/1.2.0'}
        model = ET.fromstring(settings)
        mirrors = model.findall('s:mirrors/s:mirror', ns)
        self.assertEqual(1, len(mirrors))
        self.assertEqual('sdk-external-stage-mirror', mirrors[0].find('s:id', ns).text)
        self.assertEqual('central,external:*', mirrors[0].find('s:mirrorOf', ns).text)
        self.assertEqual(external.as_uri(), mirrors[0].find('s:url', ns).text)
        profile = model.find('s:profiles/s:profile', ns)
        self.assertEqual('sdk-external-stage', model.find('s:activeProfiles/s:activeProfile', ns).text)
        for path in ('s:repositories/s:repository', 's:pluginRepositories/s:pluginRepository'):
            repositories = profile.findall(path, ns)
            self.assertEqual(1, len(repositories))
            repository = repositories[0]
            self.assertEqual('central', repository.find('s:id', ns).text)
            self.assertEqual(external.as_uri(), repository.find('s:url', ns).text)
            self.assertEqual('fail', repository.find('s:releases/s:checksumPolicy', ns).text)
            self.assertEqual('false', repository.find('s:snapshots/s:enabled', ns).text)
        with self.assertRaisesRegex(RuntimeError, 'initially be absent'):
            verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version, cache)

    def test_maintained_discovery_uses_the_same_nine_cases_under_its_own_package(self):
        reports = self.consumer / 'target/surefire-reports'
        reports.mkdir()
        source = SCRIPT.parent.parent / 'examples/external-consumers/geometric-sequence-domain-java25/src/test/java/example'
        suite = ET.Element('testsuite')
        for java in sorted(source.glob('*Test.java')):
            for method in re.findall(r'@Test\s+void\s+(\w+)\(', java.read_text()):
                ET.SubElement(suite, 'testcase', classname=f'example.{java.stem}', name=method)
        ET.ElementTree(suite).write(reports / 'TEST-maintained.xml')
        verifier.verify_generated_maven_tests(self.consumer, "example")
        with self.assertRaisesRegex(RuntimeError, 'all nine'):
            verifier.verify_generated_maven_tests(self.consumer)

    def test_maintained_discovery_execution_uses_original_main_class(self):
        cache = self.root / 'maintained-cache'
        with patch.object(verifier, 'run', side_effect=['build', 'tree', 'program']) as commands, \
                patch.object(verifier, 'verify_generated_maven_tests') as tests, \
                patch.object(verifier, 'verify_generated_maven_runtime', return_value='graph') as runtime:
            result = verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version,
                                                   cache, package="example")
        self.assertEqual(('build\nprogram', 'graph', []), result)
        tests.assert_called_once_with(self.consumer, "example")
        runtime.assert_called_once_with(self.consumer, self.repository, self.version, verifier.DISCOVERY_RUNTIME_MODULES)
        self.assertEqual('example.GeometricSequenceExample', commands.call_args_list[-1].args[0][-1])
        ns = {'s': 'http://maven.apache.org/SETTINGS/1.2.0'}
        settings = ET.parse(self.consumer / 'verification-settings.xml').getroot()
        self.assertIsNone(settings.find('s:profiles', ns))
        self.assertIsNone(settings.find('s:mirrors', ns))

    def test_finite_difference_requires_the_original_three_cases(self):
        reports = self.consumer / 'target/surefire-reports'
        reports.mkdir()
        source = SCRIPT.parent.parent / 'examples/external-consumers/finite-difference-domain-java25/src/test/java/example'
        suite = ET.Element('testsuite')
        for java in sorted(source.glob('*Test.java')):
            for method in re.findall(r'@Test\s+void\s+(\w+)\(', java.read_text()):
                ET.SubElement(suite, 'testcase', classname=f'example.{java.stem}', name=method)
        report = reports / 'TEST-finite.xml'
        ET.ElementTree(suite).write(report)
        verifier.verify_maven_test_inventory(self.consumer, verifier.FINITE_DIFFERENCE_TESTS, 'finite')
        suite.remove(suite[-1])
        ET.ElementTree(suite).write(report)
        with self.assertRaisesRegex(RuntimeError, 'finite'):
            verifier.verify_maven_test_inventory(self.consumer, verifier.FINITE_DIFFERENCE_TESTS, 'finite')

    def test_finite_difference_execution_uses_original_main_and_exact_tests(self):
        cache = self.root / 'finite-cache'
        with patch.object(verifier, 'run', side_effect=['build', 'tree', 'program']) as commands, \
                patch.object(verifier, 'verify_maven_test_inventory') as tests, \
                patch.object(verifier, 'verify_generated_maven_runtime', return_value='graph') as runtime:
            result = verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version, cache,
                                                   main_class='example.FiniteDifferenceDomain',
                                                   required_tests=verifier.FINITE_DIFFERENCE_TESTS)
        self.assertEqual(('build\nprogram', 'graph', []), result)
        tests.assert_called_once_with(self.consumer, verifier.FINITE_DIFFERENCE_TESTS,
                                      'example.FiniteDifferenceDomain must execute its registered tests')
        runtime.assert_called_once_with(self.consumer, self.repository, self.version, verifier.DISCOVERY_RUNTIME_MODULES)
        self.assertEqual('example.FiniteDifferenceDomain', commands.call_args_list[-1].args[0][-1])
        for command in commands.call_args_list[:2]:
            self.assertIn(f'-Dmaven.repo.local={cache}', command.args[0])
        with self.assertRaisesRegex(RuntimeError, 'both a main class and an exact test inventory'):
            verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version,
                                           self.root / 'invalid', main_class='example.FiniteDifferenceDomain')

    def test_hello_rule_requires_both_original_tests(self):
        reports = self.consumer / 'target/surefire-reports'
        reports.mkdir()
        source = SCRIPT.parent.parent / 'examples/external-consumers/hello-rule-java25/src/test/java/example/HelloRuleTest.java'
        suite = ET.Element('testsuite')
        for method in re.findall(r'@Test\s+void\s+(\w+)\(', source.read_text()):
            ET.SubElement(suite, 'testcase', classname='example.HelloRuleTest', name=method)
        report = reports / 'TEST-hello.xml'
        ET.ElementTree(suite).write(report)
        verifier.verify_maven_test_inventory(self.consumer, verifier.HELLO_RULE_TESTS, 'hello')
        suite[0].set('name', 'substitutedTest')
        ET.ElementTree(suite).write(report)
        with self.assertRaisesRegex(RuntimeError, 'hello'):
            verifier.verify_maven_test_inventory(self.consumer, verifier.HELLO_RULE_TESTS, 'hello')

    def test_hello_rule_runtime_requires_its_four_modules_and_exact_bytes(self):
        expected = frozenset(('regelsuche-core', 'regelsuche-egraph', 'regelsuche-search', 'regelsuche-plugin-api'))
        self.assertEqual(expected, verifier.HELLO_RULE_RUNTIME_MODULES)
        for jar in self.dependencies.glob('*.jar'):
            jar.unlink()
        lines = ['1 example:hello-rule:jar:1.0.0']
        for index, module in enumerate(sorted(expected), 2):
            name = f'{module}-{self.version}.jar'
            packaged = self.repository / 'io/github/carstenartur' / module / self.version / name
            packaged.parent.mkdir(parents=True, exist_ok=True)
            packaged.write_bytes(module.encode())
            (self.dependencies / name).write_bytes(module.encode())
            lines.append(f'{index} io.github.carstenartur:{module}:jar:{self.version}:compile')
        self.graph.write_text('\n'.join([*lines, '#', '']))
        self.assertEqual(self.graph.read_text(),
                         verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version, expected))
        with self.assertRaisesRegex(RuntimeError, 'unexpected.*modules'):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version)
        next(self.dependencies.glob('*.jar')).write_bytes(b'altered')
        with self.assertRaisesRegex(RuntimeError, 'packaged SDK bytes'):
            verifier.verify_generated_maven_runtime(self.consumer, self.repository, self.version, expected)

    def test_hello_rule_execution_passes_its_own_main_tests_and_modules(self):
        cache = self.root / 'hello-cache'
        with patch.object(verifier, 'run', side_effect=['build', 'tree', 'program']) as commands, \
                patch.object(verifier, 'verify_maven_test_inventory') as tests, \
                patch.object(verifier, 'verify_generated_maven_runtime', return_value='graph') as runtime:
            result = verifier.execute_maven_starter('mvn', self.consumer, self.repository, self.version, cache,
                                                   main_class='example.HelloRule',
                                                   required_tests=verifier.HELLO_RULE_TESTS,
                                                   expected_modules=verifier.HELLO_RULE_RUNTIME_MODULES)
        self.assertEqual(('build\nprogram', 'graph', []), result)
        tests.assert_called_once_with(self.consumer, verifier.HELLO_RULE_TESTS,
                                      'example.HelloRule must execute its registered tests')
        runtime.assert_called_once_with(self.consumer, self.repository, self.version, verifier.HELLO_RULE_RUNTIME_MODULES)
        self.assertEqual('example.HelloRule', commands.call_args_list[-1].args[0][-1])

    def test_maintained_discovery_pom_requires_explicit_snapshot_opt_in(self):
        examples = SCRIPT.parent.parent / 'examples/external-consumers'
        ns = {'m': verifier.MAVEN_NAMESPACE}
        for name in ('hello-rule-java25', 'geometric-sequence-domain-java25', 'finite-difference-domain-java25',
                     'solver-adapter-java25', 'extension-runtime-java25', 'java-optimization-java25'):
            with self.subTest(consumer=name):
                pom = examples / name / 'pom.xml'
                self.assertTrue(pom.is_file())
                model = ET.parse(pom).getroot()
                snapshots = model.find('m:properties/m:regelsuche.snapshots.enabled', ns)
                self.assertIsNotNone(snapshots)
                self.assertEqual('false', snapshots.text)
                self.assertEqual('${regelsuche.snapshots.enabled}',
                                 model.find('m:repositories/m:repository/m:snapshots/m:enabled', ns).text)
                self.assertEqual('25', model.find('m:properties/m:maven.compiler.release', ns).text)
                self.assertIsNone(model.find('m:parent', ns))
                self.assertIsNone(model.find('m:modules', ns))


class RunLoggingTest(unittest.TestCase):
    def test_subprocess_output_is_retained_before_child_exits(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            marker = root / 'ack'

            class AcknowledgingLog(io.StringIO):
                def write(self, text):
                    if text == 'ready\n':
                        marker.touch()
                    return super().write(text)

            program = ('import pathlib, sys, time\n'
                       'print("ready", flush=True)\n'
                       'marker = pathlib.Path("ack")\n'
                       'deadline = time.monotonic() + 5\n'
                       'while not marker.exists() and time.monotonic() < deadline: time.sleep(0.01)\n'
                       'if not marker.exists(): sys.exit(7)\n'
                       'print("done", file=sys.stderr, flush=True)\n')
            log = AcknowledgingLog()
            with redirect_stderr(log):
                result = verifier.run([sys.executable, '-c', program], root)
            self.assertEqual('ready\ndone\n', result)
            self.assertTrue(marker.exists())
            self.assertTrue(log.getvalue().endswith(result))

    def test_failed_command_retains_diagnostic_without_success(self):
        with tempfile.TemporaryDirectory() as work, redirect_stderr(io.StringIO()) as log:
            with self.assertRaisesRegex(RuntimeError, r'command failed \(7\)'):
                verifier.run([sys.executable, '-c', 'print("diagnostic", flush=True); raise SystemExit(7)'], Path(work))
            self.assertTrue(log.getvalue().endswith('diagnostic\n'))


if __name__ == "__main__":
    unittest.main()
