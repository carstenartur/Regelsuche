# Bidirectional equation search: protocol fixed before the first run

Source: Voigt, Wenig, Habeck and Giesen, *HybridSR: Efficiently Guiding
Search-based Symbolic Regression*, arXiv:2612.12051v1, 7 December 2026,
<https://arxiv.org/abs/2612.12051>, section 3.1.

The implementation studies the bidirectional candidate generator. Input trees
and fitting-only archive seeds meet reversible transformations of the response
up to an affine relation. Reconstruction and the existing fitter operate on the
original response. This is not a reproduction of the complete six-strategy
HybridSR system or its LLM orchestrator.

## Comparison

Three arms use the existing cumulative `translated` profile: broad search,
joint pairs, recombination, expanded/projected coordinates, short decimals,
nested coordinates, inner coefficients, shared subexpressions and translated
responses. Arm `native` adds no provider; `forward` adds the same generator
with zero backward depth; `bidirectional` enables the inverse response paths.
All arms use the same fitting/validation split. The two provider arms use
identical candidate, fitting-node and preprocessing ceilings; unused work is
reported, not artificially consumed. Native search has the same existing caps.

The fixed targeted panel contains ten signal families, two independent seeds
(19071 and 39043), and affine/noise controls at both seeds. The families combine
square root, exponential, logarithm and trigonometric coordinates with input
dependent products, quotients and translations. These families test the
proposed capability and are not an external benchmark or evidence of global
competitive superiority. No formula identifier or reference expression is
passed to the solver.

Each draw supplies 144 fitting/validation rows on `[0.5, 1.5]^3`. After the
solver returns, 128 fresh interpolation points and 128 extrapolation points
on `[1.55, 1.95]^3` are evaluated without any coefficient refit. A signal
counts as recovered only if both normalized squared errors are at most
`1e-10`. Independent noise must not count as recovery. The selected model,
best available candidate, preprocessing work and elapsed time are retained.
The desired ten percentage point improvement is a research target, not a
condition that may be enforced by removing failures or changing the panel.

Run the local Maven test `BidirectionalEquationStudyTest`. Output is written
as UTF-8 TSV when `-Dregelsuche.hybrid.study.output=/absolute/path.tsv` is set.
The report must preserve all gains, losses and control results, even if the
desired improvement is not reached. Default search profiles remain unchanged.
