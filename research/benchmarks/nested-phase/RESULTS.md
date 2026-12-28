# Reversible portfolio with nested phase recovery

28 December 2026 · [Java 25 run](https://github.com/carstenartur/Regelsuche/actions/runs/52298844469) on [299475f6](https://github.com/carstenartur/Regelsuche/commit/299475f67de12cf232544de891c891890492c3a0). All 22 targeted tests passed. [Recorded summaries](summary.log) include the two prior hashes, charged work, termination counts and gains and losses. The [four case-level TSVs](https://github.com/carstenartur/Regelsuche/actions/runs/52298844469/artifacts/18050684039) have seven-day retention. Their ZIP digest as reported by Actions is `6bfc9090fc89804e5c96c4c46097ee056dacd09ae44eb54a363aeffdbbd9f791`.

## Main result

The [historical 38-hit configuration](../../../docs/research/affine-join-20261221/README.md) was reproduced with regenerated priors, the standard reversible portfolio and interval-based final selection. All 444 training hashes matched. Original, dual and nested recovered exactly the same 38 historical IDs in this run. All 1,332 portfolio fits completed. The standalone inverse provider alone scored zero on this panel. It reached its generation cap 12, 12 and 19 times respectively.

| Selected model | Original | Dual anchors | Nested and robust |
|---|---:|---:|---:|
| Historical, 444 | 38 | 38 | 38 |
| Synthetic, 360 | 130 | 164 | 220 |
| Sine, 40 | 18 | 33 | 33 |
| Cosine, 40 | 17 | 36 | 36 |
| Sine containing sine, 40 | 15 | 15 | 34 |
| Cosine containing tanh, 40 | 0 | 0 | 37 |
| Exponential and square, 80 | 80 | 80 | 80 |
| Noisy training, 120 | 0 | 0 | 0 |

All 56 strict gains over dual anchors come from the two clean nested families. No strict successes were lost against either control. The synthetic rows below the total are its subsets. The first six families are development data from the earlier study. The three added families use fresh draws targeting the implementation. This is a numerical generalization check within the tested structures, not evidence for a leaderboard gain or proof of a symbolic identity.

## Effect of training noise

Each row uses 40 draws, Gaussian training noise with standard deviation 0.0001, and clean external labels. These are secondary error metrics. The strict pointwise tolerance is unchanged.

| Family | Median RMSE, original and dual | Median RMSE, nested | RMSE at most 0.0001, original / dual / nested |
|---|---:|---:|---:|
| Sine | 0.721718 | 0.00002683 | 3 / 3 / 34 |
| Cosine | 0.720033 | 0.00002643 | 1 / 1 / 33 |
| Nested sine | 0.703257 | 0.00002813 | 0 / 0 / 34 |

The count below the secondary threshold rose from 4 to 101 out of 120. The summary alone cannot establish that all four previous approximate successes survived. Parameter estimates can still miss the much stricter pointwise tolerance. Noisy training was evaluated against a single noise scale. No claim is made for sparse outliers or arbitrary measured signals.

## Resource comparison

| Calling-thread CPU in seconds | Original | Dual anchors | Nested and robust |
|---|---:|---:|---:|
| Historical portfolio | 109.060 | 108.883 | 108.736 |
| Synthetic portfolio | 59.923 | 59.885 | 59.735 |
| Total | 168.983 | 168.768 | 168.471 |

[Protocol](README.md) fixes identical ceilings across arms. Actual generation work rose slightly from the original to the nested arm. Total time is a single measurement and does not establish a speed advantage. No deadline was reached. The synthetic standalone provider improved from 112 to 145 to 216 strict wins, separate from the selected portfolio counts.

## Decision

Keep the extension optional. The paired result supports using it for oscillatory data. The historical comparison offers no reason for a new ERBench submission. Branch-local refinement can converge to an incorrect phase for aliased data. The current noise screen assumes roughly unit-amplitude signals. A study of other amplitudes and noise scales would be needed for broader applicability.
