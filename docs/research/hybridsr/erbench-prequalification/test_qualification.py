"""Pre-outcome checks for consequential reporting rules, using no public observations."""
import math
import json
import io
import os
from contextlib import redirect_stdout
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import qualification as qualification
from qualification import ARMS, evaluate_draw, paired, quantile, read_table, sha, tail_gate, verify_external, verify_native, write_table


class QualificationRulesTest(unittest.TestCase):
    def test_consumed_aliases_and_native_vectors_are_bound_before_and_after_use(self):
        with tempfile.TemporaryDirectory() as temporary:
            work = Path(temporary)
            (work / "sealed-scoring").mkdir()
            (work / "panel/scoring").mkdir(parents=True)
            source = work / "sealed-scoring/case.bin"
            source.write_bytes(b"frozen external bytes")
            alias = work / "panel/scoring/case.bin"
            alias.hardlink_to(source)
            (work / "frozen.json").write_text(json.dumps({"sealed_scoring": {"sealed-scoring/case.bin": sha(source)}}))
            verify_external(work)
            alias.unlink()
            alias.write_bytes(b"different consumed bytes")
            with self.assertRaises(ValueError):
                verify_external(work)
            self.assertEqual(source.read_bytes(), b"frozen external bytes")
            alias.unlink()
            alias.hardlink_to(source)
            extra = work / "panel/scoring/extra.bin"
            extra.write_bytes(b"unexpected")
            with self.assertRaises(ValueError):
                verify_external(work)
            extra.unlink()
            verify_external(work)
            (work / "native").mkdir()
            status = work / "native-status.json"
            status.write_text("{}")
            vector = work / "native/case.bin"
            vector.write_bytes(b"frozen predictor values")
            (work / "native-frozen.json").write_text(json.dumps({"native-status.json": sha(status), "native/case.bin": sha(vector)}))
            verify_native(work)
            vector.write_bytes(b"values changed during evaluation")
            with self.assertRaises(ValueError):
                verify_native(work)

    def test_all_generation_failures_still_produce_complete_availability(self):
        with tempfile.TemporaryDirectory() as temporary:
            work = Path(temporary)
            (work / "panel/train").mkdir(parents=True)
            (work / "sealed-scoring").mkdir()
            entries = {}
            for index in range(768):
                key = f"{index:024x}"
                entries[key] = dict(family=f"family-{index // 3}", task="constructed-failed-generator",
                                   seed=qualification.SEEDS[index % 3], generation_status="error",
                                   generation_diagnostic="constructed upstream failure", expression=None, train_sha256="")
            source = work / "constructed-source.json"
            qualification.write_json(source, dict(arms=list(ARMS), seeds=list(qualification.SEEDS), files={}))
            qualification.write_json(work / "panel.json", dict(ids=sorted(entries), source_freeze=str(source),
                                                              source_freeze_sha256=sha(source)))
            qualification.write_json(work / "execution.json", dict(constructed=True))
            qualification.write_json(work / "sealed-scoring/manifest.json", entries)
            for arm in ARMS:
                (work / arm / "trace").mkdir(parents=True)
                fits = []
                for key in entries:
                    row = {field: "" for field in qualification.FIELDS}
                    row.update(id=key, solver=arm, status="generation_error")
                    fits.append(row)
                    qualification.write_json(work / arm / "trace" / (key + ".json"), dict(status="generation_error"))
                write_table(work / (arm + ".tsv"), fits)
            arguments = SimpleNamespace(work=work, source=Path("unused-no-public-data"), workers=2)

            class InlinePool:
                def __init__(self, *_args, **_kwargs):
                    pass
                def __enter__(self):
                    return self
                def __exit__(self, *_args):
                    return False
                def map(self, function, jobs):
                    return map(function, jobs)

            affinity = os.sched_getaffinity(0)
            try:
                with redirect_stdout(io.StringIO()), patch.object(qualification, "ProcessPoolExecutor", InlinePool):
                    qualification.freeze_fits(arguments)
                    qualification.native_panel(arguments)
                    qualification.score_panel(arguments)
                    qualification.summarize(arguments)
            finally:
                os.sched_setaffinity(0, affinity)
            rows = read_table(work / "scores.tsv")
            self.assertEqual(len(rows), 768 * len(ARMS))
            self.assertTrue(all(row["numerical"] == "0" and math.isinf(float(row["scaled_rmse"])) for row in rows))
            self.assertEqual(len(read_table(work / "availability.tsv")), 768 * len(ARMS))
            self.assertTrue((work / "scoring-frozen.json").is_file())
            summary = json.loads((work / "summary.json").read_text())
            self.assertFalse(summary["numerical_prequalification_pass"])
            self.assertFalse(summary["entry_authorized"])
            self.assertEqual(summary["arms"]["bidirectional"]["errors"]["p99"], "Infinity")

    def test_infinite_tails_cannot_disappear_or_pass_silently(self):
        values = [0.] * 94 + [1.] * 5 + [math.inf]
        self.assertEqual(quantile(values, .95), 1.)
        self.assertEqual(quantile(values, .99), 1.)
        self.assertEqual(quantile(values, 1.), math.inf)
        self.assertEqual(quantile([1.] * 94 + [math.inf] * 6, .95), math.inf)
        self.assertEqual(tail_gate(1., math.inf), "fail")
        self.assertEqual(tail_gate(math.inf, 1.), "pass")
        self.assertEqual(tail_gate(math.inf, math.inf), "inconclusive")
        self.assertEqual(tail_gate(1., 1.11), "fail")

    def test_three_draws_share_one_resampling_unit(self):
        before, after = {}, {}
        for family in ("loss", "gain"):
            for draw in range(3):
                key = family + str(draw)
                before[key] = {"family": family, "numerical": int(family == "loss")}
                after[key] = {"family": family, "numerical": int(family == "gain")}
        result = paired(before, after)
        self.assertEqual(result["families"], 2)
        self.assertEqual(result["draws"], 6)
        self.assertEqual(result["cluster_ci95"], [-1., 1.])
        self.assertEqual(result["cluster_sign_permutation_p"], 1.)
        self.assertFalse(result["practical_gain_pass"])


if __name__ == "__main__":
    unittest.main()
