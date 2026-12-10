# Historical SRBench transfer protocol — 2026-12-10

Freeze before fitting: evaluate existing shared-subexpression search, the translated-response extension, and subsequent short-coefficient recovery on the four historical CAVA/PMLB tables previously used in `surface-pysr90`. Use the same input SHA-256 values, feature order, exact train/test row indices, and seeds42/137/2026 from the archived manifest. This is historical transfer, not a fresh blind benchmark.

Arms: `robust/cv_regularized` (historical reproduction control), `shared/cv_regularized`, `translated/cv_regularized`, and `recovered/cv_regularized`. Each receives90seconds total including Python/Java startup, one pinned logicalCPU, the same deterministic Java search budget per fold, two repeats of three folds with seed41871, and unchanged regularized-surface/stability settings. The profiles are cumulative except robust, which independently adds robust fitting to shared. Compare translated against shared, recovered against translated, and recovered against shared; do not attribute robust-versus-shared differences to the new features.

The original archived PySR90 predictions may be reused only after checking all four data hashes, all12 split-index lists/feature orders, budget and solver versions. Recompute its R²/MAE from saved predictions and present invalid runs separately. Do not compare old PySR wall time to current SDK wall time as a fresh timing result. Do not refit PySR, change operators, tune thresholds, or rerun failed primary fits.

Record every result including failures, R², MAE, full formula, CV scores/winner/rejections, training/test counts, fit and outer wall times. R² equality tolerance1e-9; wins/losses are descriptive because split rows overlap. Selection uses only training rows; held-out targets remain in the parent scorer. Success requires technical validity and truthful reporting; negative transfer is a valid result and must remain visible.

The only adapter change permits the two already implemented Java profiles. No mathematical implementation, default profile, selection threshold, or data preparation is changed.
