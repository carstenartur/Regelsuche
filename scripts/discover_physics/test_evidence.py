"""Reject incomplete, altered or misleading trajectory benchmark evidence."""
import copy
import csv
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

from evidence import ARTIFACTS, POLICIES, SCHEMA, audit, freeze, sha256, summarize
from public_suite import COLUMNS, UPSTREAM, main, recorded_trial


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.output = Path(self.temporary.name)
        self.manifest = {"schema": SCHEMA, "protocol": {
            "worlds": ["first", "second", "third"], "seeds": [0], "policies": list(POLICIES),
            "budget": 5, "noise_fraction": 0.05, "trajectory_threshold": 0.1,
            "world_variances": {name: 4.0 for name in ("first", "second", "third")},
            "explanation_scored": False,
        }}
        self.rows = [self.row("first", "active", "scored", .05),
                     self.row("first", "uniform", "scored", .2),
                     self.row("second", "active", "nonfinite-evaluation"),
                     self.row("second", "uniform", "scored", .3),
                     self.row("third", "active", "unsupported-input-contract"),
                     self.row("third", "uniform", "failed")]

    def row(self, world, policy, status, score=None):
        row = dict(world=world, seed=0, policy=policy, budget=5, noise_std=.1, status=status)
        prefix = self.output / f"{world}-0-{policy}"
        if status in ("scored", "nonfinite-evaluation"):
            for column, suffix in ARTIFACTS[:3]:
                path = prefix.with_suffix(suffix)
                path.write_text("[{}, {}, {}, {}, {}]" if suffix == ".json" else "frozen artifact\n",
                                encoding="utf-8")
                row[column] = sha256(path)
            row.update(spent=5, held_out_cases=3)
        if status == "scored":
            row.update(normalized_mse=score, mean_particle_mse=score * 4)
        if status == "failed":
            path = prefix.with_suffix(".error.txt")
            path.write_text("ValueError: failed acquisition\n", encoding="utf-8")
            row.update(error_type="ValueError", error_sha256=sha256(path))
        return row

    def summary(self):
        return summarize(self.manifest, self.rows, self.output)

    def write_run(self):
        path = self.output / "manifest.json"
        path.write_text(json.dumps(self.manifest), encoding="utf-8")
        (self.output / "manifest.sha256").write_text(sha256(path), encoding="utf-8")
        with (self.output / "scores.tsv").open("w", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=COLUMNS, delimiter="\t")
            writer.writeheader()
            writer.writerows(self.rows)

    def test_failed_unsupported_and_nonfinite_stay_in_denominator(self):
        summary = self.summary()
        self.assertEqual(6, summary["expected_rows"])
        self.assertEqual(3, summary["policies"]["active"]["denominator"])
        self.assertEqual(1, summary["policies"]["active"]["below_trajectory_threshold"])
        self.assertEqual({"active_lower": 1, "not_both_finite": 2}, summary["paired_errors"])
        self.assertIn("not official", summary["metric"])

    def test_incomplete_or_duplicate_matrix_is_rejected(self):
        for rows in (self.rows[:-1], [*self.rows, self.rows[0]]):
            with self.subTest(count=len(rows)), self.assertRaises(ValueError):
                summarize(self.manifest, rows, self.output)

    def test_altered_law_explanation_tape_and_failure_are_rejected(self):
        for row, column, suffix in ((self.rows[0], *artifact) for artifact in ARTIFACTS[:3]):
            path = self.output / f"{row['world']}-0-{row['policy']}{suffix}"
            original = path.read_bytes()
            path.write_bytes(b"changed")
            with self.subTest(column=column), self.assertRaises(ValueError):
                self.summary()
            path.write_bytes(original)
        (self.output / "third-0-uniform.error.txt").unlink()
        with self.assertRaises(ValueError):
            self.summary()

    def test_missing_artifact_digest_is_rejected(self):
        del self.rows[0]["tape_sha256"]
        with self.assertRaises(ValueError):
            self.summary()

    def test_even_rehashed_shortened_tape_is_rejected(self):
        path = self.output / "first-0-active.json"
        path.write_text("[]", encoding="utf-8")
        self.rows[0]["tape_sha256"] = sha256(path)
        with self.assertRaisesRegex(ValueError, "acquisition count"):
            self.summary()

    def test_invalid_finite_scores_are_rejected(self):
        for score in (float("nan"), float("inf"), -1, "", None):
            rows = copy.deepcopy(self.rows)
            rows[0]["normalized_mse"] = score
            with self.subTest(score=score), self.assertRaises(ValueError):
                summarize(self.manifest, rows, self.output)

    def test_unscored_rows_cannot_smuggle_scores(self):
        self.rows[2]["normalized_mse"] = 0
        with self.assertRaises(ValueError):
            self.summary()

    def test_protocol_budget_noise_variance_and_matrix_are_enforced(self):
        for field, value in (("budget", 6), ("noise_std", 0), ("mean_particle_mse", 3), ("world", "missing")):
            rows = copy.deepcopy(self.rows)
            rows[0][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                summarize(self.manifest, rows, self.output)

    def test_trajectory_threshold_is_strict(self):
        self.rows[0].update(normalized_mse=.1, mean_particle_mse=.4)
        self.assertEqual(0, self.summary()["policies"]["active"]["below_trajectory_threshold"])

    def test_csv_roundtrip_and_manifest_tamper(self):
        self.write_run()
        self.assertEqual(self.summary(), audit(self.output))
        with (self.output / "manifest.json").open("a", encoding="utf-8") as stream:
            stream.write(" ")
        with self.assertRaisesRegex(ValueError, "manifest changed"):
            audit(self.output)

    def test_failure_diagnostic_is_recorded_and_later_trials_can_continue(self):
        with patch("public_suite.trial", side_effect=[ValueError("bad fit"), {"status": "scored"}]):
            failed = recorded_trial("first", 0, "active", 5, 4., self.output)
            next_row = recorded_trial("first", 0, "uniform", 5, 4., self.output)
        self.assertEqual("failed", failed["status"])
        self.assertEqual("ValueError", failed["error_type"])
        self.assertEqual(sha256(self.output / "first-0-active.error.txt"), failed["error_sha256"])
        self.assertEqual("scored", next_row["status"])

    def test_cancellation_and_memory_exhaustion_remain_fatal(self):
        for exception in (KeyboardInterrupt, MemoryError):
            with patch("public_suite.trial", side_effect=exception), self.assertRaises(exception):
                recorded_trial("first", 0, "active", 5, 4., self.output)

    def test_freeze_binds_actual_files_and_will_not_overwrite(self):
        upstream = self.output / "upstream"
        repository = self.output / "repository"
        learner = repository / "scripts/discover_physics"
        upstream.mkdir()
        learner.mkdir(parents=True)
        scientific = repository / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific"
        scientific.mkdir(parents=True)
        for name in ("ParticleDynamics.java", "WeakPositionBalance.java", "CenteredLeastSquares.java"):
            (scientific / name).write_text("class " + name.removesuffix(".java") + " {}\n")
        facade = repository / "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java"
        facade.parent.mkdir(parents=True)
        facade.write_text("class RegelsucheDiscovery {}\n")
        (upstream / "evaluator.py").write_text("score = 1\n", encoding="utf-8")
        (learner / "run.py").write_text("fit = 2\n", encoding="utf-8")
        def git(root, *arguments):
            if arguments == ("ls-files",):
                return "evaluator.py"
            return "abc123" if arguments == ("rev-parse", "HEAD") else " M run.py"
        with patch("evidence._git", side_effect=git):
            manifest = freeze(self.output, upstream, "123abc", ["first"], [0], 5, {"first": 4.}, learner)
            with self.assertRaises(FileExistsError):
                freeze(self.output, upstream, "123abc", ["first"], [0], 5, {"first": 4.}, learner)
        self.assertEqual(sha256(learner / "run.py"), manifest["learner"]["sources"]["run.py"])
        self.assertEqual(sha256(upstream / "evaluator.py"), manifest["upstream"]["sources"]["evaluator.py"])
        self.assertTrue(manifest["learner"]["tracked_changes"])
        self.assertEqual(["active", "uniform"], manifest["protocol"]["policies"])
        self.assertFalse(manifest["protocol"]["explanation_scored"])
        self.assertIn("python", manifest["environment"])
        self.assertEqual(4, len(manifest["learner"]["java_sources"]))
        self.assertEqual(sha256(facade), manifest["learner"]["java_sources"][str(facade.relative_to(repository))])

    def test_runner_freezes_before_trials_and_writes_complete_audited_summary(self):
        output = self.output / "run"
        upstream = self.output / "upstream"
        upstream.mkdir()
        def git(command, **kwargs):
            value = UPSTREAM if "rev-parse" in command else ""
            return value if kwargs.get("text") else value.encode()
        def trial(world, seed, policy, budget, variance, directory):
            self.assertTrue((directory / "manifest.json").exists())
            return dict(world=world, seed=seed, policy=policy, budget=budget, noise_std=.1,
                        status="unsupported-input-contract", spent=0)
        arguments = ["public_suite.py", "--upstream", str(upstream), "--output", str(output),
                     "--worlds", "gravity", "--seeds", "0", "--budget", "2"]
        with patch("sys.argv", arguments), patch("sys.path", list(sys.path)), \
                patch("public_suite.subprocess.check_output", side_effect=git), \
                patch("public_suite.runpy.run_path", return_value={"_WORLD_VARS": {"gravity": 4.}}), \
                patch("public_suite.recorded_trial", side_effect=trial), patch("builtins.print"):
            main()
        summary = json.loads((output / "summary.json").read_text(encoding="utf-8"))
        self.assertEqual(audit(output), summary)
        self.assertEqual(2, summary["expected_rows"])


if __name__ == "__main__":
    unittest.main()
