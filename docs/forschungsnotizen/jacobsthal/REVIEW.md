# Independent review request · Relative Jacobsthal count

23 December 2026 · Draft · Substantial generative AI assistance in derivation, writing, literature search and Lean code.

We welcome an independent number theorist's assessment in the draft PR. Please identify the commit, state any involvement in the derivation, and report mathematical correctness, prior art and formal coverage separately. No independent review has been recorded.

Read [the English argument](english.html#relative) or [the German argument](index.html#relative). The November PDF is historical. The new statement concerns every interval, including negative origins, and every positive modulus with the stated bound on the number of distinct prime factors.

## Points to check

1. Does the quantifier order in the arbitrary-prime estimate allow fixing the genuine classes and then averaging every artificial class? Check the cutoff and the cost of the union, including very large prime factors.
2. Check both directions in the Euler product comparison. In particular, omitted large prime divisors increase the truncated density. Try a prime power, a primorial and m = 1.
3. Is this relative formulation already stated, possibly in the language of lower-bound sieves? Please give theorem and page for any equivalent or stronger result.
4. Is the correspondence between the mathematical proof and the Lean proof below correct? Record any remaining hypotheses and a minimal counterexample if applicable.

A useful review record includes reviewer, date, commit, scope, findings, unresolved objections and a public link. An ordinary CI pass or a machine review does not establish independent human review.

## Prior art checked on 23 December

| Source | Relevant distinction |
| --- | --- |
| [Banks, Ford and Tao, (1.12) and §1.7](https://arxiv.org/abs/1908.08613) | Minimum over assignments at a prescribed cutoff. Random residue classes are standard in this setting. |
| [Regelsuche #1436](https://github.com/carstenartur/Regelsuche/pull/1436) and [the December comment](https://github.com/mathcommunity/oai-math-revised/issues/97#issuecomment-7684842581) | Our earlier averaging argument gives one power of log log Y. Repository dates alone cannot establish priority. |
| [Banthia v0.2.1](https://github.com/anotb/erdos-687-log-gain/releases/tag/v0.2.1) | A fixed logarithmic saving for the gap bound already implies our earlier existential gap estimate. |
| [Yoon, Theorem 1.2](https://github.com/hoonseokyoon/prime-coverings/blob/169633a04d66f84de6bec4fbcf1285be6b6850ad/Solution.lean#L68-L76) | Count at a cutoff for a fixed logarithmic parameter. The theorem uses a small-prime product. |
| [xiao-qiu-qiu v2.0.0](https://github.com/xiao-qiu-qiu/jacobsthal-superlogarithmic-lean/releases/tag/v2.0.0) | Superlogarithmic gap estimate. A gap bound by itself gives only one survivor per guaranteed block. |
| [Banthia v0.3.0, §§1, 4–5](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/paper/rate.tex) | Uniform absolute count for arbitrary prime sets. This supplies the entire extra log log Y factor. |

Searches included “Jacobsthal coprime integers short intervals lower bound totient”, “survivors prime coverings relative”, “sifted set lower bound Jacobsthal” and GitHub searches for “totient” and “relative density” in the three recent projects. The main statements compared above did not state this exact modulus-normalised inequality. This limited search cannot rule out earlier equivalents. Treat it as a direct corollary with no claim of novelty. [Issue 97 closed on editorial grounds](https://github.com/mathcommunity/oai-math-revised/issues/97#issuecomment-7918078030).

## Reproduce the full theorem

Run `bash verify.sh` from this directory on Linux with git, elan, GNU coreutils, network access and enough space for Lean, Mathlib and the quantitative build. The script creates a temporary checkout at [f2f0c90ef8c36b236fac19b05d9eff248c012b10](https://github.com/anotb/erdos-687-log-gain/tree/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative), checks the 3,345 input hashes, uses the pinned Lean 4.34.1 toolchain and builds Solution. The script removes its temporary checkout on exit. The upstream checkout and its imported dependencies execute build code. Use an isolated environment.

* [RelativeTransfer.lean](RelativeTransfer.lean) works over the reals. `actual` translates the genuine prime classes for any signed start b. `mass` and `average` double-count the auxiliary classes. `comparison` uses the totient identity and monotonicity of the Euler product. `smallProduct` derives the one-sided estimate at √Y using the logarithmic Mertens estimate and γ > 1/2. This replaces the harmonic-sum proof in the text. `budget` absorbs the extra primes. `relativeOf` combines these lemmas with two explicit hypotheses.
* [RelativeCount.lean](RelativeCount.lean) supplies both hypotheses. The first is [arbitrary_of_beyond](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/IntervalRate/Arbitrary.lean) applied to [survivor_count](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/Solution.lean). The second is [precise_log 1](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/h2/JacobsthalStrongProduct.lean). The final declaration `RelativeCount.relative` has no analytic premises. The same positive constant occurs in the admissibility criterion and lower bound. The threshold is uniform in m and b. Neither constant is extracted numerically.
* [Relative.lean](Relative.lean) remains a standalone Std-only discrete demonstration. Its conditional theorem is not a dependency of the real-valued result. The old November proof, the [applications](applications.html), the finite algorithm and the timing measurements are outside the scope of the final declaration.

The expected axiom list is `[propext, Classical.choice, Quot.sound]`. The script requires this exact report from the final theorem. A source comparison or partial build alone is insufficient.

## Finite application

Run `python3 finite.py` without `-O` to execute the exhaustive small checks and the seeded benchmark. The table in [applications.html](applications.html) separates the uniform finite lower bounds, individual observations, and runtimes. See also [Costello and Watts](https://researchrepository.ucd.ie/rest/bitstreams/17125/retrieve) for earlier recursions exploiting coprime progressions for primorials. No finite performance claim is attributed to the asymptotic proof.

## English research note, version 1.0

The [PDF](coprime-intervals-v1.pdf) presents the counting corollary and the separate finite experiment. The [BibTeX entry](coprime-intervals-v1.bib) pins the PDF to its Git commit. The November note has a separate version history.

To rebuild from [source](coprime-intervals-v1.typ), run the following in this directory with the Python package `typst==0.15.2` installed. The second command checks the committed PDF against the catalogue checksum.

```sh
python3 -c "import typst; typst.compile('coprime-intervals-v1.typ', output='rebuilt.pdf', ignore_system_fonts=True)"
(cd .. && grep '  jacobsthal/coprime-intervals-v1.pdf$' SHA256SUMS | sha256sum --check)
```
