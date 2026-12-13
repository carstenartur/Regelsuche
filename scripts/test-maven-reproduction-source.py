#!/usr/bin/env python3
"""Finite negative controls for the Maven commit witness and reused pilot XML."""

import base64
import copy
import importlib.util
import io
import os
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import unittest

from maven_reproduction_source import verify_archive, verify_directory, verify_registration


def git(root, *arguments):
    return subprocess.check_output(["git", "-C", str(root), *arguments], stderr=subprocess.PIPE)


class SourceWitnessTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name) / "source"
        self.root.mkdir()
        git(self.root, "init", "--initial-branch=main")
        git(self.root, "config", "user.name", "Maven source control")
        git(self.root, "config", "user.email", "source-control@invalid.example")
        (self.root / "nested").mkdir()
        (self.root / "nested/file.txt").write_bytes(b"original\0binary\n")
        (self.root / "nested.txt").write_bytes(b"tree sort control\n")
        git(self.root, "add", ".")
        git(self.root, "commit", "-m", "source witness fixture")
        self.revision = git(self.root, "rev-parse", "HEAD").decode().strip()
        rows = []
        for item in git(self.root, "ls-tree", "-rz", "HEAD").split(b"\0"):
            if not item:
                continue
            header, name = item.split(b"\t", 1)
            mode, kind, blob = header.decode().split()
            self.assertEqual("blob", kind)
            rows.append({"path": name.decode(), "mode": int(mode, 8), "blob": blob})
        self.value = {"schema": "regelsuche.quality.source-tree/v1", "revision": self.revision,
                      "commit": base64.b64encode(git(self.root, "cat-file", "commit", "HEAD")).decode(), "members": rows}

    def test_real_git_commit_tree_and_changed_source_are_independent_authorities(self):
        self.assertEqual(self.revision, verify_registration(self.value)[0])
        self.assertEqual(2, len(verify_directory(self.root, self.value, self.revision)))
        (self.root / "nested/file.txt").write_bytes(b"changed\n")
        with self.assertRaisesRegex(ValueError, "bytes differ"):
            verify_directory(self.root, self.value, self.revision)

    def test_forged_revision_blob_membership_and_mode_fail_closed(self):
        mutations = (
            lambda v: v.update(revision="0" * 40),
            lambda v: v["members"].pop(),
            lambda v: v["members"][0].update(blob="0" * 40),
            lambda v: v["members"][0].update(path="../outside"),
            lambda v: v["members"][0].update(mode=0o120000),
        )
        for mutation in mutations:
            value = copy.deepcopy(self.value)
            mutation(value)
            with self.assertRaises(ValueError):
                verify_registration(value)

    def test_symlink_and_executable_substitution_cannot_satisfy_source_membership(self):
        file = self.root / "nested/file.txt"
        file.chmod(0o755)
        with self.assertRaisesRegex(ValueError, "mode differs"):
            verify_directory(self.root, self.value, self.revision)
        file.chmod(0o644)
        alias = self.root.parent / "alias"
        alias.symlink_to(self.root, target_is_directory=True)
        with self.assertRaisesRegex(ValueError, "symbolic"):
            verify_directory(alias, self.value, self.revision)

    def test_archive_omission_mutation_and_traversal_are_rejected(self):
        for fault in (None, "omit", "change", "traversal", "extra directory"):
            buffer = io.BytesIO()
            with tarfile.open(fileobj=buffer, mode="w") as archive:
                for index, row in enumerate(self.value["members"]):
                    if fault == "omit" and index == 0:
                        continue
                    data = (self.root / row["path"]).read_bytes()
                    if fault == "change" and index == 0:
                        data += b"changed"
                    member = tarfile.TarInfo("regelsuche-source/" + row["path"])
                    member.size, member.mode = len(data), row["mode"] & 0o777
                    archive.addfile(member, io.BytesIO(data))
                if fault == "traversal":
                    member = tarfile.TarInfo("regelsuche-source/../../outside")
                    member.type = tarfile.DIRTYPE
                    archive.addfile(member)
                if fault == "extra directory":
                    member = tarfile.TarInfo("regelsuche-source/unregistered-directory")
                    member.type = tarfile.DIRTYPE
                    archive.addfile(member)
            buffer.seek(0)
            with tarfile.open(fileobj=buffer) as archive:
                if fault is None:
                    verify_archive(archive, self.value, self.revision)
                else:
                    with self.assertRaises(ValueError):
                        verify_archive(archive, self.value, self.revision)


class ReusedPilotReportsTest(unittest.TestCase):
    def test_maven_names_pass_but_missing_skipped_failed_or_nested_execution_fail(self):
        path = Path(__file__).with_name("run-discovery-challenge-development-pilots.py")
        spec = importlib.util.spec_from_file_location("maven_pilot_controls", path)
        module = importlib.util.module_from_spec(spec)
        sys.modules[spec.name] = module
        spec.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for pilot in module.PILOTS[:2]:
                report = root / module.maven_report(pilot)
                report.parent.mkdir(parents=True)
                expected_class = pilot.report.stem.removeprefix("TEST-")
                methods = "".join(f'<testcase classname="{expected_class}" name="{name.removesuffix("()")}"/>'
                                  for name in pilot.expected_methods)
                report.write_text(f'<testsuite failures="0" errors="0" skipped="0">{methods}</testsuite>')
                self.assertEqual("PASSED", module.run_pilot(root, pilot, True, "maven")["outcome"])
                with self.assertRaisesRegex(RuntimeError, "nested"):
                    module.run_pilot(root, pilot, False, "maven")
                for content in ('<testsuite/>', f'<testsuite skipped="1">{methods}</testsuite>',
                                f'<testsuite failures="1">{methods}</testsuite>', f'<testsuite errors="1">{methods}</testsuite>',
                                f'<testsuite>{methods.replace(expected_class, "wrong.SameNamedMethod")}</testsuite>',
                                f'<testsuite>{methods.replace("/>", "><skipped/></testcase>")}</testsuite>'):
                    report.write_text(content)
                    with self.assertRaisesRegex(RuntimeError, "incomplete"):
                        module.run_pilot(root, pilot, True, "maven")
                report.unlink()
                with self.assertRaisesRegex(RuntimeError, "no JUnit XML"):
                    module.run_pilot(root, pilot, True, "maven")


if __name__ == "__main__":
    unittest.main()
