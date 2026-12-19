"""Filesystem regression tests; the separate consumer gate runs the real Java build."""

import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("create-student-discovery-domain.py")
spec = importlib.util.spec_from_file_location("student_starter", SCRIPT)
starter = importlib.util.module_from_spec(spec)
spec.loader.exec_module(starter)


def runtime_closure(root, module, build):
    import re
    import xml.etree.ElementTree as ET
    namespace = {'m': 'http://maven.apache.org/POM/4.0.0'}
    result = {module}
    if build == 'gradle':
        dependencies = re.findall(r"(?:api|implementation|runtimeOnly) project\(':([^']+)'\)",
                                  (root / module / 'build.gradle').read_text())
    else:
        tree = ET.parse(root / module / 'pom.xml')
        dependencies = []
        for dependency in tree.findall('./m:dependencies/m:dependency', namespace):
            if dependency.find('m:groupId', namespace).text != 'io.github.carstenartur':
                continue
            scope = dependency.findtext('m:scope', default='compile', namespaces=namespace).strip()
            optional = dependency.findtext('m:optional', default='false', namespaces=namespace).strip()
            if scope not in ('compile', 'runtime', 'test', 'provided', 'system', 'import') or optional not in ('true', 'false'):
                raise ValueError(f'Unresolved consumer dependency scope or optional flag in {module}')
            if scope in ('compile', 'runtime') and optional == 'false':
                dependencies.append(dependency.find('m:artifactId', namespace).text)
    for dependency in dependencies:
        result.update(runtime_closure(root, dependency, build))
    return result


class StudentDiscoveryStarterTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name).resolve()
        self.repository = self.root / "checkout"
        self.source = self.repository / starter.SOURCE_RELATIVE
        self.output = self.root / "generated"
        self.write(self.source / "build.gradle", "mainClass = 'example.GeometricSequenceExample'\n")
        self.write(self.source / "settings.gradle",
                   "rootProject.name = 'regelsuche-geometric-sequence-example'\n")
        self.write(self.source / "pom.xml", (SCRIPT.parent.parent / starter.SOURCE_RELATIVE / "pom.xml").read_text())
        self.write(self.source / "README.md", "# Geometric sequence discovery domain\n"
                   "```bash\ngradle clean test run\n```\n")
        for source_set in ("main", "test"):
            self.write(self.source / f"src/{source_set}/java/example/Example.java",
                       'package example;\nclass Example {\n'
                       ' String domain = "example-geometric-sequence";\n'
                       ' String provider = "example-geometric-sequence-provider";\n}\n')

    @staticmethod
    def write(path, content):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def generate(self, package="org.example.generated", project="my-project",
                 domain="my-domain", provider="my-provider", output=None):
        starter.generate(self.repository, output or self.output, package,
                         project, domain, provider)

    def assert_generated(self, package):
        self.generate(package=package)
        for source_set in ("main", "test"):
            path = self.output / "src" / source_set / "java"
            files = list(path.rglob("*.java"))
            self.assertEqual([path.joinpath(*package.split(".")) / "Example.java"], files)
            self.assertIn(f"package {package};", files[0].read_text())
        service = self.output / ("src/main/resources/META-INF/services/"
                                  "de.regelsuche.sdk.discovery.DiscoveryDomainProvider")
        self.assertEqual(f"{package}.GeometricSequenceDomainProvider\n", service.read_text())
        self.assertEqual(package, json.loads((self.output / "regelsuche-starter.json").read_text())["package"])

    def test_custom_package_and_provider(self):
        self.assert_generated("org.example.generated")

    def test_checkout_generates_a_maven_project_accepted_by_the_consumer_gate(self):
        repository = SCRIPT.resolve().parent.parent
        consumer_spec = importlib.util.spec_from_file_location(
            "student_consumer", SCRIPT.with_name("verify-student-java-sdk-consumer.py")
        )
        consumer = importlib.util.module_from_spec(consumer_spec)
        consumer_spec.loader.exec_module(consumer)
        try:
            starter.generate(
                repository, self.output, "org.example.generated",
                "generated-regelsuche-domain", "generated-geometric-sequence",
                "generated-geometric-sequence-provider",
            )
        except SystemExit as error:
            self.fail(f"the maintained checkout cannot generate its own starter: {error}")
        manifest = consumer.verify_generated_project_shape(self.output)
        self.assertEqual("regelsuche.student-discovery-starter/v2", manifest["schema"])
        self.assertEqual("MAVEN", manifest["buildTool"])
        self.assertEqual("[3.9.9,4)", manifest["mavenVersionRange"])

    def test_original_package_is_a_valid_choice(self):
        self.assert_generated("example")

    def test_package_nested_below_original_package(self):
        self.assert_generated("example.student.discovery")

    def test_replacements_do_not_rewrite_user_supplied_ids(self):
        domain = "external-geometric-sequence"
        provider = "example-geometric-sequence-custom-provider"
        project = "example-geometric-sequence-provider"
        self.generate(domain=domain, provider=provider, project=project)
        java = next((self.output / "src/main/java").rglob("*.java")).read_text()
        self.assertIn(f'"{domain}"', java)
        self.assertIn(f'"{provider}"', java)
        self.assertIn(f"<artifactId>{project}</artifactId>", (self.output / "pom.xml").read_text())

    def test_java_keywords_literals_and_invalid_segments_fail_before_writing(self):
        for package in ("a.class", "a.true", "a.false", "a.null", "", "a..b", "a.1b", "a/b"):
            with self.subTest(package=package), self.assertRaises(SystemExit):
                self.generate(package=package)
            self.assertFalse(self.output.exists())

    def test_invalid_ids_fail_before_writing(self):
        for option in ("project", "domain", "provider"):
            with self.subTest(option=option), self.assertRaises(SystemExit):
                self.generate(**{option: "../escape"})
            self.assertFalse(self.output.exists())

    def test_existing_directory_is_not_modified(self):
        self.write(self.output / "keep.txt", "keep")
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertEqual(["keep.txt"], [path.name for path in self.output.iterdir()])
        self.assertEqual("keep", (self.output / "keep.txt").read_text())

    def test_existing_file_is_not_modified(self):
        self.write(self.output, "keep")
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertEqual("keep", self.output.read_text())

    def symlink(self, link, target):
        try:
            link.symlink_to(target, target_is_directory=True)
        except (OSError, NotImplementedError):
            self.skipTest("symbolic links are unavailable")

    def test_dangling_output_symlink_is_not_followed(self):
        target = self.root / "outside"
        self.symlink(self.output, target)
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertTrue(self.output.is_symlink())
        self.assertFalse(target.exists())

    def test_cli_does_not_resolve_away_dangling_output_symlink(self):
        target = self.root / "outside"
        self.symlink(self.output, target)
        result = subprocess.run([sys.executable, str(SCRIPT), "--repository-root",
                                 str(self.repository), "--output", str(self.output)],
                                capture_output=True, text=True, check=False)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("refusing to overwrite", result.stderr)
        self.assertFalse(target.exists())

    def test_template_overlap_is_rejected(self):
        output = self.source / "nested-output"
        with self.assertRaises(SystemExit):
            self.generate(output=output)
        self.assertFalse(output.exists())

    def test_missing_maven_template_fails_before_writing(self):
        (self.source / "pom.xml").unlink()
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertFalse(self.output.exists())

    def test_invalid_or_internal_maven_template_fails_before_writing(self):
        pom = self.source / "pom.xml"
        original = pom.read_text()
        for value in (original.replace('http://maven.apache.org/POM/4.0.0', 'urn:other'),
                      original.replace('<maven.compiler.release>25', '<maven.compiler.release>24'),
                      original.replace('<modelVersion>', '<parent><artifactId>app</artifactId></parent><modelVersion>'),
                      original.replace('<snapshots><enabled>${regelsuche.snapshots.enabled}</enabled></snapshots>', ''),
                      original.replace('<modelVersion>', '<!DOCTYPE project><modelVersion>')):
            pom.write_text(value)
            self.assertNotEqual(original, value, "negative control must actually alter the current template")
            with self.subTest(value=value), self.assertRaises(SystemExit):
                self.generate()
            self.assertFalse(self.output.exists())

    def test_generation_requires_no_checkout_wrapper_or_gradle_files(self):
        (self.source / "build.gradle").unlink()
        (self.source / "settings.gradle").unlink()
        self.generate()
        self.assertTrue((self.output / "pom.xml").is_file())

    def test_source_symlink_is_rejected_before_copy(self):
        outside = self.root / "outside"
        outside.mkdir()
        self.symlink(self.source / "linked", outside)
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertFalse(self.output.exists())

    def test_missing_source_package_is_rejected_before_writing(self):
        (self.source / "src/test/java/example/Example.java").unlink()
        with self.assertRaises(SystemExit):
            self.generate()
        self.assertFalse(self.output.exists())

    def test_generated_starter_contains_only_the_maven_build_entry(self):
        self.generate()
        for name in ("build.gradle", "settings.gradle", "gradlew", "gradlew.bat", "gradle"):
            self.assertFalse((self.output / name).exists())
        readme = (self.output / "README.md").read_text()
        self.assertIn("mvn --batch-mode --no-transfer-progress clean verify", readme)
        self.assertIn("org.example.generated.GeometricSequenceExample", readme)
        self.assertNotIn("gradlew", readme)

    def test_template_remains_unchanged_and_build_caches_are_not_copied(self):
        self.write(self.source / "build/stale.txt", "stale")
        self.write(self.source / ".gradle/stale.txt", "stale")
        self.write(self.source / "repository/stale.txt", "stale")
        self.write(self.source / "target/stale.txt", "stale")
        before = {str(path): path.read_bytes() for path in self.source.rglob("*") if path.is_file()}
        self.generate()
        after = {str(path): path.read_bytes() for path in self.source.rglob("*") if path.is_file()}
        self.assertEqual(before, after)
        for path in ("build", ".gradle", "repository", "target"):
            self.assertFalse((self.output / path).exists())

    def test_maven_template_uses_generated_coordinates_and_local_repository(self):
        self.generate(package="org.example.discovery", project="my-domain")
        pom = (self.output / "pom.xml").read_text()
        self.assertIn("<groupId>org.example.discovery</groupId>", pom)
        self.assertIn("<artifactId>my-domain</artifactId>", pom)
        self.assertIn("file://${project.basedir}/repository", pom)
        self.assertIn("<enabled>${regelsuche.snapshots.enabled}</enabled>", pom)
        self.assertIn("<regelsuche.snapshots.enabled>false</regelsuche.snapshots.enabled>", pom)

    def test_snapshot_template_retains_snapshot_resolution(self):
        pom = self.source / "pom.xml"
        pom.write_text(pom.read_text().replace("<regelsuche.version>0.5.3</regelsuche.version>",
                                             "<regelsuche.version>0.5.6-SNAPSHOT</regelsuche.version>"))
        self.generate()
        self.assertIn("<regelsuche.snapshots.enabled>true</regelsuche.snapshots.enabled>",
                      (self.output / "pom.xml").read_text())

