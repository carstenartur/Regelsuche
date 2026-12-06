import csv
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from oeis_prefix import integers, matches, published_row, read_catalog

SCRIPT = Path(__file__).with_name("oeis_prefix.py")


class OeisPrefixTest(unittest.TestCase):
    def test_all_alignments_exact_signs_and_offsets(self):
        huge = 10**80
        rows = [("A000001", -3, [-7, huge, -7, huge, 0]), ("A000002", 1, [0, -7, huge])]
        self.assertEqual(list(matches(rows, [-7, huge], None)),
                         [("A000001", -3, -3), ("A000001", -3, -1), ("A000002", 1, 2)])
        self.assertEqual(list(matches(rows, [-7, huge], -1)), [("A000001", -3, -1)])
        self.assertEqual(list(matches(rows, [7, huge], None)), [])
        self.assertEqual(list(matches(rows, [huge, 0], 200)), [])

    def test_excludes_retired_and_allocated_entries_in_bulk(self):
        for keyword in ["dead", "allocated", "dead,full"]:
            entry = f"%I A000002 example\n%K A000002 {keyword}\n".encode()
            self.assertIsNone(published_row("A000002", entry, None))

    def test_rejects_missing_terms_and_noninteger_input(self):
        for invalid in ["", ",1", "0,1,", "2.0", "1e10", "+", "1,,2"]:
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                integers(invalid)
        with self.assertRaises(ValueError):
            list(read_catalog(io.StringIO("id\toffset\tsource_blob\tterms\n")))

    def test_import_reads_committed_records_and_replaces_output_only_on_success(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            def git(*args):
                return subprocess.check_output(["git", "-C", folder, *args], text=True).strip()

            git("init", "-q")
            location = root / "seq/A000"
            location.mkdir(parents=True)
            entry = location / "A000001.seq"
            entry.write_text("%S A000001 1,-2,\n%T A000001 3,4\n%O A000001 -1,2\n")
            (root / ".gitattributes").write_text("seq/** export-ignore\n")
            git("add", "seq", ".gitattributes")
            git("-c", "user.name=Local", "-c", "user.email=local@example.invalid", "commit", "-qm", "snapshot")
            revision = git("rev-parse", "HEAD")
            entry.write_text("uncommitted content")
            output = root / "catalog.tsv"
            args = [sys.executable, str(SCRIPT), "import", "--repo", folder, "--output", str(output)]
            subprocess.run([*args, "--revision", revision, "--terms", "3", "A000001"], check=True)
            content = output.read_text()
            rows = list(read_catalog(io.StringIO(content)))
            self.assertEqual(rows, [("A000001", -1, [1, -2, 3])])
            blob = list(csv.DictReader(io.StringIO(content.split("\n", 1)[1]), delimiter="\t"))[0]["source_blob"]
            self.assertEqual(blob, git("rev-parse", f"{revision}:seq/A000/A000001.seq"))
            command = [sys.executable, str(SCRIPT), "lookup", "--catalog", str(output), "--at", "0", "--", "-2,3"]
            self.assertEqual(subprocess.check_output(command, text=True).splitlines()[-1], "A000001\t-1\t0")
            result = subprocess.run([*args, "--revision", revision, "A000002"], capture_output=True)
            self.assertNotEqual(0, result.returncode)
            self.assertEqual(content, output.read_text())
            result = subprocess.run([*args, "--revision", "HEAD"], capture_output=True)
            self.assertNotEqual(0, result.returncode)
            self.assertEqual(content, output.read_text())


if __name__ == "__main__":
    unittest.main()
