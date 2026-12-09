# Paired public qualification for the ERBench stability selector

Freeze the `joint` and `stable` profiles before external scoring. Both receive the same anonymous matrices, one logical CPU and 45 seconds per fit. `stable` adds selection over the candidates of `joint`. Log the source revision, every training digest and both complete model tables before opening the scoring directory.

Use public ERBench revision `95bf15c27de68c3f170ca6140d2e4a811c60344f`. Select holdout positions 880 through 911 inclusive in the existing structure-digest order. Keep both standard seeds, 41871 and 99173. The positions differ from the earlier stress study at 500–531 and 800–863. This is a public development experiment covering 32 families and 64 draws. The two draws within each family are related.

The primary endpoints are the number of draws with a nonfinite prediction or training-scaled external RMSE above one million, and the change in official symbolic recovery. Use the training median and maximum absolute deviation from it for scaling, with a floor of 1e-12. Preserve individual outcomes, paired wins and losses and the number of independent affected families. Report the nearest-rank 95th and 99th percentiles and the maximum scaled RMSE. Numerical agreement requires every external point to pass the stress study's tolerance of 1e-6 absolute plus 1e-6 relative. Identical predictions in both arms have identical recovery. Evaluate changed pairs with the pinned organizer scorer. Timeout, missing score or failed fit leaves the blind-entry decision undetermined.

Recommend a new private entry only if fewer draws cross the primary error threshold, net recovery is nonnegative, and every changed pair is scored. This rule controls the decision to enter. The public experiment supplies no private score or Pareto rank. A private entry requires a new organizer bundle. Keep that bundle and its ID outside the repository.

## Local replay

Build the SDK with Java 25 and `mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile`. With the public ERBench repository checked out at the revision above and its Python dependencies installed, run `python3 docs/research/erbench/stable-selection/qualify.py /path/to/erbench target/erbench-public-comparison`. The output directory must be new. It holds all frozen formula tables, numerical scores, the scorer outcomes for changed pairs and `summary.json`. The earlier training-median guard is retained as a third, numerical control.
