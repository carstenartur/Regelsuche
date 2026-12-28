# Extending a paired Jacobsthal covering to the prime 79

*Regelsuche · Research note 2 · Short communication · Review draft 1 · 28 December 2026*

## Abstract

A published covering of Ziller and Morack for the first 21 primes extends to a gap of length 2742 for the first 22 primes. We give both starting integers and a direct verification. We also determine the longest extension containing the original covered interval when either of the two published compressed patterns is kept fixed. This restricted problem reduces to the nearest three holes on each side.

## 1. Which function is involved?

Write $P_n$ for the product of the first $n$ primes. Following Ziller and Morack [1], let $h_2(n)$ be the least $u$ such that for any integers $a,b$ with $2\mid b-a$ there is some $1\le t\le u$ for which

$$
\gcd(a+t,P_n)=\gcd(b+t,P_n)=1.
$$

Both coordinates must work at the same step. The difference is allowed to vary. Weeks [3, Table 4] distinguishes this function from the version with $b-a=2$. In the row for $n=22$ the entry 1710 belongs to that fixed-difference column. The column for the function above is blank. The value 2622 in [1] concerns $n=21$.

**Proposition 1.** We have $h_2(22)\ge2742$.

**Proof by direct verification.** Take the two positive odd integers $a,b$ given below. Of the 2743 steps from 0 to 2742 inclusive, exactly the first and last work. The following self-contained Python 3 computation checks all of them.

```python
from math import gcd, prod

P = prod([2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37,
          41, 43, 47, 53, 59, 61, 67, 71, 73, 79])
a = 982249842008152545676093917041
b = 2343853933904899158900567516529
assert P == 3217644767340672907899084554130
assert (b - a) % 2 == 0
good = [t for t in range(2743) if gcd(a+t, P) == gcd(b+t, P) == 1]
assert good == [0, 2742]
```

In particular no $u\le2741$ satisfies the defining property. $\square$

## 2. Derivation from the published patterns

For each odd prime $p\ge5$ place two forbidden classes on an integer coordinate $s$. In [2], use the two rows under $n=21$, with consecutive entries referring to the two classes for one prime in increasing order from 5 through 73. Both rows cover $[1,436]$ and leave 0 and 437 uncovered. Throughout, intervals of integers include both endpoints.

For the first row the only holes in $[-17,438]$ are 0 and 437. They give residues 0 and 42 modulo 79. Adjoining these two classes covers the whole interval. Add 18 to every class modulo its own prime to move the covered interval to $[1,456]$. The new classes modulo 79 are 18 and 60.

Let $(u_p,v_p)$ be the translated classes. Choose $a,b$ by the Chinese remainder theorem with the following conditions.

| Modulus | $a$ | $b$ |
|---|---:|---:|
| 2 | 1 | 1 |
| 3 | $-1$ | $-2$ |
| $p\ge5$ through 79 | $-6u_p$ | $-6v_p$ |

Every odd step fails modulo 2. Each step indivisible by 3 fails in at least one coordinate modulo 3. For a remaining step $t=6s$, each covered $s$ forces one of $a+t,b+t$ to vanish modulo the corresponding $p$. This accounts for every step $1\le t<6(456+1)$. The least nonnegative CRT solutions are precisely the integers of Proposition 1.

## 3. A sharp bound with the old classes frozen

**Lemma.** Suppose a fixed covering contains $[1,m]$. Write $L_1>L_2>L_3$ for the nearest three holes on the left and $R_1<R_2<R_3$ for the nearest three holes on the right. Suppose the six residues modulo a new prime $q$ are pairwise distinct. On adding at most two classes modulo $q$, the largest covered interval containing $[1,m]$ has length

$$
\max_{i=0,1,2}\bigl(R_{3-i}-L_{i+1}-1\bigr).
$$

**Proof.** Each new class can remove at most one of these six holes. An extension through $i$ consecutive left holes and $j$ consecutive right holes therefore satisfies $i+j\le2$. To maximize length we can take $j=2-i$, choosing precisely the residues of those holes. The next unfilled holes are $L_{i+1}$ and $R_{3-i}$. Subtracting the excluded endpoint gives the formula. $\square$

**Proposition 2.** For either row of [2], the largest such interval has length 456 at $q=79$.

The following are obtained by testing the old classes at the indicated nearby integers. A hole at $s$ means that none of the 38 congruences holds.

| Row | $L_1,L_2,L_3$ | $R_1,R_2,R_3$ | Lengths for $i=0,1,2$ |
|---:|---|---|---|
| 1 | $0,-18,-20$ | $437,439,444$ | $443,456,456$ |
| 2 | $0,-2,-7$ | $437,455,457$ | $456,456,443$ |

The six residues in each row are distinct modulo 79, so the lemma applies. For an independent check [controls.js](review/controls.js) examines all $\binom{79}{2}=3081$ unordered distinct pairs for each pattern. Repeating a residue cannot improve a cover.

| Frozen row | New residues before translation | Covered interval containing $[1,436]$ |
|---:|---|---|
| 1 | $0,42$ | $[-17,438]$ |
| 1 | $0,61$ | $[-19,436]$ |
| 2 | $0,42$ | $[-1,454]$ |
| 2 | $42,60$ | $[1,456]$ |

This argument keeps the old classes fixed and requires the old interval to be included. Moving the old classes or searching for an interval elsewhere constitutes a larger problem. In particular Proposition 2 supplies no upper bound for $h_2(22)$.

## 4. Verification and attribution

The [offset sieve](review/verify.js) extracts both integers from the text and eliminates steps divisible in either coordinate. The [reconstruction program](../jacobsthal.js) checks the first pattern, reconstructs the two positive starts and verifies both endpoints. With the optional original file [2] it also checks all 80 rows through $n=21$. The theorem `paired22` in [PrimorialGaps.lean](../lean/PrimorialGaps.lean) checks the 2741 failed interior steps using Lean's `native_decide` and proves the length obstruction. Proposition 2 is a separate elementary argument.

This note records a short consequence of [2]. Its merit as a data contribution is the explicit check at the next prime. We found no entry establishing an exact value at 22 in [1–3]. Priority for the lower bound is unconfirmed.

## References

1. Mario Ziller and John F. Morack, [*A short note on the computation of the generalised Jacobsthal function for paired progressions*](https://arxiv.org/abs/1706.03668), 2017.
2. Ziller and Morack, [ancillary data, remainders_2.txt](https://arxiv.org/src/1706.03668v1/anc/remainders_2.txt), version 1, final block, $p_n=73$.
3. Alben Weeks, [*Explicit Polynomial and Rankin–Selberg Bounds for the Two-Residue and Twin Jacobsthal Functions*](https://hexagonmath.org/pdf/2611.01457v1#page=22), 2611.01457v1, Table 4, 2026.

*Disclosure.* Computations, formalization and drafting involved substantial AI assistance. Independent mathematical review is pending.
