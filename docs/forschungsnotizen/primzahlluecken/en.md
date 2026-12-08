---
title: The least recurring prime gap
subtitle: An inversion formula for the Golomb–Keller constant
author: Research notes · Regelsuche and Primachsenraum
date: 8 December 2026 · Version 1 for review
lang: en
---

Let $p_n$ denote the $n$th prime. The limit superior $C=\limsup s_n/p_n$ of the least integer exponent $s_n$ in the effective Golomb–Keller recurrence determines the smallest gap $D$ that recurs infinitely often between consecutive primes. The inversion formula is

$$ D=2\left\lfloor\frac{-\log(1-e^{-C})}{2C}\right\rfloor . $$

A proven enclosure of $C$ of width at most $1/20\,000$ would determine $D$ uniquely. The value of $D$ remains open. All logarithms are natural.

## From the recurring gap to the exponent constant

**Theorem.** For real $t\ge2$, let $a(t)$ be the unique positive solution of $e^{-a}+e^{-ta}=1$. Then $D=\liminf(p_{n+1}-p_n)$ satisfies

$$ a(D+1)\le C\le a(D). $$

Polymath8b gives $D\le246$ [2]. All prime gaps from the second prime onwards are even. Thus $D$ is an even integer attained infinitely often, and all sufficiently late gaps are at least $D$.

**Local comparison.** Let $q=p_{n+1}$ and $P_n=\prod_{i=1}^{n}p_i$. For real $s>1$ put

$$ S_n(s)=\sum_{\substack{m\ge q\\\gcd(m,P_n)=1}}m^{-s},\quad h_n(s)=S_n(s)^{-1/s},\quad F_n(s)=(q-1)^s S_n(s). $$

The term $q^{-s}$ and the positive later terms give $h_n(s)<q$. In $F_n(s)$ every summand has base $(q-1)/m<1$. The sum is continuous and strictly decreasing from infinity to zero, so a unique $\tau_n>1$ satisfies $F_n(\tau_n)=1$. By ordinary ceiling,

$$ \lceil h_n(s)\rceil=q\quad\Longleftrightarrow\quad h_n(s)>q-1\quad\Longleftrightarrow\quad F_n(s)<1\quad\Longleftrightarrow\quad s>\tau_n. $$

At equality $h_n(\tau_n)=q-1$. Thus the least valid integer is $s_n=\lfloor\tau_n\rfloor+1$ and $0<s_n-\tau_n\le1$, including an integral threshold. This is Cloitre’s Lemma 7 and Definition 8 [1]. Since $q/p_n\to1$, we have $C=\limsup\tau_n/q$.

For example, $n=2$ gives $P_n=6$ and $q=5$. The sums satisfy $1/16<S_2(2)<1/9$ and $1/125<S_2(3)<1/64$. Hence the ceiling is 4 at $s=2$ and 5 at $s=3$. The verifier proves both comparisons directly from the defining sum.

Fix $c>0$ and put $x=e^{-c}$. For fixed $h$ the summand with $m=q+h$ tends to $x^{h+1}$ as $q$ grows. In any fixed window $0\le h\le L$ the eligible integers are eventually all prime, since a composite coprime to $P_n$ is at least $q^2$. For the remaining terms, $\log(1+h/q)\ge h/(2q)$ for $h\le q$, and integration for $h>q$ bounds the tail by

$$ \sum_{h>L}e^{-ch/2}+\frac{q\,2^{1-cq}}{cq-1}\qquad(q\text{ sufficiently large}). $$

\newpage

Take the limit superior in $q$ first, then let $L$ tend to infinity. If the local mass $\sum x^{h+1}$ of all sufficiently late windows is bounded by the same $A<1$ for every fixed large $L$, eventually $F_n(cq)<1$, so $C\le c$. Conversely, a fixed finite set of offsets that occurs infinitely often and has mass greater than one gives $C\ge c$.

**Proof of the inversion formula.** Along the infinitely many gaps of size $D$, the offsets $0,D$ contribute $x+x^{D+1}$. This exceeds one when $c<a(D+1)$. In the other direction, the $j$th prime following any sufficiently large prime lies at offset at least $jD$. Thus $x/(1-x^D)$ bounds the mass. This bound is less than one for $c>a(D)$. Applying the local comparison and taking limits in $c$ proves the two inequalities.

The function $a$ decreases strictly. Its inverse on this range is $J(c)=-\log(1-e^{-c})/c$. Consequently $D\le J(C)\le D+1$. As $D$ is even, $\lfloor J(C)/2\rfloor=D/2$ at both endpoints as well as throughout the interval.

For the first three candidate gaps, the table gives the necessary enclosure from the theorem and its outward-rounded endpoints.

| $D$ | Exact interval | Outward-rounded bounds |
|---:|:---|:---|
| 2 | $[a(3),a(2)]$ | $0.382245<C<0.481212$ |
| 4 | $[a(5),a(4)]$ | $0.281199<C<0.322285$ |
| 6 | $[a(7),a(6)]$ | $0.227472<C<0.250914$ |

