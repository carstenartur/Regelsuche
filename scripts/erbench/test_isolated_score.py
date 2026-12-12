"""Constructed process and provenance controls; no public benchmark observations."""
import csv
import io
import os
from pathlib import Path
import signal
import struct
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch
from contextlib import redirect_stdout

import isolated_score as audit


def synthetic_worker(request_path, result_path):
    """Test-only subprocess failures, without a production command override."""
    request = audit.read_json(request_path)
    expression = request["job"]["expression"]
    if expression == "CRASH":
        os._exit(19)
    if expression == "SIGNAL":
        os.kill(os.getpid(), signal.SIGKILL)
    if expression == "HANG":
        signal.pause()
    if expression == "MISSING":
        return
    result = {"status": "ok", "recovery": 1, "relation": "identity",
              "export_extrapolation": 1, "converted_expression": expression, "diagnostic": ""}
    if expression == "CORRUPT":
        Path(result_path).write_text("{}", encoding="utf-8")
    else:
        audit.atomic_json(result_path, audit.envelope({"request_sha256": audit.digest(request), "result": result}))


def synthetic_command(request, result):
    return [sys.executable, str(Path(__file__).resolve()), "--synthetic-worker", str(request), str(result)]


class IsolatedScoreTest(unittest.TestCase):
    def setUp(self):
        self.runtime_patch = patch.object(audit, "runtime_identity", return_value={"constructed": "fixed-runtime"})
        self.runtime_patch.start()
        self.temporary = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary.name)
        self.inputs = self.root / "inputs"
        self.inputs.mkdir()
        self.source = self.inputs / "author"
        (self.source / "src").mkdir(parents=True)
        (self.source / "src/metrics.py").write_text(
            "def recovery(reference, prediction, inputs):\n"
            "    if str(prediction) == 'x_0 + 1':\n"
            "        raise MemoryError('constructed failure')\n"
            "    return (reference - prediction).is_number\n", encoding="utf-8")
        (self.source / "src/utils.py").write_text("# Constructed author fixture.\n", encoding="utf-8")
        (self.source / "train.csv").write_text("task_ID,expression\nconstructed,x_0\n", encoding="utf-8")
        self.upstream = self.inputs / "upstream.json"
        audit.atomic_json(self.upstream, {"upstream_revision": audit.REVISION,
                                         "upstream_files": {str(path.relative_to(self.source)): audit.sha(path)
                                                            for path in self.source.rglob("*") if path.is_file()}})
        self.scoring = self.inputs / "scoring"
        self.scoring.mkdir()
        self.protocol = self.inputs / "PROTOCOL.md"
        self.protocol.write_text("Constructed audit protocol.\n", encoding="utf-8")

    def tearDown(self):
        self.runtime_patch.stop()
        self.temporary.cleanup()

    def prepare(self, expressions, native=False, deadline=3., workers=1):
        entries = {}
        for index, expression in enumerate(expressions):
            key = f"case-{index}"
            path = self.scoring / (key + ".bin")
            path.write_bytes(struct.pack(">ii4d", 2, 1, 0., 0., 2., 2.))
            entries[key] = {"task": "anonymous-control", "family": "control-" + str(index),
                            "seed": 1, "expression": "x_0", "train_sha256": "a" * 64,
                            "external_sha256": audit.sha(path)}
        audit.atomic_json(self.scoring / "manifest.json", entries)
        models, native_rows = [], []
        for arm in audit.ARMS:
            path = self.inputs / (arm + ".tsv")
            with path.open("w", encoding="utf-8", newline="") as stream:
                writer = csv.DictWriter(stream, fieldnames=("id", "solver", "status", "expression", "train_sha256"), delimiter="\t")
                writer.writeheader()
                for index, expression in enumerate(expressions):
                    writer.writerow({"id": f"case-{index}", "solver": arm, "status": "ok",
                                     "expression": expression, "train_sha256": "a" * 64})
                    native_rows.append({"id": f"case-{index}", "solver": arm,
                                        "expression": expression, "numerical": "0", "scaled_rmse": "inf",
                                        "native_status": "portable", "missing_prediction": "0"})
            models.append(arm + "=" + str(path))
        native_path = None
        if native:
            native_path = self.inputs / "native.tsv"
            with native_path.open("w", encoding="utf-8", newline="") as stream:
                writer = csv.DictWriter(stream, fieldnames=native_rows[0].keys(), delimiter="\t")
                writer.writeheader()
                writer.writerows(native_rows)
        return SimpleNamespace(source=self.source, upstream_manifest=self.upstream, scoring=self.scoring,
                               models=models, output=self.root / "audit", native_results=native_path,
                               resume=False, deadline_seconds=deadline, memory_mib=768, workers=workers,
                               protocol=self.protocol)

    def run_synthetic(self, arguments):
        with patch.object(audit, "worker_command", side_effect=synthetic_command), redirect_stdout(io.StringIO()):
            return audit.audit(arguments)

    def test_completed_success_survives_crash_hang_and_signal_with_all_arms(self):
        arguments = self.prepare(["x_0", "CRASH", "HANG", "SIGNAL"], native=True, deadline=1., workers=2)
        original_native = arguments.native_results.read_bytes()
        summary = self.run_synthetic(arguments)
        self.assertEqual(summary["planned_rows"], 20)
        self.assertEqual(summary["checkpointed_unique_expressions"], 4)
        self.assertFalse(summary["symbolic_complete"])
        self.assertFalse(summary["entry_authorized"])
        rows = audit.read_json(arguments.output / "results.json")["rows"]
        for arm in audit.ARMS:
            group = [row for row in rows if row["arm"] == arm]
            self.assertEqual([row["recovery"] for row in group], [1, audit.UNKNOWN, audit.UNKNOWN, audit.UNKNOWN])
            self.assertEqual(group[1]["exit_code"], 19)
            self.assertEqual(group[2]["status"], "hard_timeout")
            self.assertEqual(group[3]["signal"], signal.SIGKILL)
            self.assertEqual(group[0]["export_native_disagreement"], 1)
        self.assertEqual((arguments.output / "native-results.tsv").read_bytes(), original_native)
        self.assertEqual(arguments.native_results.read_bytes(), original_native)
        arguments.resume = True
        with patch.object(audit, "launch_worker", side_effect=AssertionError("completed jobs must not retry")):
            self.assertEqual(audit.audit(arguments), summary)

    def test_real_scorer_keeps_numeric_domain_distinct_and_exceptions_unknown(self):
        arguments = self.prepare(["x_0**2/x_0", "x_0+1"], deadline=10.)
        summary = audit.audit(arguments)
        rows = audit.read_json(arguments.output / "results.json")["rows"]
        first = rows[0]
        self.assertEqual((first["recovery"], first["relation"], first["export_extrapolation"]), (1, "identity", 0))
        second = next(row for row in rows if row["id"] == "case-1")
        self.assertEqual(second["recovery"], audit.UNKNOWN)
        self.assertEqual(second["relation"], "offset")
        self.assertIn("MemoryError", second["diagnostic"])
        self.assertFalse(summary["symbolic_complete"])

    def test_resume_reuses_atomic_receipt_after_parent_interruption(self):
        arguments = self.prepare(["x_0", "x_0+2"])
        original = audit.launch_worker
        calls = []
        def interrupted(request, work):
            calls.append(request["job"]["id"])
            if len(calls) == 2:
                raise KeyboardInterrupt()
            return original(request, work)
        with patch.object(audit, "worker_command", side_effect=synthetic_command), patch.object(audit, "launch_worker", side_effect=interrupted):
            with self.assertRaises(KeyboardInterrupt):
                audit.audit(arguments)
        self.assertEqual(len(list((arguments.output / "checkpoints").glob("*.json"))), 1)
        arguments.resume = True
        with patch.object(audit, "launch_worker", wraps=original) as restarted:
            summary = self.run_synthetic(arguments)
        self.assertEqual(restarted.call_count, 1)
        self.assertTrue(summary["symbolic_complete"])

    def test_corrupt_and_rehashed_mismatched_checkpoint_are_rejected(self):
        arguments = self.prepare(["x_0"])
        self.run_synthetic(arguments)
        arguments.resume = True
        checkpoint = next((arguments.output / "checkpoints").glob("*.json"))
        original = checkpoint.read_bytes()
        checkpoint.write_text("{}", encoding="utf-8")
        with self.assertRaises(ValueError):
            audit.audit(arguments)
        checkpoint.write_bytes(original)
        (arguments.output / "complete.json").unlink()
        value = audit.checked_envelope(checkpoint)
        value["job"] = "wrong"
        checkpoint.write_bytes(audit.canonical(audit.envelope(value)))
        with self.assertRaisesRegex(ValueError, "identity mismatch"):
            audit.audit(arguments)

    def test_completed_audit_rejects_missing_checkpoint_and_native_corruption(self):
        arguments = self.prepare(["x_0"], native=True)
        self.run_synthetic(arguments)
        arguments.resume = True
        native_copy = arguments.output / "native-results.tsv"
        original = native_copy.read_bytes()
        native_copy.write_bytes(b"corrupt")
        with self.assertRaisesRegex(ValueError, "native evidence changed"):
            audit.audit(arguments)
        native_copy.write_bytes(original)
        next((arguments.output / "checkpoints").glob("*.json")).unlink()
        with self.assertRaisesRegex(ValueError, "missing or mismatches"):
            audit.audit(arguments)

    def test_changed_settings_and_author_bytes_cannot_resume(self):
        arguments = self.prepare(["x_0"])
        self.run_synthetic(arguments)
        arguments.resume = True
        arguments.memory_mib += 1
        with self.assertRaisesRegex(ValueError, "resume inputs"):
            audit.audit(arguments)
        arguments.memory_mib -= 1
        source = self.source / "src/metrics.py"
        source.write_text(source.read_text() + "# changed\n", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "author bytes differ"):
            audit.audit(arguments)

    def test_changed_model_hash_and_duplicate_rows_fail_closed(self):
        arguments = self.prepare(["x_0"])
        self.run_synthetic(arguments)
        arguments.resume = True
        path = Path(arguments.models[0].partition("=")[2])
        original = path.read_text()
        path.write_text(original.replace("x_0", "x_0+2"), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "resume inputs"):
            audit.audit(arguments)
        path.write_text(original + original.splitlines(True)[1], encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "duplicate model"):
            audit.audit(arguments)

    def test_partial_final_publication_can_resume_without_running_workers(self):
        arguments = self.prepare(["x_0"])
        original_atomic = audit.atomic_json
        def interrupted(path, value):
            if path.name == "summary.json":
                raise KeyboardInterrupt()
            return original_atomic(path, value)
        with patch.object(audit, "atomic_json", side_effect=interrupted):
            with self.assertRaises(KeyboardInterrupt):
                self.run_synthetic(arguments)
        self.assertTrue((arguments.output / "results.json").is_file())
        arguments.resume = True
        with patch.object(audit, "launch_worker", side_effect=AssertionError("no retry")):
            self.assertTrue(audit.audit(arguments)["symbolic_complete"])

    def test_missing_and_corrupt_worker_output_are_unknown(self):
        arguments = self.prepare(["MISSING", "CORRUPT"])
        summary = self.run_synthetic(arguments)
        self.assertEqual(summary["arms"]["joint"]["recovery_unknown"], 2)
        self.assertEqual(set(summary["arms"]["joint"]["statuses"]), {"missing_worker_result", "invalid_worker_result"})

    def test_generation_failure_still_accounts_for_all_five_arms(self):
        arguments = self.prepare(["x_0"])
        manifest_path = self.scoring / "manifest.json"
        entries = audit.read_json(manifest_path)
        entries["case-0"]["generation_status"] = "error"
        manifest_path.write_bytes(audit.canonical(entries))
        (self.scoring / "case-0.bin").unlink()
        with patch.object(audit, "launch_worker", side_effect=AssertionError("no input")):
            summary = audit.audit(arguments)
        self.assertEqual(summary["planned_rows"], 5)
        self.assertEqual(summary["arms"]["joint"]["recovery_unknown"], 1)

    def test_duplicate_json_keys_and_extra_matrices_are_rejected(self):
        arguments = self.prepare(["x_0"])
        (self.scoring / "extra.bin").write_bytes((self.scoring / "case-0.bin").read_bytes())
        with self.assertRaisesRegex(ValueError, "matrix set"):
            audit.build_plan(arguments)
        path = self.root / "duplicate.json"
        path.write_text('{"a":1,"a":2}', encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "duplicate JSON"):
            audit.read_json(path)

    def test_incomplete_or_contradictory_native_evidence_cannot_be_compared(self):
        arguments = self.prepare(["x_0"], native=True)
        path = arguments.native_results
        original = path.read_text()
        path.write_text(original.replace("missing_prediction", "omitted"), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "incomplete native evidence"):
            audit.build_plan(arguments)
        path.write_text(original.replace("portable", "unavailable"), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "contradictory native availability"):
            audit.build_plan(arguments)

    def test_changed_protocol_cannot_resume_existing_checkpoints(self):
        arguments = self.prepare(["x_0"])
        self.run_synthetic(arguments)
        arguments.resume = True
        self.protocol.write_text("Changed audit decision rules.\n", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "resume inputs"):
            audit.audit(arguments)

    def test_package_implementation_change_detected_without_version_change(self):
        module = self.root / "solver.py"
        module.write_text("answer = 1\n", encoding="utf-8")
        distribution = SimpleNamespace(version="unchanged", files=[Path("solver.py")],
                                       locate_file=lambda name: self.root / name,
                                       read_text=lambda name: "unchanged package metadata")
        before = audit.distribution_identity(distribution)
        module.write_text("answer = 2\n", encoding="utf-8")
        after = audit.distribution_identity(distribution)
        self.assertEqual(before["version"], after["version"])
        self.assertEqual(before["metadata"], after["metadata"])
        self.assertEqual(before["implementation_files"], 1)
        self.assertNotEqual(before["implementation_sha256"], after["implementation_sha256"])


if __name__ == "__main__":
    if len(sys.argv) == 4 and sys.argv[1] == "--synthetic-worker":
        synthetic_worker(Path(sys.argv[2]), Path(sys.argv[3]))
    else:
        unittest.main()
