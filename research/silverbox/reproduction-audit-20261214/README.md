# Silverbox reproduction audit - 14 December 2026

This compact evidence selection supports [technical report version 2.1](../technical-report-v2.1.md) and its [complete reproduction addendum](../reproduction-addendum-20261214.md). It records successful numerical reproductions of the original v1 method and the already frozen v2 models. It contains no new model search, tuning of official test data, or stronger benchmark result than the v2 submission made on 12 December.

## Source identities and findings

| Audit target | Exact source revision | Finding |
| --- | --- | --- |
| Original v1 | `880936a8e992685b55866aee54c14ac7d27eda47` | The unchanged qualification runner passed, including the selected Maven reactor, actual data-dependent Java test, official scoring and independent NumPy/SVD refit. The model table is byte-identical to the historical archive. |
| Release 0.5.5 source | `817dbfd6dac52b7efb2db48ab205a69b4472de54` | The same qualification passed. Both selected structures are unchanged; the largest score difference from the historical output is about `1.142e-11 mV`. Coefficients and model-table bytes differ slightly. This is a source-build check, not a check of downloaded release binaries. |
| Public main snapshot | `4f7e9c48c864a3c97493de6f2d317aaeb7843172` | v2 training and independent verification passed. All four archived coefficient-vector fields match for both profiles. Timing and very small validation-error rounding differences remain recorded. |
| Initial local corrected evaluator | `ccc07b55ca215e207740d35e8aec5f38e8587fad` | A reviewed concrete plan produced all twelve finite, verified vectors. All twelve result objects and the full native prediction file match the archived v2 evidence exactly. |
| Public corrected evaluator | `c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf` | Its complete Git tree matches the initial local corrected source. A new reviewed plan and full native/author evaluation passed again, retaining identical vectors and all twelve results. |
| Pinned author implementation | `f9fb3883086870a27b31917ccde1f78c95d53cb2` | The unchanged loader and RMSE implementation provided the official test segments and scores. The plan retains their source hashes. |

The audit corrected two execution defects: plan creation required the undeclared `progressbar2` distribution even when the author's declared `progressbar` dependency was installed; numerical verification failure was written to the result but still returned process status zero. The corrected scorer records whichever compatible distribution is installed and returns nonzero after retaining all results when verification fails. Numerical formulas, candidate coefficients, split, initialization and tolerances are unchanged.

The source revision for the scorer-only red/green controls is `2e4b26228439f48e7ddcfd7775aecd79a409a0c7`. The complete frozen reproduction uses its documentation successor `ccc07b55ca215e207740d35e8aec5f38e8587fad`. Publication produced `c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf` with the same complete tree `ced42de816f6ddd818be5b4557c02df7d4999276`. A fresh bound run independently confirms that public execution identity; later CI or documentation commits do not replace it.

## Contents

| Evidence | Purpose |
| --- | --- |
| `v1-historical/` | Exact source manifest, unchanged-runner receipt, model table, scores, verification summary and compressed complete successful-run log. |
| `v1-release-0.5.5/` | The corresponding release-source evidence and the explicit historical-versus-release comparison. |
| `v2-training/` | Training source manifest, converted-data manifest, fresh model table, result hashes, platform record, independent numerical verification and compressed successful training log. |
| `v2-frozen/` | Original bytes of the reviewed plan, all twelve outcomes, native vector index, JSON-lines scores and compressed native/author logs. |
| `v2-publication/` | New public-commit plan, execution receipt, all twelve outcomes, native index, scores and compressed native/author logs. |
| `publication-frozen-comparison.json` | Exact public source/tree and plan identity, successful exit, vector equality, all finite native values and equality of all twelve archived outcomes. |
| `frozen-publication-plan-review-20261214.json` | Independent review of the public-commit plan before that execution. |
| `current-training-comparison.json` | Field-level comparison with the frozen training table, including rounding and timing differences. |
| `current-frozen-comparison.json` | Full native-file hash and equality of all twelve archived result objects. |
| `frozen-plan-review-20261214.json` | The concrete source/model/interval review recorded before the frozen reproduction. It covers this run only. |
| `silverbox-scorer-fix-validation.json` | The two CLI regression controls at the original, metadata-only and fully corrected scorer stages, with the original audit file inventory. |
| `scorer-controls/` | Compressed red/green test logs and the deliberately damaged-vector result, mutation description and failing-exit message. The negative values are software-test fixtures, not benchmark results. |
| `zenodo-v1-integrity-20261214.json` | Fresh downloads of both files from Zenodo record `25021937` match its published MD5 values and the repository v1 files byte for byte. The PDF layout text also matches. |

Every copied JSON, TSV, text receipt and plan preserves its original bytes. Logs are compressed losslessly with gzip and a fixed compression timestamp. The original source manifests and review records contain absolute host paths, which identify the audited execution environment. Those paths are historical labels and are not usable reproduction commands; use the portable addendum instead. In particular, changing the saved plan to replace paths would invalidate its recorded SHA-256 binding.

This is a compact selection, not a claim that every file listed in an original audit inventory is duplicated here. The original source-model snapshots and native vectors are already public in the [12 December evidence](../refinement-20261212/official-evaluation/evidence/). Both 14 December native files are identical to the historical file, so additional large copies are unnecessary. The deliberately damaged vector can be regenerated by the committed CLI regression test; its result and exact mutation remain included here.

## Integrity and numerical checks

From this directory, verify the published file inventory with:

```bash
sha256sum -c SHA256SUMS
```

`SHA256SUMS` covers every file in this directory except itself. The public-source frozen plan hash is:

```text
c1f345ea0a55d0838f350a8e86b7d4faea87a553d275f54d70c2e96fcd24f88e
```

The native prediction file contains 376,652 doubles across two profiles, two arms and three segments. The historical compressed file can be checked without creating another copy:

```bash
gzip -dc ../refinement-20261212/official-evaluation/evidence/native-predictions.bin.gz \
  | sha256sum
```

Expected uncompressed SHA-256:

```text
297a76dfbeff9673451d73de4811faaaeb2f8e0b71b900ac778f432336937f6e
```

All twelve vectors are finite. The largest prediction difference from the independent analytic Python simulator is `3.608224830031759e-16 V`. Refined feedback RMSE in official segment order is:

```text
[0.22562572427189417; 0.29058941534566884; 0.23905769843807184] mV
```

The full-arrow linear control still worsens after refinement and remains present. The negative CLI fixture changes the first scored feedback/refined multisine sample by `+0.001 V`, updates the transport hash and verifies that the numerical check, rather than a stale transport hash, causes the failing process exit. Exactly one of twelve verification rows fails in that control; all twelve rows remain retained.

## Scope

The audit reused numerical packages and cached Maven artifacts. It covers the identified source builds, data-dependent research tests, independent scorers and two executable scorer regression controls. It does not claim a clean virtual-machine deployment, a fresh full-project CI run, a new performance measurement, general stability or global optimality. Report v2.1 supplies the same v2 method and benchmark values with verified execution instructions. The original v1 DOI remains [10.5281/zenodo.25021937](https://doi.org/10.5281/zenodo.25021937); the update's curator acceptance remains pending.
