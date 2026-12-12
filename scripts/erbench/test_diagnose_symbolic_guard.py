"""Constructed diagnostic controls; never use the public confirmation panel."""
import copy
import json
import os
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

import confirmation as c
import confirmation_audit as audit
import diagnose_symbolic_guard as d


class Diagnostic(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.base = Path(self.temporary.name)
        self.original = self.base / "original"
        self.output = self.base / "diagnostic"
        self.original.mkdir()
        self.source = self.base / "source"
        (self.source / "src").mkdir(parents=True)
        (self.source / "src/fixture.py").write_text("# constructed source only\n")
        self.identity = {"constructed": "runtime"}
        self.runtime_patch = patch.object(c, "runtime_identity", return_value=self.identity)
        self.runtime_patch.start()
        self.addCleanup(self.runtime_patch.stop)
        self.addCleanup(self.temporary.cleanup)

    def fixture(self, matrix_bytes=b"constructed matrix; fake worker never evaluates it"):
        frozen = self.base / "frozen.json"
        c.receipt(frozen, {"runtime": self.identity, "cpus": sorted(os.sched_getaffinity(0))[:2]})
        c.receipt(self.original / "run.json", {"runtime_freeze": str(frozen), "runtime_sha256": c.sha(frozen)})
        matrix = self.original / "matrix.bin"
        matrix.write_bytes(matrix_bytes)
        info = {"path": str(matrix), "sha256": c.sha(matrix)}
        jobs, associations = {}, []
        for key in ("a", "b"):
            request = {"id": key, "phase": "symbolic", "runtime_sha256": "original-runtime",
                "source": str(self.source), "code_files": audit.code_files({"source": str(self.source)}),
                "settings": {"deadline_seconds": 30, "memory_mib": 768,
                             "official_recovery_seconds": 10, "identity_seconds": 4},
                "matrices": {"training": info, "external": info}, "eligible": True,
                "job": {"id": key, "expression": "x_0 + 1", "status": "ok",
                        "matrix": info, "entry": {"expression": "x_0 + 1", "task": "anonymous-control",
                            "family": "constructed", "seed": 0}},
                "export_directory": str(self.original / "exports" / key)}
            jobs[key] = request
            associations.append({"id": key, "arm": "translated", "job": key})
            c.start_attempt(self.original, "symbolic", key, request)
            verdict = c.isolated.unknown("worker_exit", "constructed original failure")
            c.end_attempt(self.original, "symbolic", key, request, {"symbolic": verdict, "export": None}, [])
        c.json_once(self.original / "symbolic-plan.json", {"schema": c.SCHEMA + "/symbolic-plan",
            "jobs": jobs, "associations": associations})
        c.json_once(self.original / "summary.json", {"qualification": "NOT_QUALIFIED",
            "symbolic": {"translated": {"rows": 2}}})
        c.receipt(self.original / "complete.json", {"qualification": "NOT_QUALIFIED",
            "files": c.tracked_files(self.original, audit.final_paths(self.original))})
        return jobs

    def test_all_jobs_and_original_outcomes_are_preserved(self):
        jobs = self.fixture()
        before = copy.deepcopy(jobs)
        d.plan(self.original, self.output)
        planned = c.checked(self.output / "plan.json")
        self.assertEqual(set(planned["jobs"]), {"a", "b"})
        self.assertEqual(len(planned["associations"]), 2)
        for key, request in planned["jobs"].items():
            self.assertEqual(request["job"], before[key]["job"])
            self.assertEqual(request["settings"], before[key]["settings"])
            self.assertEqual(request["matrices"], before[key]["matrices"])
            self.assertEqual(request["original_request_sha256"], c.digest(before[key]))
            self.assertTrue(Path(request["export_directory"]).is_relative_to(self.output))
        self.assertEqual(c.read_json(self.original / "symbolic-plan.json")["jobs"], before)

    def test_original_and_diagnostic_directories_must_be_disjoint(self):
        self.fixture()
        for destination in (self.original, self.original / "nested", self.base):
            with self.assertRaises(ValueError):
                d.plan(self.original, destination)

    def test_modified_source_and_dropped_job_are_rejected_before_execution(self):
        self.fixture()
        d.plan(self.original, self.output)
        plan = c.checked(self.output / "plan.json")
        plan["jobs"].pop("b")
        (self.output / "plan.json").unlink()
        c.receipt(self.output / "plan.json", plan)
        with self.assertRaisesRegex(ValueError, "job|request"):
            d.run(self.output)
        self.assertFalse((self.output / "receipts").exists())
        (self.source / "src/fixture.py").write_text("# changed source\n")
        with self.assertRaisesRegex(ValueError, "bound file changed"):
            d.run(self.output)

    def test_completed_and_interrupted_diagnostics_are_never_repeated(self):
        self.fixture()
        d.plan(self.original, self.output)
        planned = c.checked(self.output / "plan.json")
        complete = c.isolated.unknown("worker_exit", "constructed retained diagnostic failure")
        for key in ("a", "b"):
            c.start_attempt(self.output, d.PHASE, key, planned["jobs"][key])
        c.end_attempt(self.output, d.PHASE, "a", planned["jobs"]["a"],
                      {"symbolic": complete, "export": None}, [])
        completed_path = c.attempt_paths(self.output, d.PHASE, "a")[1]
        original_bytes = completed_path.read_bytes()
        with patch.object(audit, "process", side_effect=AssertionError("no old attempt may launch")):
            d.run(self.output, resume=True)
            d.run(self.output, resume=True)
        self.assertEqual(completed_path.read_bytes(), original_bytes)
        _, interrupted = c.existing_attempt(self.output, d.PHASE, "b", planned["jobs"]["b"])
        self.assertEqual(interrupted["symbolic"]["status"], "not_scored")
        summary = c.read_json(self.output / "summary.json")
        self.assertEqual(summary["original_qualification"], "NOT_QUALIFIED")
        self.assertEqual(summary["diagnostic_only"], True)
        self.assertEqual(summary["unique_jobs"], 2)

    @unittest.skipUnless(os.environ.get("ERBENCH_CONFIRMATION_AUTHOR_SOURCE"), "optional pinned author source not supplied")
    def test_two_constructed_jobs_use_real_author_without_changing_original(self):
        self.runtime_patch.stop()
        self.identity = c.runtime_identity()
        self.source = Path(os.environ["ERBENCH_CONFIRMATION_AUTHOR_SOURCE"]).resolve()
        c.isolated.upstream_files(self.source, c.LEGACY / "initial-source-manifest.json")
        matrix = bytearray(struct.pack(">ii", 5, 1))
        for x in (-2., -1., 0., 1., 2.):
            matrix.extend(struct.pack(">dd", x, x + 1))
        self.fixture(matrix)
        original_files = c.directory_files(self.original)
        d.plan(self.original, self.output)
        summary = d.run(self.output)
        self.assertEqual(summary["unique_jobs"], 2)
        self.assertEqual(summary["arms"]["translated"]["diagnostic_bounded_recovery"], 2)
        self.assertEqual(summary["arms"]["translated"]["diagnostic_identity"], 2)
        self.assertEqual(summary["arms"]["translated"]["original_recovery_unknown"], 2)
        self.assertEqual(summary["original_qualification"], "NOT_QUALIFIED")
        self.assertTrue(summary["diagnostic_only"])
        self.assertEqual(c.directory_files(self.original), original_files)
        self.assertEqual(audit.verify_final(self.output)["qualification"], "DIAGNOSTIC_ONLY")


if __name__ == "__main__":
    unittest.main()