## How precise would an enclosure have to be?

Successive candidates $D$ and $D+2$ give disjoint intervals for $C$. The distance between them is $a(D+1)-a(D+2)$. Implicit differentiation gives, for $2\le t\le246$,

$$ -a'(t)=\frac{a(t)}{t+1/(e^{a(t)}-1)}>\frac{1}{64\cdot310}>\frac{1}{20\,000}. $$

Indeed $a(t)\ge a(246)>1/64$. At $s=1/64$, both $e^{-s}>1-s$ and $e^{-246s}>e^{-4}>1/64$ hold, so their sum exceeds one. Since $e^{a(t)}-1>a(t)$, the bound on the denominator follows. Integrating over a unit interval gives the stated separation for every pair of adjacent bands. The precision requirement concerns a rigorous enclosure of the limit superior itself. Finitely many measured ratios $s_n/p_n$ alone do not provide such an enclosure.

## The two alternatives for twin primes

If there are infinitely many twins, $D=2$ and $C\ge a(3)=0.382245085840\ldots$. Cloitre investigated the connection with the supergolden ratio in this direction [1]. If there are only finitely many twins, every sufficiently late gap is at least four. The geometric bound in [3] gives $C\le a(4)=0.322284615971\ldots$, leading to the earlier separator $C>\log(10/7)$. Local admissibility tightens this upper bound.

An offset set starting at zero is *admissible* if it omits a residue class modulo every prime. Its offsets must all be even. Build $G_4$ starting at zero, accepting each successive candidate that preserves admissibility and lies at least four beyond its predecessor. The sequence starts $0,4,10,16,22,30,34,42,46,52,60$. Every prefix of size $m$ admits an extension. Any sufficiently large multiple of all primes up to $m+1$ repeats the residue of zero at those primes. Larger prime moduli have too many classes for $m+1$ offsets to cover. The infinite union is admissible, since any failure would already have a finite witness.

\newpage

**Extremal mass.** Write $M_H(x)=\sum_{h\in H}x^{h+1}$. For $0<x\le3/4$, $G_4$ uniquely maximizes the mass over all normalized admissible sets with minimum spacing four. At the first differing offset $d$, the greedy set must contain $d$. Had the algorithm rejected it, the same finite obstruction would apply to any set with that earlier prefix. The competing set therefore loses $x^{d+1}$. Its later entries start no earlier than $d+2$ and are at least four apart. Relative to the missing contribution, they sum to at most

$$ \frac{x^2}{1-x^4}\le\frac{144}{175}<1. $$

The equation $M_{G_4}(r)=1$ has a unique solution in $(0,1)$, since the mass increases continuously from zero to infinity. Its first four terms alone sum to $17816499651/17179869184>1$ at $3/4$, so $r<3/4$. The resulting bound $b=-\log r$ is sharp for this class of patterns. The roots of finite greedy prefixes with at least two elements decrease to $r$, by monotonicity and convergence of the mass sums at each fixed $x<1$.

For fixed $L$ a window of primes anchored at a prime $q>L+1$ is admissible. For each prime modulus at most the number of offsets, the class $-q$ is missing, since every selected $q+h$ is a larger prime. Larger moduli have more classes than there are offsets. If twins are finite, every sufficiently late window also has minimum spacing four. For $c>b$ all these windows have masses bounded uniformly by $M_{G_4}(e^{-c})<1$. The local comparison gives $C\le b$.

Exact computation encloses $b$ between $0.30339910734628192908$ and $0.30339910734628206453$. Thus $C$ cannot lie in the open interval $(b,a(3))$. In particular, **$C>0.31$ if and only if there are infinitely many twin primes**. This implication requires no assumption that the extremal admissible patterns recur among the primes.

## Sources and reproduction

Polymath8b [2] gives $C\ge a(247)=0.0166210010\ldots$. Using the bound $D\le176$ stated in the preprint of Song and Yue [4] gives $C\ge a(177)=0.02170167756807772614\ldots$. The sieve result is theirs. Its consequence for the exponent constant is evaluated here. The other results of this note use only $D\le246$ for finiteness and precision.

[1] B. Cloitre, [*An effective analytic recurrence for prime numbers*, v2, Lemma 7, Definition 8 and Theorem 15](https://arxiv.org/html/2508.02690v2), 2025. [2] D. H. J. Polymath, [*Variants of the Selberg sieve, and bounded intervals containing many primes*](https://doi.org/10.1186/s40687-014-0012-7), 2014.

[3] Primachsenraum and Regelsuche, [Golomb–Keller review draft v6](../golomb-keller/Golomb_Keller_v6_Review_Draft.pdf), 20 November 2026, sections on local transfer and the twin-prime dichotomy. [4] Z. Song and S. Yue, [*Bounded Gaps Between Primes: An Upper Bound of 176*, v1](https://arxiv.org/abs/2612.03693v1), 2 December 2026.

[Verification program](verify.py) · [Reproduction guide](README.md). The new deductions and the verifier were developed with substantial AI assistance. Independent mathematical review and assessment of priority remain outstanding.
