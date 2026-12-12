"""Anonymous controls only: these tests never read the confirmation panel."""
import copy
import json
import os
from pathlib import Path
import signal
import struct
import subprocess
import sys
import tempfile
import time
import unittest
from unittest.mock import patch

import confirmation as c
import confirmation_audit as audit
import confirmation_metrics as metrics
import numpy as np


class Receipts(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.work = Path(self.temp.name)
        self.request = {"fixture": "anonymous", "sha256": "a" * 64}

    def tearDown(self):
        self.temp.cleanup()

    def test_complete_resume_is_immutable_and_changed_request_rejected(self):
        c.start_attempt(self.work, "fixture", "a", self.request)
        artifact = self.work / "values.bin"
        artifact.write_bytes(b"anonymous values")
        c.end_attempt(self.work, "fixture", "a", self.request, {"value": 7}, [artifact])
        before = {str(p): (p.stat().st_mtime_ns, c.sha(p)) for p in self.work.rglob("*") if p.is_file()}
        for _ in range(2):
            self.assertEqual(c.existing_attempt(self.work, "fixture", "a", self.request), ("complete", {"value": 7}))
        self.assertEqual(before, {str(p): (p.stat().st_mtime_ns, c.sha(p)) for p in self.work.rglob("*") if p.is_file()})
        with self.assertRaises(ValueError):
            c.existing_attempt(self.work, "fixture", "a", {**self.request, "fixture": "changed"})
        artifact.write_bytes(b"tampered")
        with self.assertRaises(ValueError):
            c.existing_attempt(self.work, "fixture", "a", self.request)

    def test_corrupt_missing_and_extra_receipts_fail_closed(self):
        c.start_attempt(self.work, "fixture", "a", self.request)
        c.end_attempt(self.work, "fixture", "a", self.request, {}, [])
        start, end = c.attempt_paths(self.work, "fixture", "a")
        data = end.read_bytes()
        end.write_text('{"payload":{},"sha256":"bad"}')
        with self.assertRaises(ValueError):
            c.existing_attempt(self.work, "fixture", "a", self.request)
        end.write_bytes(data)
        start.unlink()
        with self.assertRaises(ValueError):
            c.existing_attempt(self.work, "fixture", "a", self.request)
        with self.assertRaises(ValueError):
            c.progress_inventory(self.work, "fixture", ["a"], complete=True)
        c.start_attempt(self.work, "fixture", "a", self.request)
        (end.parent / "stranger.json").write_text("{}")
        with self.assertRaises(ValueError):
            c.progress_inventory(self.work, "fixture", ["a"])

    def test_pending_before_or_after_link_is_archived_never_promoted(self):
        c.start_attempt(self.work, "fixture", "a", self.request)
        start, _ = c.attempt_paths(self.work, "fixture", "a")
        before = start.stat().st_mtime_ns, c.sha(start)
        linked = start.parent / ".pending-a.json-linked"
        linked.hardlink_to(start)
        (start.parent / ".pending-b.json-uncommitted").write_text("incomplete")
        with c.work_lock(self.work):
            c.progress_inventory(self.work, "fixture", ["a", "b"])
            self.assertEqual(c.existing_attempt(self.work, "fixture", "a", self.request), ("interrupted", None))
            self.assertEqual(c.existing_attempt(self.work, "fixture", "b", self.request), ("new", None))
        self.assertEqual(before, (start.stat().st_mtime_ns, c.sha(start)))
        self.assertEqual(len([p for p in (self.work / "unpublished-atomic-artifacts").rglob("*") if p.is_file()]), 2)

    def test_second_crash_during_failed_fit_recording_never_refits(self):
        key, arm = "anonymous-control", "translated"
        c.json_once(self.work / "panel.json", {"fixture": True})
        run = {"runtime_sha256": "b" * 64}
        entry = {"generation_status": "ok", "train_sha256": "c" * 64}
        request = c.fit_request(run, self.work, arm, key, entry)
        c.start_attempt(self.work, "fit", arm + "--" + key, request)
        other = c.fit_request(run, self.work, "submitted-joint", key, entry)
        c.start_attempt(self.work, "fit", "submitted-joint--" + key, other)
        trace = c.model_paths(self.work, arm, key)[1]
        c.json_once(trace, {"partially_written_model": True})
        c.preserve_partial(self.work, "fit", arm + "--" + key, [trace])
        c.json_once(trace, {"first_interrupted_failure_record": True})
        with patch.object(c, "worker_type") as factory:
            factory.return_value.side_effect = AssertionError("must never launch a fit on resume")
            c.fit_block(self.work, run, {}, 0, [key], {key: entry}, 0)
            factory.return_value.assert_not_called()
        state, row = c.existing_attempt(self.work, "fit", arm + "--" + key, request)
        self.assertEqual((state, row["status"]), ("complete", "error"))
        archives = [p for p in (self.work / "interrupted-artifacts/fit" / (arm + "--" + key)).rglob("*") if p.is_file()]
        self.assertEqual(len(archives), 2)
        self.assertEqual({c.read_json(p).popitem()[0] for p in archives}, {"partially_written_model", "first_interrupted_failure_record"})

    def test_partial_archive_same_bytes_idempotent(self):
        path = self.work / "partial"
        path.write_bytes(b"x")
        first = c.preserve_partial(self.work, "phase", "key", [path])
        path.write_bytes(b"x")
        second = c.preserve_partial(self.work, "phase", "key", [path])
        self.assertEqual(first, second)
        self.assertFalse(path.exists())

    def test_final_inventory_rejects_change_and_extra_file(self):
        c.json_once(self.work / "a.json", {"known": True})
        c.receipt(self.work / "complete.json", {"files": c.tracked_files(self.work, audit.final_paths(self.work)), "qualification": "NOT_QUALIFIED"})
        self.assertEqual(audit.verify_final(self.work)["qualification"], "NOT_QUALIFIED")
        pending = self.work / ".pending-complete.json-linked"
        pending.hardlink_to(self.work / "complete.json")
        with c.work_lock(self.work):
            audit.verify_final(self.work)
        (self.work / "extra").write_bytes(b"extra")
        with self.assertRaises(ValueError):
            audit.verify_final(self.work)


class Processes(unittest.TestCase):
    def run_child(self, code, deadline=2):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            request = {"settings": {"deadline_seconds": deadline}}
            result = base / "result.json"
            setup = "import sys;sys.path.insert(0," + repr(str(c.HERE)) + ");import confirmation as c;from pathlib import Path;out=Path(" + repr(str(result)) + ");"
            return audit.bounded_process([sys.executable, "-B", "-c", setup + code], request, result, base / "log", True)

    def test_success_and_crash_are_independent(self):
        request = {"settings": {"deadline_seconds": 2}}
        value = {"status": "ok", "recovery": 1, "relation": "identity", "export_extrapolation": 1,
                 "converted_expression": "x1", "diagnostic": ""}
        success = self.run_child("c.receipt(out," + repr({"request_sha256": c.digest(request), "result": value}) + ")")
        crash = self.run_child("import os;os._exit(9)")
        self.assertEqual(success["recovery"], 1)
        self.assertEqual((crash["status"], crash["exit_code"], crash["recovery"]), ("worker_exit", 9, "UNKNOWN"))

    def test_hang_missing_and_corrupt_result_are_unknown(self):
        hang = self.run_child("import time;time.sleep(10)", .1)
        self.assertEqual((hang["status"], hang["signal"], hang["recovery"]), ("hard_timeout", signal.SIGKILL, "UNKNOWN"))
        self.assertEqual(self.run_child("pass")["status"], "missing_worker_result")
        self.assertEqual(self.run_child("out.write_text('{}')")["status"], "invalid_worker_result")

    @unittest.skipUnless(sys.platform == "linux", "Linux fork and parent-death guard")
    def test_fork_child_terminate_preserves_guarded_parent(self):
        code = f"""
import json
import multiprocessing
import os
import signal
import sys
sys.path.insert(0, {str(c.HERE)!r})
import confirmation as c
c.parent_guard(os.getppid(), True)
context = multiprocessing.get_context("fork")
receiver, sender = context.Pipe(duplex=False)

def wait_for_termination(ready):
    ready.send({{"pid": os.getpid(), "group": os.getpgrp()}})
    ready.close()
    while True:
        signal.pause()

child = context.Process(target=wait_for_termination, args=(sender,))
child.start()
sender.close()
try:
    if not receiver.poll(3):
        raise RuntimeError("forked control child did not become ready")
    identity = receiver.recv()
    child.terminate()
    child.join(3)
    if child.is_alive():
        raise RuntimeError("forked control child ignored SIGTERM")
    print(json.dumps({{"child_exit": child.exitcode, "child_pid": identity["pid"],
        "child_group": identity["group"], "guard_pid": os.getpid(),
        "guard_group": os.getpgrp(), "guard_survived": True}}), flush=True)
finally:
    if child.is_alive():
        child.kill()
    child.join(3)
    receiver.close()
"""
        worker = subprocess.Popen([sys.executable, "-B", "-c", code], stdout=subprocess.PIPE,
                                  stderr=subprocess.PIPE, text=True, start_new_session=True)
        try:
            stdout, stderr = worker.communicate(timeout=10)
        finally:
            audit.kill_group(worker)
        self.assertEqual(worker.returncode, 0, stderr)
        result = json.loads(stdout)
        self.assertEqual(result["child_exit"], -signal.SIGTERM)
        self.assertTrue(result["guard_survived"])
        self.assertEqual(result["guard_pid"], result["guard_group"])
        self.assertEqual(result["child_group"], result["guard_group"])
        self.assertNotEqual(result["child_pid"], result["guard_pid"])

    @unittest.skipUnless(sys.platform == "linux", "Linux fork and parent-death guard")
    def test_parent_death_kills_guard_and_fork_descendant(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            pidfile, ready = base / "guard", base / "descendant"
            guard_code = f"""
import json
import multiprocessing
import os
import signal
import sys
from pathlib import Path
sys.path.insert(0, {str(c.HERE)!r})
import confirmation as c
c.parent_guard(int(sys.argv[1]), True)

def wait_for_group_cleanup():
    rendezvous = Path({str(ready)!r})
    pending = rendezvous.with_name(rendezvous.name + ".pending")
    pending.write_text(json.dumps({{"pid": os.getpid(), "group": os.getpgrp()}}))
    pending.replace(rendezvous)
    while True:
        signal.pause()

child = multiprocessing.get_context("fork").Process(target=wait_for_group_cleanup)
child.start()
child.join()
"""
            parent_code = f"""
import os
import subprocess
import sys
import time
from pathlib import Path
p = subprocess.Popen([sys.executable, "-B", "-c", {guard_code!r}, str(os.getpid())],
                     start_new_session=True)
rendezvous = Path({str(pidfile)!r})
pending = rendezvous.with_name(rendezvous.name + ".pending")
pending.write_text(str(p.pid))
pending.replace(rendezvous)
time.sleep(30)
"""
            parent = subprocess.Popen([sys.executable, "-B", "-c", parent_code], start_new_session=True)
            guard = None
            try:
                deadline = time.monotonic() + 3
                while (not ready.exists() or not pidfile.exists()) and time.monotonic() < deadline:
                    time.sleep(.01)
                self.assertTrue(ready.exists() and pidfile.exists(), "guard and descendant did not become ready")
                guard = int(pidfile.read_text())
                descendant = json.loads(ready.read_text())
                self.assertEqual(descendant["group"], guard)
                self.assertNotEqual(descendant["pid"], guard)
                parent.kill()
                parent.wait(timeout=3)
                for pid in (guard, descendant["pid"]):
                    deadline = time.monotonic() + 3
                    while time.monotonic() < deadline:
                        status = Path("/proc") / str(pid) / "stat"
                        try:
                            stopped = status.read_text().rsplit(") ", 1)[1].split()[0] == "Z"
                        except (FileNotFoundError, ProcessLookupError):
                            stopped = True
                        if stopped:
                            break
                        time.sleep(.01)
                    else:
                        self.fail("guard or fork descendant survived coordinator death")
            finally:
                if parent.poll() is None:
                    parent.kill()
                parent.wait(timeout=3)
                if guard is None and pidfile.exists():
                    guard = int(pidfile.read_text())
                if guard is not None:
                    try:
                        os.killpg(guard, signal.SIGKILL)
                    except ProcessLookupError:
                        pass

    def test_parent_death_kills_guarded_child(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            pidfile, ready = base / "child", base / "ready"
            child_code = "import sys,os,time;sys.path.insert(0," + repr(str(c.HERE)) + ");import confirmation as c;c.parent_guard(int(sys.argv[1]),True);open(" + repr(str(ready)) + ",'w').write('ready');time.sleep(30)"
            parent_code = "import subprocess,sys,os,time;p=subprocess.Popen([sys.executable,'-B','-c'," + repr(child_code) + ",str(os.getpid())],start_new_session=True);open(" + repr(str(pidfile)) + ",'w').write(str(p.pid));time.sleep(30)"
            parent = subprocess.Popen([sys.executable, "-B", "-c", parent_code])
            try:
                deadline = time.monotonic() + 3
                while not ready.exists() and time.monotonic() < deadline:
                    time.sleep(.01)
                self.assertTrue(ready.exists())
                child = int(pidfile.read_text())
                parent.kill()
                parent.wait()
                deadline = time.monotonic() + 3
                while time.monotonic() < deadline:
                    status = Path("/proc") / str(child) / "stat"
                    if not status.exists() or status.read_text().split()[2] == "Z":
                        break
                    time.sleep(.01)
                else:
                    self.fail("guarded child remained alive after coordinator death")
            finally:
                if parent.poll() is None:
                    parent.kill()
                parent.wait()


class Numerical(unittest.TestCase):
    def test_nonfinite_and_finite_extreme_are_distinct(self):
        train = np.array([-1., 0., 1.])
        extreme = metrics.measured_vector(np.array([1e200, 1e200]), np.zeros(2), train)
        self.assertEqual((extreme["observed_nonfinite"], extreme["extreme"], extreme["scaled_rmse"]), (0, 1, 1e200))
        failed = metrics.measured_vector(np.array([np.nan, np.inf]), np.zeros(2), train)
        self.assertEqual((failed["observed_nonfinite_points"], failed["numerical"], failed["scaled_rmse"]), (2, 0, float("inf")))
        self.assertEqual(metrics.measured_vector(np.array([1e-8, 1. + 1e-7]), np.array([0., 1.]), train)["numerical"], 1)

    def test_infinite_tail_is_inconclusive_and_retained(self):
        self.assertEqual(metrics.tail_gate(float("inf"), float("inf")), "inconclusive")
        self.assertEqual(metrics.tail_gate(float("inf"), 1), "pass")
        self.assertEqual(metrics.tail_gate(1, float("inf")), "fail")
        self.assertEqual(metrics.quantile([0] * 760 + [float("inf")] * 8, .99), float("inf"))

    def test_family_resampling_and_native_process_regression_gate(self):
        rows = []
        for arm in c.ARMS:
            for i in range(768):
                row = {"id": "anonymous-" + str(i), "family": "family-" + str(i // 3), "solver": arm,
                    "numerical": int(i < (150 if arm == "translated" else 75)), "scaled_rmse": 0 if i < 75 else 1,
                    "fit_status": "ok", "native_process_status": "error" if arm == "translated" and 700 <= i < 704 else "ok",
                    "generation_status": "ok"}
                row.update({key: 0 for key in ("nonfinite", "observed_nonfinite", "observed_nonfinite_points", "missing_prediction",
                                             "extreme", "availability", "rmse_overflow_with_finite_predictions")})
                rows.append(row)
        result = metrics.summarize_numerical(rows)
        self.assertEqual(result["comparison"]["families"], 256)
        self.assertGreater(result["comparison"]["cluster_ci95"][0], 0)
        self.assertEqual(result["comparison"]["risk_gates"]["process_failures"], "pass")
        self.assertEqual(result["comparison"]["risk_gates"]["native_process_failures"], "fail")
        self.assertFalse(result["comparison"]["numerical_gates_pass"])
        rows[0]["family"] = "other-family"
        with self.assertRaises(ValueError):
            metrics.summarize_numerical(rows)

    def test_unknown_successful_model_blocks_but_failed_fit_is_not_applicable(self):
        valid = {"solver": "translated", "symbolic_applicable": 1, "recovery": 0, "relation": "unconfirmed", "export_numerical": 0,
                 "native_missing": "0", "comparable": 1, "decision_disagreement": 0,
                 "export_kind": "real", "finite_mask_disagreements": 0}
        failed = {**valid, "symbolic_applicable": 0, "recovery": "UNKNOWN", "relation": "UNKNOWN",
                  "export_numerical": "UNKNOWN", "native_missing": "1", "comparable": 0, "decision_disagreement": "UNKNOWN"}
        self.assertTrue(all(audit.additional_gates([valid, failed], 0).values()))
        unknown = {**valid, "recovery": "UNKNOWN"}
        self.assertFalse(audit.additional_gates([unknown], 0)["symbolic_complete"])
        self.assertFalse(audit.additional_gates([{**valid, "decision_disagreement": 1}], 0)["export_decisions_agree"])
        self.assertFalse(audit.additional_gates([valid], 1)["target_replacement_audit_complete"])
        self.assertFalse(audit.additional_gates([{**valid, "finite_mask_disagreements": 1}], 0)["export_real_and_finite_masks_agree"])
        self.assertFalse(audit.additional_gates([{**valid, "export_kind": "complex"}], 0)["export_real_and_finite_masks_agree"])
        historical = {**unknown, "solver": "submitted-joint", "export_kind": "complex", "decision_disagreement": 1}
        self.assertTrue(all(audit.additional_gates([valid, historical], 0).values()))


class Freeze(unittest.TestCase):
    def test_java_environment_injection_is_rejected_before_runtime_loading(self):
        with patch.dict(os.environ, {"JAVA_TOOL_OPTIONS": "-javaagent:anonymous-test"}):
            with self.assertRaisesRegex(ValueError, "injection"):
                c.runtime_identity()

    def test_export_component_remains_available_after_later_symbolic_failure(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            request = {"export_directory": str(base), "fixture": "anonymous"}
            vector = base / "prediction.bin"
            vector.write_bytes(struct.pack(">idd", 2, 0., 1.))
            c.receipt(base / "complete.json", {"schema": c.SCHEMA + "/export-component",
                "request_sha256": c.digest(request), "expression": "x1", "numerical": 1,
                "kind": "real", "count": 2, "vector_sha256": c.sha(vector)})
            failed = c.isolated.unknown("worker_exit", "constructed subsequent symbolic crash")
            self.assertEqual(failed["recovery"], "UNKNOWN")
            self.assertEqual(audit.export_component(request)["numerical"], 1)
            vector.write_bytes(struct.pack(">idd", 2, 0., 2.))
            with self.assertRaises(ValueError):
                audit.export_component(request)

    def test_source_or_matrix_change_rejected_before_diagnostic(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "input"
            path.write_bytes(b"original anonymous input")
            request = {"code_files": {str(path): c.sha(path)}, "matrices": {"training": {"path": str(path), "sha256": c.sha(path)}}}
            audit.check_inputs(request)
            path.write_bytes(b"changed")
            with self.assertRaises(ValueError):
                audit.check_inputs(request)

    def test_publication_gate_cannot_be_replaced_by_membership_or_plan(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            runtime = base / "runtime.json"
            runtime.write_text("anonymous freeze fixture")
            attestation = base / "publication.json"
            frozen = {"harness_commit": "a" * 40, "publication_code": {"anonymous.py": "b" * 64}}
            value = {"schema": c.SCHEMA + "/publication", "repository": "carstenartur/Regelsuche", "pull_request": 1667,
                "verified_remote": False, "published_commit": "c" * 40, "harness_commit": "a" * 40,
                "runtime_sha256": c.sha(runtime), "code_files": frozen["publication_code"],
                "runtime_repository_path": "anonymous-runtime.json", "verified_at_utc": "constructed fixture"}
            c.receipt(attestation, value)
            with self.assertRaises(ValueError):
                c.verify_publication(attestation, runtime, frozen)
            attestation.unlink()
            value["verified_remote"] = True
            c.receipt(attestation, value)
            c.verify_publication(attestation, runtime, frozen)
            runtime.write_text("changed")
            with self.assertRaises(ValueError):
                c.verify_publication(attestation, runtime, frozen)


@unittest.skipUnless(os.environ.get("ERBENCH_CONFIRMATION_AUTHOR_SOURCE"), "optional pinned author source not supplied")
class PinnedAuthor(unittest.TestCase):
    def test_anonymous_linear_identity_and_unmodified_target_audit(self):
        source = Path(os.environ["ERBENCH_CONFIRMATION_AUTHOR_SOURCE"]).resolve()
        c.isolated.upstream_files(source, c.LEGACY / "initial-source-manifest.json")
        with tempfile.TemporaryDirectory() as temporary:
            work = Path(temporary)
            path = work / "anonymous.bin"
            x = np.array([[-2.], [-1.], [0.], [1.], [2.]])
            from prepare import save_matrix
            save_matrix(path, x, x[:, 0] + 1)
            entry = {"task": "anonymous-linear-control", "family": "constructed-only", "seed": 0, "expression": "x_0 + 1"}
            info = {"path": str(path), "sha256": c.sha(path)}
            request = {"source": str(source), "settings": {"memory_mib": 768, "deadline_seconds": 30},
                "code_files": audit.code_files({"source": str(source)}), "matrices": {"training": info, "external": info},
                "job": {"matrix": info, "expression": "x_0 + 1", "entry": entry}, "entry": entry,
                "export_directory": str(work / "export")}
            result = audit.process(request, work / "symbolic", "_symbolic")
            self.assertEqual(result["status"], "ok", result)
            self.assertEqual((result["recovery"], result["relation"], result["export_extrapolation"]), (1, "identity", 1))
            component = audit.export_component(request)
            self.assertEqual((component["numerical"], component["kind"]), (1, "real"))
            np.testing.assert_array_equal(metrics.vector(work / "export/prediction.bin", 5), x[:, 0] + 1)
            target = audit.process(request, work / "replacement", "_replacements")
            self.assertEqual(target["status"], "ok", target)
            self.assertEqual(target["counts"]["training"]["source_nonfinite_points"], 0)
            self.assertEqual(target["counts"]["external"]["source_nonfinite_points"], 0)


if __name__ == "__main__":
    unittest.main()
