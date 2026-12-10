"""Integrity tests use fabricated IDs and bytes, never the final ERBench labels."""
import json
from pathlib import Path
import tempfile
import unittest

from study import ARMS, BUDGETS, evidence_paths, sha, source_freeze, verify, write_json, write_table


class FrozenEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary.name)
        self.source = self.root / "source.py"
        self.source.write_text("frozen source\n")
        self.source_manifest = self.root / "source-freeze.json"
        write_json(self.source_manifest, dict(arms=list(ARMS), budgets=BUDGETS,
                                             files={str(self.source): sha(self.source)}))
        self.work = self.root / "study"
        (self.work / "panel/train").mkdir(parents=True)
        ids = [f"{i:024x}" for i in range(34)]
        for key in ids:
            (self.work / "panel/train" / (key + ".bin")).write_bytes(b"anonymous fixture " + key.encode())
        write_json(self.work / "panel.json", dict(panel="fresh", ids=ids, segments=[ids]))
        for arm in ARMS:
            for folder in ("portfolio", "trace"):
                (self.work / arm / folder).mkdir(parents=True)
            rows = []
            for key in ids:
                rows.append(dict(id=key, solver=arm, status="ok", train_sha256=sha(self.work / "panel/train" / (key + ".bin"))))
                (self.work / arm / "portfolio" / (key + ".tsv.gz")).write_bytes(b"frozen portfolio fixture")
                (self.work / arm / "trace" / (key + ".json")).write_text("{}\n")
            write_table(self.work / (arm + ".tsv"), rows)
        write_json(self.work / "frozen.json", dict(
            source_freeze=str(self.source_manifest), source_freeze_sha256=sha(self.source_manifest),
            arms=list(ARMS), ids=ids, panel_sha256=sha(self.work / "panel.json"),
            evidence={str(p.relative_to(self.work)): sha(p) for p in evidence_paths(self.work)},
            training={f"panel/train/{key}.bin": sha(self.work / "panel/train" / (key + ".bin")) for key in ids}))

    def tearDown(self):
        self.temporary.cleanup()

    def test_source_edit_blocks_replay(self):
        source_freeze(self.source_manifest)
        self.source.write_text("different source\n")
        with self.assertRaisesRegex(ValueError, "source/build changed"):
            verify(self.work)

    def test_modified_trace_cannot_be_scored(self):
        verify(self.work)
        trace = next((self.work / "shared/trace").glob("*.json"))
        trace.write_text('{"changed": true}\n')
        with self.assertRaisesRegex(ValueError, "frozen file changed"):
            verify(self.work)

    def test_added_portfolio_cannot_enter_oracle(self):
        verify(self.work)
        (self.work / "shared/portfolio/extra.tsv.gz").write_bytes(b"extra candidate")
        with self.assertRaisesRegex(ValueError, "evidence file set changed"):
            verify(self.work)

    def test_duplicate_draw_is_rejected_even_with_updated_file_hash(self):
        path = self.work / "shared.tsv"
        lines = path.read_text().splitlines()
        path.write_text("\n".join([*lines[:-1], lines[1]]) + "\n")
        manifest_path = self.work / "frozen.json"
        manifest = json.loads(manifest_path.read_text())
        manifest["evidence"]["shared.tsv"] = sha(path)
        manifest_path.write_text(json.dumps(manifest))
        with self.assertRaisesRegex(ValueError, "missing or duplicate prediction"):
            verify(self.work)


if __name__ == "__main__":
    unittest.main()
