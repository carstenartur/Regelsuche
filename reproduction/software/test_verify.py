"""Behavioral controls for source binding and retained failed attempts; needs JDK 25/Maven."""

import json
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parent
MAVEN = os.environ.get("REGELSUCHE_EXAMPLES_MAVEN", "mvn")


class SourceBindingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.scratch = tempfile.TemporaryDirectory(prefix="regelsuche-receipt-tests-")
        cls.addClassCleanup(cls.scratch.cleanup)
        cls.root = Path(cls.scratch.name)
        cls.baseline = cls.root / "compiled-baseline"
        cls.baseline.mkdir()
        for name in ("pom.xml", "verify.py"):
            shutil.copy2(ROOT / name, cls.baseline / name)
        shutil.copytree(ROOT / "src", cls.baseline / "src")
        result = subprocess.run([MAVEN, "--batch-mode", "--no-transfer-progress", "--offline", "verify"],
                                cwd=cls.baseline, text=True, stdout=subprocess.PIPE,
                                stderr=subprocess.STDOUT, timeout=180, check=False)
        if result.returncode:
            raise RuntimeError("The stale-class control needs a successful initial build:\n" + result.stdout)

    def fixture(self, name):
        destination = self.root / name
        shutil.copytree(self.baseline, destination)
        return destination

    @staticmethod
    def run_verifier(fixture, executable=MAVEN):
        result = subprocess.run([os.sys.executable, "verify.py", "--maven", executable, "--offline"],
                                cwd=fixture, text=True, stdout=subprocess.PIPE,
                                stderr=subprocess.STDOUT, timeout=180, check=False)
        receipt = json.loads((fixture / "target/software-reproduction-receipt.json").read_text())
        return result, receipt

    def test_missing_sources_cannot_reuse_stale_successful_classes(self):
        fixture = self.fixture("missing-sources")
        shutil.rmtree(fixture / "src")
        result, receipt = self.run_verifier(fixture)
        self.assertNotEqual(0, result.returncode)
        self.assertEqual("FAILED", receipt["status"])

    def test_changed_source_is_executed_even_when_its_timestamp_is_old(self):
        fixture = self.fixture("changed-source")
        source = fixture / "src/main/java/example/HelloRule.java"
        text = source.read_text().replace("public static void main(String[] args) {",
            'public static void main(String[] args) {\n'
            '        if (args.length == 0) throw new AssertionError("modified-source-control");')
        source.write_text(text)
        os.utime(source, (1, 1))
        result, receipt = self.run_verifier(fixture)
        self.assertNotEqual(0, result.returncode)
        self.assertEqual("FAILED", receipt["status"])
        self.assertIn("modified-source-control", result.stdout)

    def test_failed_attempt_survives_a_later_fresh_success(self):
        fixture = self.fixture("retained-attempts")
        first, failed = self.run_verifier(fixture, str(fixture / "absent-maven"))
        self.assertNotEqual(0, first.returncode)
        self.assertEqual("FAILED", failed["status"])
        second, passed = self.run_verifier(fixture)
        self.assertEqual(0, second.returncode, second.stdout)
        self.assertEqual("PASSED", passed["status"])
        attempts = [json.loads(path.read_text()) for path in
                    (fixture / "target/software-reproduction-runs").glob("*/software-reproduction-receipt.json")]
        self.assertEqual(["FAILED", "PASSED"], sorted(item["status"] for item in attempts))
        self.assertIn(failed, attempts)
        self.assertIn(passed, attempts)


if __name__ == "__main__":
    unittest.main()
