"""Keep every declared balance arm and require identical observations and model settings."""
import csv
import json
from pathlib import Path
import tempfile
import unittest

from evidence import sha256
from particle_balance_study import ARMS, BUDGET, COLUMNS, SCHEMA, SEEDS, WORLDS, audit, write_json


class BalanceStudyEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.output = Path(self.temporary.name)
        self.manifest = dict(schema=SCHEMA, protocol=dict(worlds=list(WORLDS), seeds=list(SEEDS), arms=list(ARMS),
            budget=BUDGET, acquisition="uniform", noise_fraction=.05, trajectory_threshold=.1,
            explanation_scored=False, world_variances={name: 4. for name in WORLDS}))
        write_json(self.output / "manifest.json", self.manifest)
        (self.output / "manifest.sha256").write_text(sha256(self.output / "manifest.json"))
        self.rows = []
        statuses = ["scored", "scored", "failed-fit-or-evaluation", "abstained", "nonfinite-evaluation", "failed-acquisition"]
        for pair, (world, seed) in enumerate((w, s) for w in WORLDS for s in SEEDS):
            count = 3 if statuses[pair] == "failed-acquisition" else BUDGET
            tape = self.output / f"{world}-{seed}-uniform.json"
            write_json(tape, [{}] * count)
            for arm, (window, weak) in ARMS.items():
                row = dict(world=world, seed=seed, arm=arm, budget=BUDGET, noise_std=.1, status=statuses[pair],
                           spent=count, tape_sha256=sha256(tape))
                prefix = self.output / f"{world}-{seed}-{arm}"
                if row["status"].startswith("failed"):
                    prefix.with_suffix(".error.txt").write_text("recorded failure")
                    row["error_sha256"] = sha256(prefix.with_suffix(".error.txt"))
                else:
                    fit = dict(status="abstained" if row["status"] == "abstained" else "fitted", options=dict(
                        radialPowers=[-2, -1.5, -1, -.5, 0, .5, 1], softenings=[0, .1], windowIntervals=window,
                        maximumCandidates=512, relativeTolerance=.05, heterogeneousSources=True, affineField=True,
                        weakPosition=weak))
                    write_json(prefix.with_suffix(".fit.json"), fit)
                    row["fit_sha256"] = sha256(prefix.with_suffix(".fit.json"))
                    if row["status"] != "abstained":
                        for suffix, field in ((".py", "law_sha256"), (".txt", "explanation_sha256")):
                            prefix.with_suffix(suffix).write_text("frozen law artifact")
                            row[field] = sha256(prefix.with_suffix(suffix))
                        row["held_out_cases"] = 2
                    if row["status"] == "scored":
                        value = {"velocity_w2": [.05, 1.], "velocity_w8": [.2, .5], "weak_position_w8": [.03, .6]}[arm][pair]
                        row.update(mean_particle_mse=value * 4, normalized_mse=value)
                self.rows.append(row)
        self.write_rows()

    def write_rows(self):
        with (self.output / "scores.tsv").open("w", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=COLUMNS, delimiter="\t")
            writer.writeheader()
            writer.writerows(self.rows)

    def test_denominators_include_failed_abstained_and_nonfinite_arms(self):
        result = audit(self.output)
        self.assertEqual(18, result["expected_rows"])
        for arm in ARMS:
            self.assertEqual(6, result["arms"][arm]["denominator"])
        self.assertEqual(4, result["paired"]["velocity_w2"]["not_both_finite"])
        self.assertEqual(2, result["paired"]["velocity_w2"]["weak_lower"])
        self.assertEqual(1, result["paired"]["velocity_w8"]["gained_threshold"])

    def test_omitted_duplicate_and_incorrectly_normalized_rows_are_rejected(self):
        original = list(self.rows)
        for changed in (original[:-1], [*original, original[0]]):
            self.rows = changed
            self.write_rows()
            with self.assertRaises(ValueError):
                audit(self.output)
        self.rows = original
        self.rows[0]["normalized_mse"] = .001
        self.write_rows()
        with self.assertRaisesRegex(ValueError, "normalized"):
            audit(self.output)

    def test_a_rehashed_shortened_shared_tape_cannot_remove_paid_observations(self):
        tape = self.output / "circle-2-uniform.json"
        write_json(tape, [{}] * 4)
        for row in self.rows[:3]: row["tape_sha256"] = sha256(tape)
        self.write_rows()
        with self.assertRaisesRegex(ValueError, "complete observations"):
            audit(self.output)

    def test_rehashed_wrong_arm_options_and_changed_sources_are_rejected(self):
        path = self.output / "circle-2-weak_position_w8.fit.json"
        fit = json.loads(path.read_text())
        fit["options"]["weakPosition"] = False
        write_json(path, fit)
        self.rows[2]["fit_sha256"] = sha256(path)
        self.write_rows()
        with self.assertRaisesRegex(ValueError, "options"):
            audit(self.output)
        (self.output / "circle-2-velocity_w2.py").write_text("changed")
        with self.assertRaisesRegex(ValueError, "artifact"):
            audit(self.output)


if __name__ == "__main__":
    unittest.main()
