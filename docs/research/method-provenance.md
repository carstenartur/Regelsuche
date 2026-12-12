# Scientific provenance of implemented methods

Regelsuche credits published mathematical and computational ideas at their implementation
and in the associated research record. A working implementation, an integration change,
and a new scientific method are different contributions. Attribution must state which
contribution the evidence supports.

The machine-readable bibliography is [references.bib](references.bib). The entries below
refer to the versions inspected on 11–12 December 2026. The three December 2026 manuscripts
are preprints. Their versioned arXiv links are the primary references; an anticipated
conference or journal appearance must not be presented as an accepted publication.

## Adopted mechanisms

| Regelsuche implementation | Primary source and exact location | Implemented adaptation and boundary |
| --- | --- | --- |
| `BidirectionalEquationCandidates` | Voigt, Wenig, Habeck and Giesen, *HybridSR: Efficiently Guiding Search-based Symbolic Regression*, arXiv:2612.12051v1, §3.1, bidirectional search. | Bounded forward/backward formula generation and affine matching, followed by inversion into portable formula candidates. Regelsuche supplies its own finite grammar, work accounting and downstream fitter/holdouts. This does not implement the paper's complete strategy portfolio or LLM orchestrator. |
| `DarbouxPolynomials` and `DarbouxSupport` | Duarte, Fagundes, Martins and da Mota, *Prescribing the Cofactor*, arXiv:2612.09890v1, Eq. (2), §5.1, Theorem 4.1 and §5.4, Proposition 5.6. | Exact prescribed-cofactor nullspace solves, finite cofactor-grid enumeration, supplied rational singularity constraints and inverse integrating factors. Identity verification is separate from search completeness. Face branching and unrestricted algebraic closure from the full SCoPe algorithm are absent. |
| `DarbouxSpectralSearch` and `DarbouxIntegrals` | Duarte et al., arXiv:2612.09890v1, Corollary 4.4, closure C1, section 1.1/equation (3). | Exact rational full-rank spectral interpolation and an adapted polynomial-plus-log integral ansatz. Original-field derivative verification and explicit nonzero-factor domains; no full face-family/algebraic closure claim. [Qualification](darboux-extensions-20261212/README.md). |
| Newton support restriction in `DarbouxSupport` | Chèze, *Darboux theory of integrability in the sparse case*, J. Differential Equations 257(2), 601–609 (2014), DOI 10.1016/j.jde.2014.04.012, Proposition 6 (§2.1 of the author's preprint). | Credit the original support theorem as well as its use in SCoPe. Regelsuche uses a bounded exact rational planar implementation; the source theorem is more general. |
| `InverseOscillatorDesign` and `BoundedAffineProjection` | Paul, Wong, Chaplain, Li and Horsley, *Inverse-designed acoustic scattering through time-varying oscillator dynamics*, arXiv:2612.12898v1, Eqs. (9), (10), (13), and Appendix A, Eq. (14). | Rearrangement of oscillator dynamics into an affine control constraint and scaled distance from reference controls. Regelsuche supplies box constraints, bounded numerical projection and independent trajectory validation for a supplied forcing function. Acoustic feedback, propagation, delays, calibration and finite-element experiments from the paper are outside this model. |

| `BoundedAffineScheduleProjection` and `AffineScheduleSolver` | Boyle and Dykstra, *A Method for Finding Projections onto the Intersection of Convex Sets in Hilbert Spaces* (1986), pp. 28–47, DOI 10.1007/978-1-4613-9940-7_3; Birgin and Raydan, *Robust Stopping Criteria for Dykstra's Algorithm*, SIAM J. Scientific Computing 26(4), 1405–1414 (2005), DOI 10.1137/03060062X. | Independent implementation of cyclic corrected projections onto boxes, affine equalities and whole upper/lower slew chains in scaled schedule coordinates. Own original-unit residual checks and numerical duality-gap termination avoid iterate-change-only acceptance. Finite budgets, local infeasibility witnesses and independent small active-set comparison are Regelsuche contracts. Numerical optimality is not an interval certificate or a robust-control/stability theorem. |

| `MonotoneChainProjection` | Yeganova and Wilbur, *Isotonic Regression under Lipschitz Constraint* (2009), §2, DOI 10.1007/s10957-008-9477-0. | Ordinary equal-weight PAVA projects the shifted upper/lower rate chains. This independently written helper does not implement the article's separate LPAV algorithm. Nonnegative edge multipliers retain finite dual support for the unbounded cones. |
| `AffineSchedulePolisher` | Dual active-set background: Goldfarb and Idnani, *A Numerically Stable Dual Method for Solving Strictly Convex Quadratic Programs* (1983), DOI 10.1007/BF02591962; metadata and abstract inspected. | Own bounded active-face proposal reusing Regelsuche's existing column-pivoted QR. At most 256 scalar coordinates and 128 face attempts within the unchanged work/memory budget. Face selection, cycling/rank fallback and independent primal/dual acceptance are explicit; the full published method and its factor-update machinery are not implemented or claimed. |

Primary texts: [HybridSR](https://arxiv.org/abs/2612.12051v1),
[SCoPe](https://arxiv.org/abs/2612.09890v1),
[inverse oscillator design](https://arxiv.org/abs/2612.12898v1), and
[Chèze's primary preprint](https://www.math.univ-toulouse.fr/~cheze/cheze_darboux-jouanolou-sparse-web.pdf).
The author's [publication list](https://www.math.univ-toulouse.fr/~cheze/mespublis.html)
identifies the final journal publication of the latter.

These are independent implementations of described methods in Regelsuche's mathematical
types and execution contracts. A paper's availability or distribution license does not
establish a license for an accompanying software implementation. Any future reuse of
source code must record its upstream path, revision and applicable license separately.

## Record required for each adopted method

An implementation's class or method documentation should name the bibliography key,
versioned source URL and relevant equation, theorem, algorithm or section. Its research
record must supply the following information:

| Record | Content |
| --- | --- |
| Source | Authors, title, year, exact inspected version, stable URL/DOI and method location. Include an original theorem source when identified. |
| Adaptation | The mechanism implemented and its correspondence to the source. |
| Regelsuche contribution | The particular representation, algorithmic adaptation, contracts, integration, verifier or experiment introduced here. |
| Scope | Assumptions, arithmetic, input information, finite search domain, resource bounds, omitted stages and unsupported conclusions. |
| Implementation provenance | Independent implementation, or exact upstream code revision and license for reused source. |
| Experiment | Frozen protocol, comparison baseline, data revisions/splits/seeds, budgets, chosen metrics, all outcomes and failure handling. |
| Reproduction | Source commit/tree and manifest, tested artifact hashes, environment and commands, raw results, and the independence limits of replay. |

Use the existing strategy-index sections **Hypothesis, Implementation, Evidence and
Conclusion** to distinguish a proposal from a measured finding. Link a strategy to its
method record and bibliography. A later documentation or integration change must not
silently replace the source identity attached to an earlier experiment. Re-run the
relevant experiment when a change can alter the claimed result; otherwise retain the
historical receipt and describe the new integration verification separately.

## Claims and citations in papers

Cite the adopted method for its mathematical idea, the exact Regelsuche software version
for its implementation, and the frozen experiment for the numerical result. Keep upstream
method authors in the references; that does not make them authors of the Regelsuche code.
An exact Darboux identity for an input rational field proves that identity in that model.
It does not prove that the field is the physical law behind measured data. A successful
oscillator projection proves pointwise feasibility within its numerical tolerance; a
trajectory-acceptance result additionally describes its particular forward-validation
grid and error threshold. Neither is an unrestricted physical guarantee.

A targeted panel supports a conclusion about that panel. A competition claim requires
the corresponding official tasks, protocol and independent score. A speed claim needs
a stated timing or work metric, comparable inputs and budgets, and failure/tail accounting.
In particular, exact supplied derivatives in inverse design are additional information
and must remain explicit when comparing with forward fitting.

See [CITATION.md](../../CITATION.md) for citing the software and
[literature references](../literature-references.md) for sources attached to derived rules.
