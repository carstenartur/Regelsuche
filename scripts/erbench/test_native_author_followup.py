"""Failure-path contracts for the fresh technical regression coordinator; no public fits."""
from pathlib import Path
import math
import os
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch

import confirmation as c
import native_author_followup as n


class DurableAttemptTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.work = Path(self.temporary.name)
        self.request = {"phase": "fit", "id": "example", "runtime_sha256": "a" * 64}

    def test_completed_attempt_is_reused_without_another_execution(self):
        calls = []

        def execute(directory):
            calls.append(directory)
            c.bytes_once(directory / "prediction.bin", b"unaltered")
            return {"status": "ok"}

        first = n.attempt(self.work, "fit", "example", self.request, execute)
        second = n.attempt(self.work, "fit", "example", self.request, execute)
        self.assertEqual(first, second)
        self.assertEqual(1, len(calls))

    def test_started_interrupted_attempt_is_counted_and_never_retried(self):
        directory = self.work / "attempts/fit/example"
        c.receipt(directory / "started.json", self.request)
        c.bytes_once(directory / "partial.bin", b"incomplete preserved bytes")
        with patch.object(n, "bounded", side_effect=AssertionError("must not execute")):
            result = n.attempt(self.work, "fit", "example", self.request,
                               lambda _: self.fail("started case retried"))
        self.assertEqual("interrupted", result["status"])
        self.assertEqual(b"incomplete preserved bytes", (directory / "partial.bin").read_bytes())
        completion = c.checked(directory / "completed.json")
        self.assertIn("partial.bin", completion["files"])

    def test_completed_evidence_mutation_is_rejected(self):
        def execute(directory):
            c.bytes_once(directory / "prediction.bin", b"before")
            return {"status": "ok"}
        n.attempt(self.work, "fit", "example", self.request, execute)
        (self.work / "attempts/fit/example/prediction.bin").write_bytes(b"after")
        with self.assertRaisesRegex(ValueError, "changed artifact"):
            n.attempt(self.work, "fit", "example", self.request, execute)

    def test_changed_request_cannot_reuse_an_old_receipt(self):
        c.receipt(self.work / "attempts/fit/example/started.json", self.request)
        with self.assertRaisesRegex(ValueError, "changed attempt"):
            n.attempt(self.work, "fit", "example", {**self.request, "id": "different"}, lambda _: {})

    def test_failure_is_a_completed_denominator_entry(self):
        result = n.attempt(self.work, "fit", "example", self.request,
                           lambda _: {"status": "timeout", "exit_code": -9})
        self.assertEqual("timeout", result["status"])
        self.assertEqual(result, c.checked(self.work / "attempts/fit/example/completed.json")["result"])

    def test_completion_without_start_is_rejected(self):
        c.receipt(self.work / "attempts/fit/example/completed.json", {})
        with self.assertRaisesRegex(ValueError, "without a start"):
            n.attempt(self.work, "fit", "example", self.request, lambda _: {})


