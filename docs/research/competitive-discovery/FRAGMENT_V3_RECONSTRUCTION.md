# Version-3 source reconstruction record

Recorded before executing the reconstructed version-3 panel on 2026-12-10.

The original version-3 test-source edits and raw case rows were lost with the
previous executor. The unchanged [frozen protocol](FRAGMENT_PROTOCOL_V3.md)
was recovered separately. That file is copied byte for byte from the recovered
`docs/research/validated-strategies/TRANSFER_PROTOCOL.md`; its original wording
has not been rewritten in response to any result.

This reconstruction starts from
`577c4f8b7af29e6432cdd36f355c666924abbc97`, the available
`feature/scientific-learning-certificates-20261210` source. The existing
version-1/version-2 runner supplies the archive, calibration, controls,
standard portfolio, arm rotation, metrics and output format. Only an explicit
version-3 branch is restored: seeds 3163 and 9241, the declared rational and
exponential outer parents, frozen action memory on all confirmation tasks,
and a direct `RecursiveFormulaSearch` comparator with four allowed generations
and otherwise identical optional ceilings. Calibration continues to call the
unchanged previous development-family generator at seed 83901. Optional work
sums both `provider_learned_fragments` and `recursive_formula` diagnostic
stages, so the direct comparator cannot appear to have zero optional work.
No production learning or fitting implementation is changed.

The study has no performance-gain assertion. It verifies the declared
candidate/evaluation bounds and that version-3 fragment memory stays frozen.
A source/protocol commit will be made before the first measurement. Two
complete executions will be preserved separately, with equality checked for
every emitted case field except the observed call time. Calibration work and
action statistics will also be compared separately from calibration time.

The historical aggregate negative result was already known when this source
was reconstructed. It is context, not a reconstruction target or an expected
value assertion. Neither implementation, calibration, archive, budget nor
threshold will be tuned to obtain those aggregates. Any discrepancy must be
reported as observed.

## Identity limitation

A repeat of this committed reconstruction can establish deterministic replay
of this reconstruction. Without the lost original source and raw rows, it
cannot establish byte identity with the original version-3 implementation,
row-for-row replay of the lost run, or a new prospectively unseen confirmation
panel. The resulting report must keep these distinctions explicit, retain
all failed cases and controls, and identify the frozen source commit.
