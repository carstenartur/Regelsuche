# Exact first integrals and rational spectral cofactors

Enable the existing provider `de.regelsuche.sdk.discovery.DarbouxDomainProvider`
and select `darboux-analysis@v1` in the ordinary CLI or host-enabled workbench.
The [predator-prey input](darboux-predator-prey-integral.json) constructs
`x+y-log|x|-log|y|` from two exact, independently checked factors. It applies
on each real connected component with `x != 0` and `y != 0`.

```bash
/path/to/regelsuche/bin/regelsuche domains run \
  de.regelsuche.sdk.discovery.DarbouxDomainProvider \
  darboux-analysis@v1 predator-prey \
  docs/discovery/darboux-predator-prey-integral.json integral-evidence.json tiny
```

| Request operation | Exact meaning |
| --- | --- |
| `FIRST_INTEGRALS` | Supply exact Darboux factors and search a polynomial-plus-log ansatz; no singularity list. |
| `SPECTRAL_COFACTORS` | Supply rational singularities; enumerate rational cofactors through exact full-rank spectral interpolation. No coefficient grid is needed. |
| `SPECTRAL_FIRST_INTEGRALS` | Compose spectral factor discovery and integral construction under one work limit. |
| `AUTOMATIC_SPECTRAL_COFACTORS` | Derive rational singularities for supported field classes, then run C1. Supply an empty point list. |
| `AUTOMATIC_SPECTRAL_FIRST_INTEGRALS` | Compose automatic rational points, C1 and first-integral construction under the same allowance. |

The degree is at most eight; a pure logarithmic ansatz may use degree zero.
An integral request admits at most 32 supplied factors. Spectral requests admit
at most 32 supplied points, verify them against the field and explicitly report
insufficient interpolation rank. Their output is complete only for rational
cofactors within the stated degree after complete enumeration. General algebraic
singularity solving and full SCoPe face-family closure are not provided.

Automatic point discovery supports separated quadratic fields `x'=P(x), y'=Q(y)`
and bilinear fields with support contained in `{1,x,y,xy}`. Its completeness
concerns rational points only. It reports unsupported fields, nonisolated sets,
an identically zero elimination polynomial and resource limits as inconclusive.
Points are substituted into both original components before retention. The
subsequent C1 step still requires full interpolation rank; automatically finding
the predator-prey points does not remove that field's rank deficiency.

The SDK adapter `DarbouxDiscovery.analyze(request, cancellation)` delegates to
the shared workflow. `DarbouxDiscovery.analysisDomain(cancellation)` supplies
the typed ordinary discovery binding. Read the resulting whole-run payload with
`DarbouxDiscovery.analysisEvidence(run)`. Recheck imported identities through
`DarbouxDiscovery.verifyIdentities(evidence, limits, cancellation)`; hashes alone
do not establish truth or provenance, and identity replay does not prove search
completeness. The domain payload key is `darbouxAnalysisRun`.

The ordinary platform graph budget is distinct from the explicitly declared
mathematical work/storage/time limits. Complete empty and interrupted partial
runs retain their evidence. Alternative logarithmic and factored rational
representations are not independent conservation laws. These identities concern
the declared exact field; validation of an estimated physical model is separate.

See the [source-bound study and reproduction](../research/darboux-extensions-20261212/README.md)
for positive controls, negative cases, limitations and scholarly attribution.
