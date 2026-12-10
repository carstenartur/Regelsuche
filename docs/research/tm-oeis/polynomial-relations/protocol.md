# Bounded polynomial sequence relations: frozen protocol

Recorded before evaluating the new search, 2026-12-10.

## Hypothesis and implementation envelope

Incremental exact elimination of monomial evaluation columns can discover relations with more than three terms without enumerating every support. The search uses total degree at most three, lag order at most six, at most eight nonzero primitive coefficients of magnitude at most 256, and unique integer continuation. Leading monomials of vanishing relations prune divisible later monomials. This is a bounded relation finder inspired by Möller–Buchberger, not a claim to compute the complete vanishing ideal or to reproduce MoadeeB.

All proposals use only the training prefix. At least five remaining prefix terms must be regenerated without teacher forcing. Earlier portfolio decisions, including ambiguity, retain priority. The extension is opt-in.

## Checks and transfer

Regression examples cover exact nonzero relations with four or more terms, a rational bilinear recurrence beyond lag four, corrupted holdout, singular/nonintegral/ambiguous roots, negative first indices, defensive copies, work and bit limits. These are development tests, not independent evidence of competitive superiority.

The paired external panel is the first 256 keys in SHA-256 order of `Regelsuche-polynomial-relations-20261210/<identifier>` from the pinned TM-OEIS file with SHA-256 `77b1a4d202e1e3bd489fbc2b860be4b9b1c1d438e83094ebe1137d153fc0f98e`. All methods receive only 25 anonymized values and forecast ten more. Arms are the previous SDK with all three optional families (step differences, sparse implicit relations, radix values), that SDK plus this extension, and the pinned original Diofantos. Each task gets five seconds on one logical CPU; timeouts count as abstentions and are reported separately. Startup and warmup are reported separately. No formula or parameter may be changed after inspecting this panel's scores. The previous TM-OEIS corpus is exposed development data; the new sampling order does not make it an unseen dataset.

Additional negative controls use 256 independently seeded uniform integer prefixes with 35 values in [-1000,1000], generated with Python Random seed 20261210. Count all complete ten-term forecasts as correct or wrong; do not hide false predictions behind numerical tolerances. Report actual executed coverage and any unavailable competitor rather than substituting a literature score.

The broader architectural direction is supported by Gec, Džeroski and Todorovski, *Discovery of Exact Equations via Computing the Gröbner Basis*, Machine Learning (2026), DOI [10.1007/s10994-026-07112-z](https://doi.org/10.1007/s10994-026-07112-z). Exact fit alone does not establish a sequence identity for all indices.

## Implementation amendment before score access

The first development implementation exhausted two million work units in fraction-free elimination on the Somos-5 example. Proposals now use incremental elimination modulo 1,000,000,007 and 1,000,000,009, bounded rational reconstruction, and exact original-value replay before acceptance. An unlucky prime can reduce coverage but cannot make an incorrect relation pass exact verification. This still does not claim a complete Gröbner basis. A deterministic development check learns Somos-5 from 30 observations; it abstains with 25. This known limitation is retained and does not change the registered 25-term external protocol.

The external panel is split into four consecutive 64-case shards for execution. Each worker is pinned to one logical CPU (5, 6, 7, or 8), and every arm uses the same case-to-CPU assignment. Four independent cases may run concurrently. No score or external target is opened before the implementation commit is frozen. Runtime comparisons remain conditional on this shared host; record wall time, timeouts, and startup separately.
