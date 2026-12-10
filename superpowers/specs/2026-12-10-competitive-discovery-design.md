# Competitive discovery improvements

## Intent and authority

Carsten requested implementation of the previously recommended improvements, a search of the usual publication sources, and investigation of larger changes where substantial gains appear possible. The goal is broad competitive advantage; achieving that goal must be established by experiments. The request authorizes implementation and routine reversible development work. It does not extend the earlier PR-specific administrative merge exceptions or authorize new external messages.

## Constraints

- Java 25; mathematical algorithms remain in `regelsuche-math-algorithms`, with discovery/SDK orchestration above them.
- Local Maven verification, strict warnings, cached dependencies, thematic commits and PRs.
- No task identifiers, reference formulas, hidden targets or future sequence terms may guide discovery.
- Keep benchmark results, synthetic mechanism tests, and untested hypotheses distinct.
- Preserve existing defaults where broad comparison is absent or results are mixed.
- Report errors, unsupported cases, abstentions, timeouts and regressions with their denominators.
- Update the relevant strategy entry with hypothesis, implementation, evidence and consequence.

## Starting evidence

Main is `36ead748d6874662d1d519a31b1dc8da6eef7586`. The recent adaptive ERBench profiles add no hits over `shared`; 22 of 34 previously fresh cases lack a passing candidate. Composed-coordinate discovery improves numerical LLM-SRBench results but can reduce strict identities. TM-OEIS has a bounded sparse implicit search, leaving larger polynomial relations unexplored. The extrapolation selector already combines intervals and random probes, but its sampling fallback can miss narrow invalid regions. These are development observations, not new blind results.

## Approaches and decisions

Increasing the existing search budget has already failed to improve the measured ERBench panels, so repeating it is not the selected approach. Replacing the complete solver with a neural or large-language-model controller would add model, cost and reproducibility dependencies before the current gaps are isolated. The selected approach is a portfolio of independently testable general capabilities, with larger algebraic and compositional changes kept optional until evidence supports promotion. These are implementation decisions made under the user's broad request.

## Workstreams

1. **Formula structure and exactness:** general recovery of simple coefficients after all candidate sources; translated nonlinear responses with an affine argument spanning multiple inputs. Existing candidates remain available. Formula repair must be qualified on fitting data and both internal validation folds.
2. **Extrapolation:** use interval enclosures to focus a bounded search for actual nonfinite prediction witnesses. An inconclusive interval alone must not eliminate a model in the heuristic selector. The existing strict supplied-domain API and the near-exact/validation-quality protections remain intact.
3. **Exact sequences:** bounded polynomial vanishing relations with more terms and degree than the current sparse search, exact arithmetic, held-out replay and unique integer continuation. Keep an explicit optional entry point and preserve abstention.
4. **Research and fair comparisons:** primary-source inventory with publication dates and implementation relevance; complete DiscoverPhysics evaluation accounting and source/configuration manifests. Inspect unsupported physics contracts before proposing or implementing shared mathematical support.
5. **Integration:** review each mathematical change independently, run meaningful local tests and transfer comparisons, update research evidence, and publish small reviewable PRs where authorized. Existing PR #1605 is handled separately under its actual current checks and review rules.

## Evaluation boundaries

Each new mechanism gets a declared transfer panel and negative controls before execution. Manufactured families demonstrate mechanism coverage, not an external benchmark win. Existing public ERBench/LLM-SRBench/TM-OEIS data are historical diagnostics once inspected. A new private ERBench score requires a fresh organizer package. Silverbox acceptance is an external process; an already reproduced result and public technical report do not imply acceptance.

## Larger changes to investigate

The literature review covers arXiv, OpenReview, PMLR, Zenodo, reference repositories including OpenAI/math, OEIS and mathematical reference sources. Particular attention goes to nonlinear response inversion, discrete symbolic repair, exact vanishing ideals, weak-form dynamics and structure uncertainty. Any promising implementation is tied to a concrete failure mode and a falsifiable comparison.
