"""Behavioral tests using local Git repositories and ordinary binary files."""

import copy
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch


SCRIPT = Path(__file__).with_name("restore-historical-evidence.py")
SPEC = importlib.util.spec_from_file_location("restore_historical_evidence", SCRIPT)
RESTORE = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = RESTORE
SPEC.loader.exec_module(RESTORE)


class HistoricalEvidenceRestoreTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.repository = self.root / "repository"
        self.repository.mkdir()
        self.git("init", "--quiet")
        self.files = {
            "archives/erbench/run with spaces.tar.gz": b"\x1f\x8b\x00archive bytes, never extracted\x00\xff",
            "archives/erbench/empty.bin": b"",
            "archives/ai/history.zip": bytes(range(256)) * 600,
        }
        for relative, content in self.files.items():
            destination = self.repository / relative
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(content)
        self.git("add", "--", "archives")
        self.git("commit", "--quiet", "-m", "Historical evidence")
        self.commit = self.git("rev-parse", "HEAD").strip()
        self.manifest = {
            "schema": "regelsuche.archived-evidence/v1",
            "sourceCommit": self.commit,
            "entries": [{"group": "erbench" if "/erbench/" in relative else "ai-history",
                         "path": relative, "bytes": len(content),
                         "sha256": hashlib.sha256(content).hexdigest(),
                         "gitBlob": self.git("rev-parse", f"{self.commit}:{relative}").strip()}
                        for relative, content in self.files.items()],
            "totalBytes": sum(map(len, self.files.values())),
        }
        self.write_manifest(self.manifest)
        # Restoration must use commit objects, not the current worktree's bytes.
        for relative in self.files:
            (self.repository / relative).unlink()

    def git(self, *arguments):
        command = ["git", "-c", "core.hooksPath=" + os.devnull, "-c", "commit.gpgsign=false",
                   "-c", "user.name=Evidence fixture", "-c", "user.email=fixture@example.invalid",
                   "-C", str(self.repository), *arguments]
        return subprocess.run(command, shell=False, check=True, stdout=subprocess.PIPE,
                              stderr=subprocess.PIPE, text=True, env=RESTORE._git_environment()).stdout

    def write_manifest(self, document):
        path = self.repository / RESTORE.MANIFEST_PATH
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(document), encoding="utf-8")

    def assert_nothing_published(self, output):
        self.assertFalse(os.path.lexists(output))
        self.assertEqual([], list(output.parent.glob(".restore-historical-evidence-*")))

    def test_cli_restores_selected_group_and_all_exactly_from_history(self):
        distribution = self.root / "distribution"
        distributed_script = distribution / "scripts/maintenance" / SCRIPT.name
        distributed_script.parent.mkdir(parents=True)
        shutil.copyfile(SCRIPT, distributed_script)
        distributed_manifest = distribution / RESTORE.MANIFEST_PATH
        distributed_manifest.parent.mkdir(parents=True)
        distributed_manifest.write_text(json.dumps(self.manifest), encoding="utf-8")
        (self.repository / RESTORE.MANIFEST_PATH).unlink()
        self.assertFalse((distribution / ".git").exists())
        self.assertFalse((self.repository / RESTORE.MANIFEST_PATH).exists())
        for group in ("erbench", "ai-history", "all"):
            with self.subTest(group=group):
                output = self.root / "outputs" / group
                result = subprocess.run([sys.executable, str(distributed_script), "--repository", str(self.repository),
                                         "--group", group, "--output", str(output)],
                                        shell=False, capture_output=True, text=True)
                self.assertEqual(0, result.returncode, result.stderr)
                expected = {entry["path"] for entry in self.manifest["entries"]
                            if group == "all" or entry["group"] == group}
                actual = {str(path.relative_to(output).as_posix()) for path in output.rglob("*") if path.is_file()}
                self.assertEqual(expected, actual)
                self.assertFalse(any(path.is_symlink() for path in output.rglob("*")))
                for relative in expected:
                    self.assertEqual(self.files[relative], (output / relative).read_bytes())
                self.assertIn(self.commit, result.stdout)

    def test_wrong_digest_blob_or_length_never_publishes_partial_results(self):
        for field, value, message in (("sha256", "0" * 64, "SHA-256"),
                                      ("gitBlob", "0" * 40, "Git blob"),
                                      ("bytes", 1, "Byte length")):
            with self.subTest(field=field):
                document = copy.deepcopy(self.manifest)
                document["entries"][1][field] = value
                document["totalBytes"] = sum(entry["bytes"] for entry in document["entries"])
                self.write_manifest(document)
                output = self.root / field
                with self.assertRaisesRegex(RESTORE.RestoreError, message):
                    RESTORE.restore(self.repository, "all", output)
                self.assert_nothing_published(output)

    def test_rejects_unsafe_paths_and_duplicate_entries_before_restoring(self):
        for relative in ("../escape", "/absolute", "a/../escape", "a//b", "C:\\escape", "a/./b"):
            with self.subTest(path=relative):
                document = copy.deepcopy(self.manifest)
                document["entries"][0]["path"] = relative
                self.write_manifest(document)
                output = self.root / "invalid-path"
                with self.assertRaisesRegex(RESTORE.RestoreError, "relative path"):
                    RESTORE.restore(self.repository, "all", output)
                self.assert_nothing_published(output)
        document = copy.deepcopy(self.manifest)
        document["entries"].append(copy.deepcopy(document["entries"][0]))
        document["totalBytes"] += document["entries"][0]["bytes"]
        self.write_manifest(document)
        with self.assertRaisesRegex(RESTORE.RestoreError, "Duplicate manifest path"):
            RESTORE.restore(self.repository, "all", self.root / "duplicate")

    def test_validates_manifest_lengths_hashes_and_file_directory_conflicts(self):
        mutations = (
            lambda doc: doc.update(schema="other-schema"),
            lambda doc: doc.update(totalBytes=doc["totalBytes"] + 1),
            lambda doc: doc["entries"][0].update(bytes=True),
            lambda doc: doc["entries"][0].update(bytes=-1),
            lambda doc: doc["entries"][0].update(sha256="invalid"),
            lambda doc: doc["entries"][0].update(gitBlob="abc"),
            lambda doc: doc["entries"][0].update(group=[]),
            lambda doc: doc["entries"][0].update(path="archives"),
        )
        for index, mutate in enumerate(mutations):
            with self.subTest(case=index):
                document = copy.deepcopy(self.manifest)
                mutate(document)
                self.write_manifest(document)
                output = self.root / "invalid-manifest"
                with self.assertRaises(RESTORE.RestoreError):
                    RESTORE.restore(self.repository, "all", output)
                self.assert_nothing_published(output)
        path = self.repository / RESTORE.MANIFEST_PATH
        path.write_text('{"schema":"a","schema":"b"}', encoding="utf-8")
        with self.assertRaisesRegex(RESTORE.RestoreError, "Duplicate JSON key"):
            RESTORE.load_manifest(self.repository)

    def test_missing_commit_gives_explicit_fetch_instruction_without_output(self):
        missing = "f" * 40
        document = copy.deepcopy(self.manifest)
        document["sourceCommit"] = missing
        self.write_manifest(document)
        output = self.root / "missing"
        with self.assertRaisesRegex(RESTORE.RestoreError, f"git fetch --no-tags origin {missing}"):
            RESTORE.restore(self.repository, "all", output)
        self.assert_nothing_published(output)

    def test_existing_targets_are_unchanged_including_dangling_symlinks(self):
        for kind in ("file", "directory", "symlink"):
            with self.subTest(kind=kind):
                output = self.root / kind
                if kind == "file":
                    output.write_bytes(b"keep")
                elif kind == "directory":
                    output.mkdir()
                    (output / "keep").write_bytes(b"keep")
                else:
                    try:
                        output.symlink_to(self.root / "missing-target")
                    except (OSError, NotImplementedError):
                        self.skipTest("This platform does not permit creating the symlink fixture")
                before = output.lstat()
                with self.assertRaisesRegex(RESTORE.RestoreError, "already exists"):
                    RESTORE.restore(self.repository, "all", output)
                self.assertEqual(before.st_ino, output.lstat().st_ino)
                if kind == "file":
                    self.assertEqual(b"keep", output.read_bytes())
                elif kind == "directory":
                    self.assertEqual(["keep"], [path.name for path in output.iterdir()])
                    self.assertEqual(b"keep", (output / "keep").read_bytes())
                else:
                    self.assertTrue(output.is_symlink())

    def test_destination_created_during_verification_is_never_replaced(self):
        output = self.root / "racing-destination"
        original_publish = RESTORE._publish
        inode = []

        def create_destination_then_publish(staging, destination):
            destination.mkdir()
            inode.append(destination.stat().st_ino)
            original_publish(staging, destination)

        with patch.object(RESTORE, "_publish", side_effect=create_destination_then_publish):
            with self.assertRaisesRegex(RESTORE.RestoreError, "appeared during restoration"):
                RESTORE.restore(self.repository, "all", output)
        self.assertEqual(inode[0], output.stat().st_ino)
        self.assertEqual([], list(output.iterdir()))
        self.assertEqual([], list(self.root.glob(".restore-historical-evidence-*")))


if __name__ == "__main__":
    unittest.main()
