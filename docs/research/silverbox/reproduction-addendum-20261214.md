# Silverbox reproduction addendum

**Date:** 14 December 2026\
**Project:** Regelsuche\
**Purpose:** Reproduce the original v1 method and the frozen v2 results using the public source revisions verified for technical report version 2.1.

## 1. Relationship to the reports

The report *Implicit Polynomial Feedback Identification for the Silverbox Benchmark*, version 1.0, remains the methodological reference for the original submission under DOI [10.5281/zenodo.25021937](https://doi.org/10.5281/zenodo.25021937). Its reproduction runner still works at the report's pinned historical revision and at the source revision of the published Regelsuche 0.5.5 release. The v1 model family, fitting objective and free-run evaluation protocol remain applicable to the existing `discoverFeedbackLaw` entry point.

The later [v2 technical report](https://github.com/carstenartur/Regelsuche/blob/31094538ac4c773da1749159cce193ac42a6f1b9/docs/research/silverbox/technical-report-v2.md) describes the additional, explicitly selected simulation-error refinement. Its SDK entry point is `discoverRefinedFeedbackLaw`. The [v2 submission record](https://github.com/carstenartur/Regelsuche/blob/4f7e9c48c864a3c97493de6f2d317aaeb7843172/docs/research/silverbox/submission-v2.md) and [form receipt](https://github.com/carstenartur/Regelsuche/blob/4f7e9c48c864a3c97493de6f2d317aaeb7843172/docs/research/silverbox/submission-v2-receipt-20261212.md) document the update submitted on 12 December. The v1 DOI identifies v1. [Report version 2.1](https://github.com/carstenartur/Regelsuche/blob/97d8da7d7d14f0bf6390a4e3d6759ec9b51c7d27/docs/research/silverbox/technical-report-v2.1.md) retains the v2 method and results while documenting the reproduction checks and runner corrections described here. Curator review remains a separate decision.

Upgrading the library alone preserves the original QR-based entry point. The stronger v2 result requires the refinement workflow described in the v2 report. The official-test reproduction below evaluates the previously frozen v2 coefficients, including the linear control, without selecting another model.

## 2. Source revisions and audit results

| Source or component | Exact identity | What was verified on 14 December |
| --- | --- | --- |
| Historical v1 reproduction | `880936a8e992685b55866aee54c14ac7d27eda47` | Unchanged v1 shell runner, all 12 Maven reactor modules, one executed Silverbox test, official Python scoring, and independent NumPy/SVD refitting succeeded. The new model table was byte-identical to the archived v1 table. |
| Published release source | Tag `v0.5.5`, commit `817dbfd6dac52b7efb2db48ab205a69b4472de54` | The same complete v1 qualification succeeded. Both selected structures were unchanged; the largest score difference from the historical run was approximately `1.142e-11 mV`, below the `1e-7 mV` verification tolerance. |
| Audited public main snapshot | `4f7e9c48c864a3c97493de6f2d317aaeb7843172` | v2 training reproduction and the independent training verifier succeeded. All four stored coefficient-vector fields for both profiles matched the archived vectors exactly; timing fields and very small validation-error rounding differences were assessed separately. |
| Verified reproduction corrections | Public source `c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf` | The frozen v2 evaluation completed with all 12 vectors verified. Java simulation code, frozen coefficients and numerical tolerances are unchanged from the audited public main snapshot. |
| Official author loader and metrics | `MaartenSchoukens/nonlinear_benchmarks` at `f9fb3883086870a27b31917ccde1f78c95d53cb2` | The pinned source was installed, independently checked out, hash-bound in the evaluation plan and used for official scoring. |

The [verified corrected source](https://github.com/carstenartur/Regelsuche/tree/c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf) is publicly available. The commands below check out this exact commit, independently of later repository changes. Its complete Git tree is identical to the initial local audit commit `ccc07b55ca215e207740d35e8aec5f38e8587fad`. The public commit was nevertheless rebound and evaluated again; the plan and all twelve passing results are retained separately. The [compact audit evidence](https://github.com/carstenartur/Regelsuche/tree/97d8da7d7d14f0bf6390a4e3d6759ec9b51c7d27/docs/research/silverbox/reproduction-audit-20261214) retains the checked source identities, successful results, concrete plan and its review, and positive and negative scorer controls.

The two executable corrections in `score_frozen.py` are:

1. Record whichever of `progressbar` and `progressbar2` is actually installed. The pinned upstream package declares `progressbar`; an extra `progressbar2` installation is therefore unnecessary for this corrected runner.
2. Return a failing process status when `all_vectors_verified` is false, after retaining the complete results. The historical successful vectors also pass the corrected check. A regression test verifies that a deliberately damaged vector causes a failing exit while all 12 result rows remain available.

The accompanying documentation changes explain the refined API entry point and the already completed submission/evaluation status. They do not change the mathematical method or the frozen candidate set.

### Reproduced v2 feedback results

| Official segment | Refined feedback RMSE, mV |
| --- | ---: |
| Multisine | 0.22562572427189417 |
| Full arrow | 0.29058941534566884 |
| Arrow without extrapolation | 0.23905769843807184 |

The 14 December frozen run reproduced the archived native prediction file byte for byte. Its SHA-256 is `297a76dfbeff9673451d73de4811faaaeb2f8e0b71b900ac778f432336937f6e`. All 12 vectors were finite and verified; the maximum difference between Java and the independent analytic Python simulation was approximately `3.61e-16 V`. The output retains the linear full-arrow case in which refinement worsens the error, as well as the improved cases.

The concrete audit plan was independently reviewed before execution. Its SHA-256 is `c1f345ea0a55d0838f350a8e86b7d4faea87a553d275f54d70c2e96fcd24f88e`. A plan generated on another machine normally has a different hash because it records local paths and the actual environment.

## 3. Environment and scope of verification

The audit used Linux, Temurin Java `25.0.5.1+2`, Maven `3.10.2`, Python `3.12.16`, NumPy `2.3.5` and SciPy `1.17.0`. Missing loader dependencies were installed from the pinned upstream source; existing numerical packages and Maven artifacts were reused. The Maven process heap was limited to 768 MiB. These local resource settings are audit-environment details, not a model parameter or a comparative performance claim.

The verification covers the specified source builds, data-dependent reproduction tests, scorers and two scorer regression controls. It does not claim a fresh virtual-machine installation, a direct test of the downloadable release binaries, or a full-project CI run. The commands below provide a complete setup sequence for a new Linux workspace; the direct dependency versions match those used in the audit. Build-tool dependencies and the entire transitive Python environment are not fully locked.

Historical training-time claims belong to the machines and timed regions documented in the original reports. Compilation time, package installation and audit-run wall time are separate quantities. This addendum establishes numerical reproduction and supplies no new comparative runtime benchmark.

## 4. Complete Linux reproduction

Use a Bash session with Git, Java 25, Maven 3.9.9 or later in the 3.x series, Python 3.12 with `venv`, `curl`, `unzip` and `sha256sum` available. Both `java -version` and `mvn -version` must identify Java 25. Package and source downloads require ordinary network access to their public hosts.

Run the blocks in order in the **same Bash session**. The commands create a fresh workspace below the current directory and keep the virtual environment, author checkout and result files outside the Regelsuche checkout. This preserves the clean source state required by the frozen evaluation plan. Use a new workspace name for another run; the retained result directories must not be overwritten.

### 4.1 Obtain the exact sources and Python environment

```bash
set -euo pipefail

for silverbox_tool in git java mvn python3 curl unzip sha256sum; do
  command -v "$silverbox_tool"
done
java -version
mvn -version
python3 --version

silverbox_workspace="$PWD/silverbox-reproduction-2026-12-14"
mkdir "$silverbox_workspace"
mkdir "$silverbox_workspace/results"
silverbox_repo="$silverbox_workspace/Regelsuche"
silverbox_release="$silverbox_workspace/Regelsuche-v0.5.5"
silverbox_author="$silverbox_workspace/nonlinear_benchmarks"
silverbox_revision=c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf
silverbox_release_revision=817dbfd6dac52b7efb2db48ab205a69b4472de54
silverbox_author_revision=f9fb3883086870a27b31917ccde1f78c95d53cb2

git clone https://github.com/carstenartur/Regelsuche.git "$silverbox_repo"
git -C "$silverbox_repo" fetch origin "$silverbox_revision"
git -C "$silverbox_repo" checkout --detach "$silverbox_revision"
test "$(git -C "$silverbox_repo" rev-parse HEAD)" = "$silverbox_revision"
test -z "$(git -C "$silverbox_repo" status --porcelain)"

git -C "$silverbox_repo" worktree add --detach \
  "$silverbox_release" "$silverbox_release_revision"

git clone https://github.com/MaartenSchoukens/nonlinear_benchmarks.git \
  "$silverbox_author"
git -C "$silverbox_author" checkout --detach "$silverbox_author_revision"
test "$(git -C "$silverbox_author" rev-parse HEAD)" = "$silverbox_author_revision"
test -z "$(git -C "$silverbox_author" status --porcelain)"

python3 -m venv "$silverbox_workspace/python-env"
. "$silverbox_workspace/python-env/bin/activate"
python -m pip install \
  'numpy==2.3.5' 'scipy==1.17.0' 'progressbar==2.5' \
  'requests==2.34.2' 'tqdm==4.70.1' 'rarfile==4.5' \
  "git+https://github.com/MaartenSchoukens/nonlinear_benchmarks.git@$silverbox_author_revision"

python - <<'PY'
import importlib.metadata
import nonlinear_benchmarks
import sys

print(sys.version)
for name in ("numpy", "scipy", "progressbar", "requests", "tqdm", "rarfile",
             "nonlinear-benchmarks"):
    print(name, importlib.metadata.version(name))
print("Installed loader:", nonlinear_benchmarks.__file__)
PY
```

The separate author checkout is used for source binding and frozen official scoring. The Git-pinned Python installation also makes the official loader available to the original v1 runner. No `progressbar2` package needs to be added.

### 4.2 Run the original v1 qualification on release 0.5.5

This command downloads the original archive once, verifies its checksum, prepares the samples, builds the selected Maven reactor, executes the Silverbox test, performs official Python scoring and independently refits the selected structures with NumPy/SVD.

```bash
silverbox_cache="$silverbox_workspace/results/v1-release"

cd "$silverbox_release"
bash docs/research/silverbox/qualify.sh "$silverbox_cache"

cat "$silverbox_cache/scores.txt"
test -s "$silverbox_cache/models.tsv"

silverbox_mat="$silverbox_cache/Silverbox/SilverboxFiles/SNLS80mV.mat"
test -s "$silverbox_mat"
printf '%s  %s\n' \
  5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4 \
  "$silverbox_mat" | sha256sum -c -

cd "$silverbox_repo"
```

The feedback results should agree, within the runner's `1e-7 mV` tolerance, with approximately `0.246541318533`, `0.326364950644` and `0.251528075849 mV`. Small last-digit changes in the release are consistent with subsequent numerical stabilization of the shared QR solver and validation RMSE calculation. The historical commit in Section 5 reproduces the original archived model bytes exactly in the audited environment.

### 4.3 Reproduce v2 training and its independent verification

The training runner uses only the official training portion, including the predetermined internal validation division. It selects refinement using that validation division before the full-training refit. The verifier independently simulates the stored fitting, validation and training results.

```bash
cd "$silverbox_repo"
silverbox_study=docs/research/silverbox/refinement-20261212
silverbox_training="$silverbox_workspace/results/v2-training"

bash "$silverbox_study/qualify.sh" "$silverbox_mat" "$silverbox_training"
python "$silverbox_study/verify_training.py" \
  "$silverbox_training/training.bin" \
  "$silverbox_training/models.tsv"
```

This newly generated training table is a reproduction check. The official-test runner in the next step deliberately reads the already frozen archive table at `evidence/first/models.tsv`; it does not replace that table with a newly fitted candidate.

### 4.4 Bind and review the concrete frozen evaluation plan

```bash
cd "$silverbox_repo"
test -z "$(git status --porcelain)"

silverbox_evaluator="$silverbox_study/official-evaluation"
silverbox_frozen="$silverbox_workspace/results/v2-frozen"

python "$silverbox_evaluator/score_frozen.py" plan \
  --loader "$silverbox_author" \
  --cache "$silverbox_cache" \
  --output "$silverbox_frozen"

python - "$silverbox_frozen/plan.json" "$silverbox_repo" "$silverbox_author" <<'PY'
import hashlib
import json
from pathlib import Path
import subprocess
import sys

plan_path, repo, author = map(Path, sys.argv[1:])
plan = json.loads(plan_path.read_text(encoding="utf-8"))
expected_source = "c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf"
expected_author = "f9fb3883086870a27b31917ccde1f78c95d53cb2"

def git(path, *arguments):
    return subprocess.check_output(
        ["git", "-C", str(path), *arguments], text=True).strip()

assert plan["phase"] == "FROZEN_BEFORE_OFFICIAL_TEST"
assert plan["source_local_commit"] == git(repo, "rev-parse", "HEAD") == expected_source
assert plan["source_tree"] == git(repo, "rev-parse", "HEAD^{tree}")
assert plan["author_commit"] == git(author, "rev-parse", "HEAD") == expected_author
assert git(repo, "status", "--porcelain") == ""
assert git(author, "status", "--porcelain") == ""
assert plan["profiles"] == ["linear", "feedback"]
assert plan["arms"] == ["baseline", "refined"]
assert plan["segments"] == ["multisine", "arrow_full", "arrow_no_extrapolation"]
assert plan["starts"] == [105712, 100, 100]
assert plan["lengths"] == [21688, 40475, 32000]
assert plan["warmup"] == 50

for relative, expected_hash in plan["source_hashes"].items():
    path = (author / relative.removeprefix("AUTHOR/")
            if relative.startswith("AUTHOR/") else repo / relative)
    assert hashlib.sha256(path.read_bytes()).hexdigest() == expected_hash, relative

table = "docs/research/silverbox/refinement-20261212/evidence/first/models.tsv"
assert plan["source_hashes"][table] == (
    "d64591ca0e8789f538b34dc05c846ed20367e30fc5a3edd105af86d9e51acffd")
print("Verified plan SHA-256:", hashlib.sha256(plan_path.read_bytes()).hexdigest())
print(json.dumps(plan, indent=2))
print("Expected evaluation: 2 profiles x 2 arms x 3 segments = 12 rows.")
PY
```

Review this concrete plan against the [fixed evaluation protocol](https://github.com/carstenartur/Regelsuche/blob/4f7e9c48c864a3c97493de6f2d317aaeb7843172/docs/research/silverbox/refinement-20261212/official-evaluation/PROTOCOL.md). The protocol calls for an independent review before execution. Retain the review together with the generated plan and its hash. The model table, candidate set, intervals and 50-sample initialization must remain unchanged after that review. The review concerns the frozen inputs and execution plan; it introduces no model choice or tuning step.

### 4.5 Execute and assert all twelve verification results

After the concrete plan has been reviewed:

```bash
cd "$silverbox_repo"
bash "$silverbox_evaluator/evaluate.sh" \
  "$silverbox_author" "$silverbox_cache" "$silverbox_frozen"

python - "$silverbox_frozen/results.json" <<'PY'
import json
import math
from pathlib import Path
import sys

result = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
rows = result["results"]
expected_keys = {
    (profile, arm, segment)
    for profile in ("linear", "feedback")
    for arm in ("baseline", "refined")
    for segment in ("multisine", "arrow_full", "arrow_no_extrapolation")
}
actual_keys = {(row["profile"], row["arm"], row["segment"]) for row in rows}
assert result["phase"] == "FROZEN_OFFICIAL_TEST_COMPLETE"
assert result["all_vectors_verified"] is True
assert len(rows) == 12 and actual_keys == expected_keys
assert all(row["verified"] is True for row in rows)
assert all(row["native_nonfinite"] == 0 and row["independent_nonfinite"] == 0
           for row in rows)

expected_feedback = {
    "multisine": 0.22562572427189417,
    "arrow_full": 0.29058941534566884,
    "arrow_no_extrapolation": 0.23905769843807184,
}
for row in rows:
    if row["profile"] == "feedback" and row["arm"] == "refined":
        assert math.isclose(row["official_rmse_mV"],
                            expected_feedback[row["segment"]],
                            rel_tol=0.0, abs_tol=1e-7)
    print(row["profile"], row["arm"], row["segment"],
          row["official_rmse_mV"], "mV", "verified=", row["verified"])
print("All 12 frozen vectors verified.")
print("Plan SHA-256:", result["plan_sha256"])
print("Native predictions SHA-256:", result["native_predictions_sha256"])
PY
```

Retain the complete result directories, including both model profiles and both arms. In the frozen directory, `plan.json`, `native-index.tsv`, `native-predictions.bin`, `native-evaluation.log`, `author-scoring.log`, `scores.jsonl` and `results.json` bind the source, simulations and checks. The corrected scorer returns a failing exit status for a numerical verification failure while keeping the result evidence. Existing frozen results are protected against overwrite; use a new directory for a new run.

## 5. Optional: reproduce the exact historical v1 source

This uses the original report's commit in another worktree and reuses the already verified archive. It preserves the release and current-source checkouts.

```bash
silverbox_historical="$silverbox_workspace/Regelsuche-v1-history"
silverbox_historical_output="$silverbox_workspace/results/v1-historical"

git -C "$silverbox_repo" worktree add --detach \
  "$silverbox_historical" 880936a8e992685b55866aee54c14ac7d27eda47
mkdir -p "$silverbox_historical_output/Silverbox"
ln -s "$silverbox_cache/Silverbox/SilverboxFiles.zip" \
  "$silverbox_historical_output/Silverbox/SilverboxFiles.zip"

cd "$silverbox_historical"
bash docs/research/silverbox/qualify.sh "$silverbox_historical_output"
cat "$silverbox_historical_output/scores.txt"
cd "$silverbox_repo"
```

In the 14 December audit, the resulting `models.tsv` was byte-identical to the historical `docs/research/silverbox/official.tsv`, with SHA-256 `178dc96ac443a33bfdcaa70ef3cd23b9c59e843bc3bb344a55baed9ceeb54e23`. The recorded official nonlinear scores were `0.246541318532729`, `0.326364950644111` and `0.251528075848501 mV`.

## 6. Public references

- [Hammer, C. (2026), original technical report, version 1.0, DOI 10.5281/zenodo.25021937](https://doi.org/10.5281/zenodo.25021937).
- [Historical v1 qualification runner at its pinned reproduction revision](https://github.com/carstenartur/Regelsuche/blob/880936a8e992685b55866aee54c14ac7d27eda47/docs/research/silverbox/qualify.sh).
- [Regelsuche 0.5.5 release](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5) and [the audited release source](https://github.com/carstenartur/Regelsuche/tree/817dbfd6dac52b7efb2db48ab205a69b4472de54).
- [Verified corrected reproduction source](https://github.com/carstenartur/Regelsuche/tree/c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf).
- [Version 2.1 technical report](https://github.com/carstenartur/Regelsuche/blob/97d8da7d7d14f0bf6390a4e3d6759ec9b51c7d27/docs/research/silverbox/technical-report-v2.1.md) and [compact audit evidence](https://github.com/carstenartur/Regelsuche/tree/97d8da7d7d14f0bf6390a4e3d6759ec9b51c7d27/docs/research/silverbox/reproduction-audit-20261214).
- [Public main snapshot used for this audit](https://github.com/carstenartur/Regelsuche/tree/4f7e9c48c864a3c97493de6f2d317aaeb7843172).
- [Finalized v2 technical report in the public repository](https://github.com/carstenartur/Regelsuche/blob/31094538ac4c773da1749159cce193ac42a6f1b9/docs/research/silverbox/technical-report-v2.md).
- [Public v2 implementation and retained experimental evidence](https://github.com/carstenartur/Regelsuche/tree/3b28bca56006924b32dd0107d947673bf3d29430/docs/research/silverbox/refinement-20261212).
- [Pinned official author loader and scoring implementation](https://github.com/MaartenSchoukens/nonlinear_benchmarks/tree/f9fb3883086870a27b31917ccde1f78c95d53cb2).
- [Organizers' results-reporting requirements](https://www.nonlinearbenchmark.org/results-reporting).
