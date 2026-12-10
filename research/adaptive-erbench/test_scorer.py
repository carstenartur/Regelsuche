"""Bookkeeping regressions use fabricated rows and no ERBench reference labels."""
from copy import deepcopy
import hashlib
import io
import json
from pathlib import Path
import struct
import tempfile
import tarfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import numpy as np

import evaluate
from pack import audit, runtime_source_hashes, scoring_members, verify_correction, verify_runtime_sources
from study import ARMS, sha


class ScoreBookkeepingTest(unittest.TestCase):
    def test_existing_fit_diagnostic_is_kept_for_noise_and_symbolic_rows(self):
        row = dict(id="0" * 24, train_sha256="fixture", status="timeout", expression="",
                   selected_rank="", complexity="", parameters="", diagnostic="fit timeout fixture")
        fits = {arm: dict(row, solver=arm) for arm in ARMS}
        entry = dict(task="constructed", family="fixture", seed=1, train_sha256="fixture")
        with patch.dict("sys.modules", {"metrics": SimpleNamespace(recovery=None)}), \
             patch.object(evaluate, "matrix", return_value=(np.zeros((2, 1)), np.zeros(2))), \
             patch.object(evaluate, "candidate_rows", return_value=[]):
            for symbolic in (False, True):
                with self.subTest(symbolic=symbolic):
                    entry["expression"] = "0" if symbolic else None
                    results, _ = evaluate.evaluate_draw((Path("unused"), row["id"], entry, fits, {"status": "error"}))
                    for result in results:
                        self.assertEqual("fit timeout fixture", result["fit_diagnostic"])
                        self.assertEqual("", result["diagnostic"])
                        self.assertEqual("timeout", result["fit_status"])
                        self.assertEqual(0, result["numerical"])
        self.assertEqual("fit timeout fixture", fits["shared"]["diagnostic"])

    def test_large_finite_training_values_do_not_hide_extreme_error(self):
        row = dict(id="0" * 24, train_sha256="fixture", status="ok", expression="0",
                   selected_rank="1", complexity="1", parameters="0", diagnostic="")
        fits = {arm: dict(row, solver=arm) for arm in ARMS}
        entry = dict(task="constructed", family="fixture", seed=1, train_sha256="fixture", expression=None)
        candidate = dict(expression="0", selected="1")
        native = dict(status="ok", strict="0", nonfinite="0", source="portable_tree")
        def matrix(path):
            size = 2 if "train" in path.parts else 1
            return np.zeros((size, 1)), np.full(size, 1e308)
        with tempfile.TemporaryDirectory() as directory:
            work = Path(directory)
            for arm in ARMS:
                target = work / "native" / arm
                target.mkdir(parents=True)
                (target / (row["id"] + ".tsv")).touch()
                (target / (row["id"] + ".selected.bin")).write_bytes(struct.pack(">id", 1, 0.))
            with patch.dict("sys.modules", {"metrics": SimpleNamespace(recovery=None)}), \
                 patch.object(evaluate, "matrix", side_effect=matrix), \
                 patch.object(evaluate, "candidate_rows", return_value=[candidate]), \
                 patch.object(evaluate, "read_table", return_value=[native]):
                results, _ = evaluate.evaluate_draw((work, row["id"], entry, fits, {"status": "ok"}))
            for result in results:
                self.assertEqual(0, result["numerical"])
                self.assertEqual(1, result["extreme"])
                self.assertEqual(float("inf"), result["scaled_rmse"])

    def test_correction_hashes_and_original_binding_are_checked(self):
        hashes = {"scorer-correction/original.py": "old", "scorer-correction/evaluate.py": "new",
                  "scorer-correction/failure.log": "failure"}
        record = dict(schema=1, source_freeze_sha256="source", original_evaluator_source_path="frozen/evaluate.py",
                      original_evaluator="scorer-correction/original.py", original_evaluator_sha256="old",
                      corrected_evaluator="scorer-correction/evaluate.py", corrected_evaluator_sha256="new",
                      original_failed_log="scorer-correction/failure.log", files=hashes.copy())
        source = {"files": {"frozen/evaluate.py": "old"}}
        verify_correction(record, hashes, source, "source")
        with self.assertRaisesRegex(ValueError, "evidence changed"):
            verify_correction(record, dict(hashes, **{"scorer-correction/evaluate.py": "tampered"}), source, "source")
        changed = deepcopy(record)
        changed["original_evaluator_sha256"] = "different original"
        with self.assertRaisesRegex(ValueError, "frozen original evaluator"):
            verify_correction(changed, hashes, source, "source")

    def test_corrected_from_start_runtime_needs_no_correction(self):
        runtime = runtime_source_hashes()
        source = {"files": {"/frozen/" + name: digest for name, digest in runtime.items()}}
        verify_runtime_sources(runtime, source)
        changed = dict(runtime)
        changed["scripts/erbench/score.py"] = "tampered historical scorer"
        with self.assertRaisesRegex(ValueError, "without a matching reviewed correction"):
            verify_runtime_sources(changed, source)

    def test_post_freeze_changes_require_each_corrected_runtime_file(self):
        runtime = runtime_source_hashes()
        source = {"files": {"/frozen/" + name: digest for name, digest in runtime.items()}}
        changed = dict(runtime)
        changed["docs/research/adaptive-erbench/evaluate.py"] = "reviewed evaluator"
        changed["docs/research/adaptive-erbench/pack.py"] = "reviewed packer"
        correction = {"files": {"scorer-correction/evaluate.py": "reviewed evaluator",
                                "scorer-correction/pack.py": "reviewed packer"}}
        verify_runtime_sources(changed, source, correction)
        del correction["files"]["scorer-correction/pack.py"]
        with self.assertRaisesRegex(ValueError, "without a matching reviewed correction"):
            verify_runtime_sources(changed, source, correction)


class ScoringInputIntegrityTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.work = Path(self.temporary.name)
        self.key = "0" * 24
        self.external = self.work / "panel/scoring" / (self.key + ".bin")
        self.external.parent.mkdir(parents=True)
        self.external.write_bytes(b"external fixture")
        (self.external.parent / "manifest.json").write_text("{}")
        (self.work / "frozen.json").write_text(json.dumps({"ids": [self.key]}))
        (self.work / "native").mkdir()
        (self.work / "native-status.tsv").write_text("fixture")
        (self.work / "native-frozen.json").write_text(json.dumps({"native-status.tsv": sha(self.work / "native-status.tsv")}))
        (self.work / "scorer-correction.json").write_text("{}")
        (self.work / "scoring-inputs.json").write_text(json.dumps(dict(
            bindings={name: sha(self.work / name) for name in ("frozen.json", "native-frozen.json", "scorer-correction.json")},
            runtime_sources=runtime_source_hashes(),
            files={str(p.relative_to(self.work)): sha(p) for p in self.external.parent.iterdir()})))

    def tearDown(self):
        self.temporary.cleanup()

    def test_external_matrix_change_is_rejected(self):
        scoring_members(self.work)
        self.external.write_bytes(b"changed external fixture")
        with self.assertRaisesRegex(ValueError, "scoring input changed"):
            scoring_members(self.work)

    def test_unlisted_native_evidence_is_rejected(self):
        scoring_members(self.work)
        (self.work / "native/extra.tsv").write_text("unlisted")
        with self.assertRaisesRegex(ValueError, "native evidence file set changed"):
            scoring_members(self.work)

    def test_portable_audit_rejects_missing_study_manifests(self):
        path = self.work / "incomplete.tar.xz"
        content = json.dumps({"schema": "adaptive-erbench-fit/v1", "evidence": {}}).encode()
        manifest = (hashlib.sha256(content).hexdigest() + "  frozen.json\n").encode()
        with tarfile.open(path, "w:xz") as archive:
            for name, data in (("frozen.json", content), ("contents.sha256", manifest)):
                info = tarfile.TarInfo(name)
                info.size = len(data)
                archive.addfile(info, io.BytesIO(data))
        with self.assertRaisesRegex(ValueError, "complete study archive requires"):
            audit(path)


if __name__ == "__main__":
    unittest.main()
