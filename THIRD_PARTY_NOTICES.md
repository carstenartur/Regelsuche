# Third Party Notices

## OEIS sequence data

The selected OEIS entries and their numeric derivatives in the recurrence tests and supporting analysis are provided under CC BY-SA 4.0 by the OEIS Foundation and its contributors. The source revision, original A-numbers, record hashes, transformations and affected fixture paths are described in the [OEIS panel and attribution](docs/research/oeis-recurrences/README.md). [Official repository and licence](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216)

The [independent sequence panel](docs/research/sequence-generators/protocol.md), its `inputs.tsv`, `answers.tsv` and numeric extracts use the same OEIS revision, contributors and CC BY-SA 4.0 terms. The [entry list](docs/research/sequence-generators/sources.tsv) identifies every A-number, original record hash and offset.

## Sandbox affine integral domain analysis

`IntegralDomainAnalysis` in the optimization SDK incorporates the affine range
calculation from Sandbox's `IntegralMathematicalDomain` (Copyright 2026 Carsten
Hammer), preserving its EPL-2.0 license. The license text is retained in
`regelsuche-optimization-sdk/src/main/resources/META-INF/licenses/Sandbox-EPL-2.0.txt`
and included, together with these notices, in the standalone binary, sources,
Javadoc and distribution archives. The source is available in this repository.

## Embedded GraalPy and SymPy factorization runtime

The optional `regelsuche-math-sympy` module embeds the following pinned runtime
components and Python packages:

- GraalPy / GraalPy Extensions 25.6.5.1 — Universal Permissive License 1.0;
- SymPy 1.14.0 — BSD 3-Clause (New BSD) License;
- mpmath 1.3.0 — BSD 3-Clause (New BSD) License.

Use: in-process execution of the optional SymPy factorization adapter through a
module-specific GraalPy virtual filesystem. The exact Python dependency closure
is retained in `regelsuche-math-sympy/graalpy.lock`.

The original license and third-party notice files distributed by these
components remain authoritative for their complete copyright and attribution
terms. Their inclusion does not transfer mathematical trust to the backend:
SymPy results remain untrusted proposals until Regelsuche independently
reconstructs the source polynomial.

## SymPy-derived knowledge packs

Source: SymPy project (https://www.sympy.org/)

License: BSD-3-Clause

Use: mathematical identities and reimplemented declarative rewrite patterns in the following knowledge packs:
- `sympy-polynomial-basic` — validated polynomial factoring rules, disabled by default
- `sympy-trig-basic` — candidate trigonometric identity rules, disabled by default
- `sympy-trigonometry-basic` — candidate trigonometric identity rules, disabled by default
- `sympy-log-basic` — candidate logarithmic identity rules, disabled by default
- `sympy-rational-basic` — candidate rational expression rules, disabled by default

Original code is not copied into Regelsuche unless a rule is explicitly marked `TRANSLATED_CODE`. The initial SymPy-derived rules are marked `REIMPLEMENTED_RULE`: they are declarative mathematical identities reviewed for this project, not verbatim SymPy source code.

## External mathematical SDK test data

Marco Polo Moreno de Souza published *Data for: Investigating nonlinear dynamics in a mass-spring oscillator using real-time computer vision*, version 1. The discovery SDK test fixture `zenodo23121777/time-displacement.tsv` extracts the original time and displacement columns of the main recording, omits the derived velocity and uses English column headers and LF line endings. The data are licensed under Creative Commons Attribution 4.0 International. [Original dataset, DOI 10.5281/zenodo.23121777](https://zenodo.org/records/23121777) · [CC BY 4.0 license](https://creativecommons.org/licenses/by/4.0/)

Alexander Heaton and Isabelle Shankar published the rational Gram matrix and basis permutation for *An SOS counterexample to an inequality of symmetric functions*. The optimization SDK test fixture `mathrepo-sos/gram.tsv` records mathematical values from their example in the published, permuted monomial order. The MathRepo project page identifies the authors and supplies the original objects without specifying an individual license. [MathRepo project and original files](https://mathrepo.mis.mpg.de/soscounterexample/) · [Publication, DOI 10.1016/j.jpaa.2020.106656](https://doi.org/10.1016/j.jpaa.2020.106656)

## Konstanz energy time series

The [hourly energy study data](research/benchmarks/energy-control/data/SOURCES.md)
combine CoSSMic household data from Open Power System Data (2020-04-15)
with hourly observations by Deutscher Wetterdienst, Climate Data Center.
The derived CSV is distributed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
The linked source note describes the transformations, input versions and attribution.