class DiscoveryRuntimeContractTest(unittest.TestCase):
    """Check real maintained consumer contracts against both build dependency graphs."""

    def test_pinned_consumer_derives_maven_without_rewriting_upstream(self):
        import hashlib
        import student_sdk_source
        import xml.etree.ElementTree as ET
        source = SCRIPT.parent.parent / 'examples/external-consumers/number-theory-plan-java25'
        namespace = {'m': 'http://maven.apache.org/POM/4.0.0'}
        for version in ('0.5.5', '0.5.6-SNAPSHOT'):
            with self.subTest(version=version):
                files = student_sdk_source.current_sdk_consumer_files(source, version)
                self.assertIn('pom.xml', files)
                self.assertIn('MAVEN.md', files)
                pom = ET.fromstring(files['pom.xml'])
                self.assertIsNone(pom.find('m:parent', namespace))
                self.assertEqual('25', pom.findtext('m:properties/m:maven.compiler.release', namespaces=namespace))
                self.assertEqual(version, pom.findtext('m:properties/m:regelsuche.version', namespaces=namespace))
                self.assertEqual(str(version.endswith('-SNAPSHOT')).lower(),
                                 pom.findtext('m:repositories/m:repository/m:snapshots/m:enabled', namespaces=namespace))
                receipt = json.loads(files['SDK-ADAPTATION.json'])
                self.assertEqual('MAVEN', receipt['buildTool'])
                self.assertEqual(version, receipt['sdkVersion'])
                self.assertEqual({name: hashlib.sha256(files[name]).hexdigest() for name in ('pom.xml', 'MAVEN.md')},
                                 receipt['generatedFilesSha256'])
                self.assertEqual((source / 'SOURCE.json').read_bytes(), files['SOURCE.json'])
        self.assertFalse((source / 'pom.xml').exists())
        for invalid in ('', '0.5.5<invalid>', '../0.5.5'):
            with self.subTest(invalid=invalid), self.assertRaisesRegex(ValueError, 'product version'):
                student_sdk_source.current_sdk_consumer_files(source, invalid)

    def test_maintained_consumers_and_generated_starter_have_exact_sdk_closure(self):
        import re
        root = SCRIPT.parent.parent

        def closure(module, build):
            return runtime_closure(root, module, build)

        expected = closure('regelsuche-discovery-sdk', 'gradle')
        self.assertEqual(expected, closure('regelsuche-discovery-sdk', 'maven'))
        self.assertIn('regelsuche-extension-api', expected)
        examples = root / 'examples/external-consumers'
        for name in ('geometric-sequence-domain-java25', 'finite-difference-domain-java25',
                     'solver-adapter-java25'):
            with self.subTest(consumer=name):
                build = (examples / name / 'build.gradle').read_text()
                block = re.search(r'def expectedRegelsucheRuntimeModules = \[(.*?)\] as Set', build, re.S)
                self.assertIsNotNone(block)
                self.assertEqual(expected, set(re.findall(r"'(regelsuche-[^']+)'", block[1])))
                self.assertIn('if (observed != expectedRegelsucheRuntimeModules)', build)
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'generated'
            starter.generate(root, output, 'org.example.regression', 'runtime-contract',
                             'runtime-domain', 'runtime-provider')
            consumer_spec = importlib.util.spec_from_file_location(
                'starter_consumer_contract', SCRIPT.with_name('verify-student-java-sdk-consumer.py'))
            consumer = importlib.util.module_from_spec(consumer_spec)
            consumer_spec.loader.exec_module(consumer)
            self.assertEqual(expected, consumer.DISCOVERY_RUNTIME_MODULES)
            self.assertTrue((output / 'pom.xml').is_file())
            self.assertFalse((output / 'build.gradle').exists())
        import student_sdk_source
        source = examples / 'number-theory-plan-java25'
        adapted = student_sdk_source.current_sdk_consumer_files(source, '0.5.5')['build.gradle'].decode()
        block = re.search(r'def expectedRegelsucheRuntimeModules = \[(.*?)\] as Set', adapted, re.S)
        self.assertEqual(expected, set(re.findall(r"'(regelsuche-[^']+)'", block[1])))

    def test_runtime_closure_honors_consumer_scopes_and_keeps_transitive_runtime_edges(self):
        cases = (
            ('api', '', '', True),
            ('implementation', 'compile', '', True),
            ('runtimeOnly', 'runtime', '', True),
            ('testImplementation', 'test', '', False),
            ('testRuntimeOnly', 'test', '', False),
            ('compileOnly', 'provided', '', False),
            ('compileOnly', 'compile', 'true', False),
        )
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for module in ('consumer', 'required', 'transitive'):
                (root / module).mkdir()
                (root / module / 'build.gradle').write_text('')
                (root / module / 'pom.xml').write_text(
                    '<project xmlns="http://maven.apache.org/POM/4.0.0"/>')

            def pom(dependency, scope='', optional=''):
                return ('<project xmlns="http://maven.apache.org/POM/4.0.0"><dependencies><dependency>'
                        '<groupId>io.github.carstenartur</groupId><artifactId>' + dependency + '</artifactId>'
                        + (f'<scope>{scope}</scope>' if scope else '')
                        + (f'<optional>{optional}</optional>' if optional else '')
                        + '</dependency></dependencies></project>')

            (root / 'required' / 'build.gradle').write_text("runtimeOnly project(':transitive')")
            (root / 'required' / 'pom.xml').write_text(pom('transitive', 'runtime'))
            for configuration, scope, optional, included in cases:
                (root / 'consumer' / 'build.gradle').write_text(f"{configuration} project(':required')")
                (root / 'consumer' / 'pom.xml').write_text(pom('required', scope, optional))
                expected = {'consumer', 'required', 'transitive'} if included else {'consumer'}
                for build in ('gradle', 'maven'):
                    with self.subTest(build=build, configuration=configuration, scope=scope, optional=optional):
                        self.assertEqual(expected, runtime_closure(root, 'consumer', build))
            for scope, optional in (('${unresolved.scope}', ''), ('compile', '${unresolved.optional}')):
                (root / 'consumer' / 'pom.xml').write_text(pom('required', scope, optional))
                with self.subTest(scope=scope, optional=optional), self.assertRaises(ValueError):
                    runtime_closure(root, 'consumer', 'maven')

    def test_pinned_consumer_adaptation_is_exact_reproducible_and_preserves_upstream(self):
        import hashlib
        import student_sdk_source
        source = SCRIPT.parent.parent / 'examples/external-consumers/number-theory-plan-java25'
        before = {path.relative_to(source).as_posix(): path.read_bytes()
                  for path in source.rglob('*') if path.is_file()}
        files = student_sdk_source.current_sdk_consumer_files(source, '0.5.5')
        self.assertEqual(files, student_sdk_source.current_sdk_consumer_files(source, '0.5.5'))
        original = before['build.gradle']
        expected = original.replace(b"    'regelsuche-discovery-sdk'\n] as Set",
                                    b"    'regelsuche-discovery-sdk',\n    'regelsuche-extension-api',\n"
                                    b"    'regelsuche-math-algorithms',\n    'regelsuche-measurement-core',\n    'regelsuche-solver-ir'\n] as Set")
        expected = expected.replace(b"'de.regelsuche'", b"'io.github.carstenartur'")
        expected = expected.replace(b'de.regelsuche:regelsuche-', b'io.github.carstenartur:regelsuche-')
        self.assertEqual(expected, files['build.gradle'])
        self.assertEqual(original, files['upstream-build.gradle'])
        receipt = json.loads(files['SDK-ADAPTATION.json'])
        self.assertEqual('io.github.carstenartur', receipt['sdkGroupId'])
        self.assertEqual('discovery-maven-consumer/v6', receipt['adaptationId'])
        self.assertEqual(['regelsuche-extension-api', 'regelsuche-math-algorithms', 'regelsuche-measurement-core', 'regelsuche-solver-ir'],
                         receipt['addedRuntimeModules'])
        self.assertEqual(hashlib.sha256(original).hexdigest(), receipt['upstreamBuildSha256'])
        self.assertEqual(hashlib.sha256(expected).hexdigest(), receipt['adaptedBuildSha256'])
        self.assertEqual(json.loads(before['SOURCE.json'])['files']['build.gradle'], receipt['upstreamBuildGitBlob'])
        for name, data in before.items():
            self.assertEqual(data, (source / name).read_bytes())
            if name != 'build.gradle':
                self.assertEqual(data, files[name])
        for malformed in (original.replace(b"'regelsuche-core'", b"'unexpected-module'"), original + original):
            with self.assertRaises(ValueError):
                student_sdk_source.adapt_discovery_runtime_inventory(malformed)


if __name__ == "__main__":
    unittest.main()
