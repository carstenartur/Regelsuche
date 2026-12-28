# Paired phase-anchor study

Run `bash research/benchmarks/dual-phase-anchors/run.sh` from a clean checkout with Java 25, Maven and Python 3.12. Use a disposable working directory. Delete the generated panel before repeating. The Java provider is opt-in via `AdaptiveInverseCandidates.dualAnchors()`. The original constructor remains the control. No submission is involved.

Both arms allow 196 (m,n) pairs per sine/cosine operator and four for square. The control searches the widest pair relative to the first point. The experiment keeps 64 pairs there and reserves 132 for the closest pair retaining at least 1/16 of the maximum absolute determinant. The second anchor scan is charged. Identical anchors revert to the full wide grid. The small grid is asymmetric, so coordinate order can matter. No branch selection uses scoring labels.

The standalone provider has three million generation units. The portfolio uses the paths configuration of the historical Compare driver, 20 million generation units and a 30 second deadline per fit. It scores the parsimonious model with best as fallback. Fit order alternates. CPU times are measured on the calling thread, independent of the operation caps. Equal caps do not imply identical consumption. Inspect termination statuses before attributing gains.

The 444 IDs are selected from the translated rows with no passing rank. Original training hashes must match. External data come from the same pinned author generator. Separately, six synthetic families have 40 fresh draws each, including clean cosine, nested phase, two controls and a training noise stress case. A numerical success requires every external point within 1e-8 + 1e-6 times the absolute target. This does not certify symbolic equivalence.

TSV columns are case, mode, then success, work, CPU ns and status for the control followed by the same four fields for dual anchors. The original source is pinned in panel.py and run.sh. AI assistance was used for implementation and experimental design.