class PhaseSeparationTest(unittest.TestCase):
    def test_evaluation_cannot_be_opened_without_full_fit_freeze(self):
        with tempfile.TemporaryDirectory() as temporary, patch.object(n.zipfile, "ZipFile") as archive:
            work = Path(temporary)
            with self.assertRaises(ValueError):
                n.open_evaluation(work, {})
            archive.assert_not_called()

    def test_wrong_fit_denominator_cannot_open_evaluation(self):
        with tempfile.TemporaryDirectory() as temporary, patch.object(n.zipfile, "ZipFile") as archive:
            work = Path(temporary)
            c.receipt(work / "fits.complete.json", {"cases": 767})
            with self.assertRaisesRegex(ValueError, "incomplete"):
                n.open_evaluation(work, {})
            archive.assert_not_called()

    def test_claimed_768_with_empty_inventory_cannot_open_evaluation(self):
        with tempfile.TemporaryDirectory() as temporary, patch.object(n.zipfile, "ZipFile") as archive:
            work = Path(temporary)
            c.receipt(work / "runtime.json", {})
            c.receipt(work / "fits.complete.json", {"cases": 768, "files": {},
                "runtime_sha256": c.sha(work / "runtime.json")})
            prepared = {"ids": [f"{i:024x}" for i in range(768)]}
            with self.assertRaisesRegex(ValueError, "receipt inventory"):
                n.open_evaluation(work, prepared)
            archive.assert_not_called()

    def test_claimed_768_with_one_complete_pair_cannot_open_evaluation(self):
        with tempfile.TemporaryDirectory() as temporary, patch.object(n.zipfile, "ZipFile") as archive:
            work = Path(temporary)
            c.receipt(work / "runtime.json", {})
            directory = work / "attempts/fit/000000000000000000000000"
            c.receipt(directory / "started.json", {})
            c.receipt(directory / "completed.json", {})
            c.receipt(work / "fits.complete.json", {"cases": 768,
                "files": c.tracked_files(work, list(directory.glob("*.json"))),
                "runtime_sha256": c.sha(work / "runtime.json")})
            with self.assertRaisesRegex(ValueError, "receipt inventory"):
                n.open_evaluation(work, {"ids": [f"{i:024x}" for i in range(768)]})
            archive.assert_not_called()

    def test_float_literals_and_column_identity_are_retained(self):
        self.assertEqual("1.0*x_0**2 + 0.00001*x_10 + exp(x_1)",
                         n.normalized_raw("1.0*x0^2 + 0.00001*x10 + exp(x1)"))


class ConstructedAuthorConsumerTest(unittest.TestCase):
    @unittest.skipUnless(os.environ.get("ERBENCH_AUTHOR_SOURCE"), "requires pinned author implementation")
    def test_numeric_components_and_symbolic_completion_are_both_retained(self):
        # No fit and no public observation: exercise the real consumer and atomic file lifecycle.
        controls = [("2.0*x0+3.0", "2*x_0+3", lambda x: 2*x+3),
                    ("3.0", "3", lambda x: 3.0),
                    ("log1p(Abs(x0))", "log(1+Abs(x_0))", lambda x: math.log1p(abs(x)))]
        for display, reference, function in controls:
            with self.subTest(display=display), tempfile.TemporaryDirectory() as temporary:
                directory = Path(temporary)
                xs = [-1e-20, -0.0, 1e-20, 1.0, 1000.0]
                data = struct.pack(">ii", len(xs), 1) + b"".join(
                    struct.pack(">dd", x, function(x)) for x in xs)
                c.bytes_once(directory / "constructed.bin", data)
                request = {"runtime_sha256": "constructed-control", "phase": "constructed-control",
                    "id": "constructed", "fit": {"expression": display}, "entry": {"expression": reference},
                    "source": os.environ["ERBENCH_AUTHOR_SOURCE"],
                    "training": str(directory / "constructed.bin"),
                    "evaluation": str(directory / "constructed.bin"),
                    "training_sha256": c.sha(directory / "constructed.bin"),
                    "evaluation_sha256": c.sha(directory / "constructed.bin"), "cpu": 0, "limits": n.LIMITS}
                c.json_once(directory / "request.json", request)
                process, _ = n.bounded([sys.executable, "-B", str(Path(n.__file__).resolve()), "_author",
                    str(os.getpid()), "0", str(directory / "request.json")], directory, 30)
                self.assertEqual("ok", process["status"], (directory / "worker.log").read_text())
                symbolic = c.checked(directory / n.SYMBOLIC_RESULT)
                numeric = c.checked(directory / "author.json")
                self.assertIn("recovery", symbolic)
                self.assertNotIn("recovery", numeric)
                self.assertEqual(3, len(symbolic["components"]))
                for name in ("display_ast", "submission_ast", "author"):
                    component = c.checked(directory / (name + ".json"))
                    self.assertEqual("ok", component["status"])
                    self.assertEqual(1, component["measurement"]["numerical"])


if __name__ == "__main__":
    unittest.main()
