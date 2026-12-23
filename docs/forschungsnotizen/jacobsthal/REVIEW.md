# Independent review request · Relative Jacobsthal count

23 December 2026 · Draft · Substantial generative AI assistance in derivation, writing, literature search and Lean code.

We welcome an independent number theorist's assessment in the draft PR. Please identify the commit, state any involvement in the derivation, and report mathematical correctness, prior art and formal coverage separately. No independent review has been recorded.

Read [the English argument](english.html#relative) or [the German argument](index.html#relative). The November PDF is historical. The new statement concerns every interval, including negative origins, and every positive modulus with the stated bound on the number of distinct prime factors.

## Points to check

1. Does the quantifier order in the arbitrary-prime estimate allow fixing the genuine classes and then averaging every artificial class? Check the cutoff and the cost of the union, including very large prime factors.
2. Check both directions in the Euler product comparison. In particular, omitted large prime divisors increase the truncated density. Try a prime power, a primorial and m = 1.
3. Is this relative formulation already stated, possibly in the language of lower-bound sieves? Please give theorem and page for any equivalent or stronger result.
4. Is the correspondence between the mathematical proof and the two Lean inputs below correct? Record any remaining hypotheses and a minimal counterexample if applicable.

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

## Reproduce the finite proof

From this directory with Lean 4.34.1 installed via elan, run

```sh
lean +leanprover/lean4:v4.34.1 -DwarningAsError=true Relative.lean
```

Only Std is imported. The four axiom reports should list propext and Quot.sound. Tests cover a tight full period, failure one unit above it, modulus one and an empty auxiliary list.

* `uniform B D xs ps` requires at least B/D survivors for **every** sequential deletion, expressed without division. The application uses D positive. `transfer` double-counts these choices by induction.
* `relative` uses actual gcd counts and φ. `relativeFamily` quantifies over interval starts and any admissibility predicate. The final theorem `relativeCount` uses the actual list of distinct prime divisors and the auxiliary primes up to and including the integer square root. `padded` proves the combined size bound. For negative starts reduce modulo m. Choose ps as the duplicate-free list Q.
* Write S = floor(log₂ Y / 4) and t = floor(log₂ S). For large Y, S ≤ (log Y)/2 and S ≥ (log Y)/(8 log 2), while t ≤ (log log Y)/(log 2) and t ≥ (log log Y)/(2 log 2) eventually. Hence C ≥ 64/c suffices for the absolute premise Y t² ≤ count · C S². The product comparison gives S φ(m) den(Q) ≤ m num(Q). The conclusion count · m C S ≥ Y φ(m) t² implies the same asymptotic order with an absolute constant.
* To match the range up to absolute constants, take a fixed positive integer K ≥ 2/(c log 2). The discrete budget B = floor(√Y) · 2^floor(t²/K) then satisfies 2B ≤ 2√Y exp((log log Y)²/(K log 2)) ≤ √Y exp(c (log log Y)²) eventually. Conversely B ≥ √Y exp((log log Y)²/(4K log 2))/4 eventually, so it admits a = 1/(8K log 2) for large Y. The continuous proof gives a = c/2 directly. The discrete version only needs some positive a.
* The checked file does not derive these inputs from real analysis. The external [ArbitraryCount proof](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/IntervalRate/Arbitrary.lean) and [survivor_count](https://github.com/anotb/erdos-687-log-gain/blob/f2f0c90ef8c36b236fac19b05d9eff248c012b10/survivors/quantitative/Solution.lean) were inspected as source. Their build was not rerun. Connecting the two environments, the Euler comparison and the log-scale conversion remain open for end-to-end verification.
