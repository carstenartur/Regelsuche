# Lower bounds for the diameter of admissible tuples by rank constraints and coupled end blocks

*Regelsuche · Research note 3 · Computational preprint for review · 28 December 2026*

## Abstract

Let $H(k)$ be the minimum diameter of an admissible set of $k$ distinct integers. Using published smaller diameter bounds as input, we obtain $H(632)\ge4278$ and $H(1000)\ge6818$. The first calculation rules out equality in a known additive bound by requiring two disjoint optimal 248-point blocks to omit the same residue classes. The second propagates lower bounds on successive ranks through a small-prime sieve. We also give 55 bounds between 344 and 400 that improve a fixed reference table. A comparison with sieving through 13 reproduces 40 of these 55 bounds. Lean checks all 57 relative bounds. For 632 a separate rank calculation in Lean avoids the need for an external classification of end blocks.

## 1. Definitions, assumptions and comparisons

An integer set $X$ is admissible if for every prime $p$ its reduction modulo $p$ omits at least one residue. Its diameter is $\max X-\min X$. Translate a candidate to $0=x_0<x_1<\cdots<x_{k-1}$. All entries are even because the set misses a class modulo 2. Restricting to a subset preserves admissibility.

Write $B_j$ for an imported lower bound on $H(j)$. It follows that

$$
x_{i+j-1}\ge x_i+B_j \qquad(0\le i\le k-j). \tag{1}
$$

The inputs are the tabulated diameters through 342 [1,2], used only as lower bounds, and the published estimates for 343, 370 and 385 [3,4]. In particular the following entries matter.

| $j$ | 248 | 338 | 341 | 342 | 343 | 370 | 385 |
|---|---:|---:|---:|---:|---:|---:|---:|
| $B_j$ | 1620 | 2298 | 2322 | 2328 | 2334 | 2530 | 2656 |

This paper does not repeat the historical exclusion computations behind the input table. Each proof below states which inputs it uses. No result computed in this paper is needed to obtain any other row.

**Theorem 1 (relative to the stated inputs).** The diameter bounds in Appendix A hold, as do the two bounds in the last column below.

| $k$ | Published lower bound [4] | Reference upper bound [1] | Lower bound here |
|---:|---:|---:|---:|
| 632 | 4276 | 4680 | **4278** |
| 1000 | 6810 | 7802 | **6818** |

The fixed version of [1] contains 404 sizes. We compare the strongest recorded lower and upper bounds separately at each size. Of 63 sizes with unequal bounds, 57 receive a strictly larger lower bound. The comparison leaves 343, 370, 385, 1783, 2000 and 5000 unchanged. No upper bound is improved here.

**Prior work.** The 2013 Polymath discussions include partition bounds obtained by dynamic programming [3,5]. Section 3.9.2 of Polymath8a [4] explicitly combines a preliminary sieve with minimization over ordered partitions and gives both of the comparison values in Theorem 1. We use a rank formulation of this idea. We distinguish the numerical improvements over [1] from the question of priority for the underlying method.

## 2. Propagation and certificates

For a fixed choice of missing classes, let $S$ contain the positions in the window $[0,D]$ that remain available. Let $N_S(t)$ denote the least element of $S$ at least $t$, or $+\infty$ when none exists. We always require $0\in S$. With $B_2=2$ included, set $y_0=0$ and compute

$$
y_i=N_S\left(\max_{\substack{2\le j\le i+1\\j\text{ used}}}
                    (y_{i-j+1}+B_j)\right). \tag{2}
$$

**Lemma 2.** Any candidate in $S$ satisfying (1) has $x_i\ge y_i$ at every rank.

**Proof.** This holds at zero. At each subsequent rank (1) and the earlier inequalities give $x_i$ at least the displayed maximum. Since $x_i$ is available it is at least the first available position above that threshold. $\square$

The calculation may stop when a rank does not fit. Further excluded classes can only remove positions. For a product $W$ of successive primes starting with 2, the Chinese remainder theorem represents a choice of one missing class per prime by a shift $a$ with $S=\{t:\gcd(a+t,W)=1\}$ in the window. Zero belongs to $S$, so $\gcd(a,W)=1$. On adjoining $p$ all lifts $a+cW$, $0\le c<p$, except the one divisible by $p$, must be considered. Multiple missing classes cause redundancy but no omission.

**Short certificates.** For a contradiction it suffices to retain one predecessor at each used rank. A path of steps $s$ adds $B_{s+1}$ at each step and advances to an available position. Induction as in Lemma 2 proves the lower bound along this path even without taking a maximum. An internal certificate node chooses a prime and has a child for each nonzero omitted residue. If all children exclude the proposed diameter, so does the parent. Since the origin is present, the zero residue cannot be omitted.

[RankBounds.lean](../lean/RankBounds.lean) proves this rule for arbitrary path data. Each leaf checks that all ranks used are below $k$ and the final lower bound reaches $D+2$. Its bounded scan may stop early, which can only weaken a lower bound. Certificate generation and choice of branching prime are outside the soundness argument. The checker rejects an unresolved branch. The Lean input predicate is `Placement`, which includes (1), normalization, parity and omitted classes for the listed primes. Every admissible set satisfying the imported lower bounds supplies those conditions.

## 3. Two optimal blocks at 632

The known split [4] uses $248+385-1=632$ and $1620+2656=4276$. Suppose a candidate fits inside $[0,4276]$. Apply (1) first to a block of 248 points followed by a block of 385 points sharing one endpoint, and then reverse their sizes. Both inequalities in each split must be equalities. Thus

$$
x_0=0,\qquad x_{247}=1620,\qquad x_{384}=2656,\qquad x_{631}=4276. \tag{3}
$$

In half units $z_i=x_i/2$, there are exactly 248 points in each of $[0,810]$ and $[1328,2138]$. The same missing class must work on both blocks for every odd prime. Division by two preserves the existence of a missing class at each such prime.

### 3.1. Initial sieve

Apply (2) to the entire window in the original units using every imported input through 343, together with 370 and 385. Reflection $x\mapsto4276-x$ sends $a$ to $-4276-a\bmod W$. Whenever an actual candidate exists its reflection also satisfies all the constraints. After 17 it suffices to retain the smaller representative of each surviving reflected pair for a genuine solution. The reduction depends on the forced endpoint in (3).

| Prime | Lifts tested | Passing before a possible reflection reduction |
|---:|---:|---:|
| 3 | 2 | 1 |
| 5 | 4 | 3 |
| 7 | 18 | 10 |
| 11 | 100 | 52 |
| 13 | 624 | 208 |
| 17 | 3328 | 994 |
| 19 | 8946 | 2494 |

The step at 19 starts from 497 representatives. The 2494 resulting shifts modulo 9699690 have sum 11721714292.

### 3.2. Common missing classes and end constraints

For each shift mark a half-position $t$ available when $\gcd(a+2t,9699690)=1$. From now on restrict attention to the two end blocks. At a node for the next prime $p$, branch on the common omitted half-residue $r$. Reject a choice if it removes a forced point or leaves fewer than 248 available positions in either block. We may ignore all middle points since dropping their requirements relaxes the feasibility problem.

For each of the four block ends let $d_i$ be the distance to the $i$-th available position going inward, with $d_0=0$. The $i$-th selected point must leave room for $248-i$ points including itself and the opposite endpoint. It follows that

$$
d_i\le M_i=810-B_{248-i}/2. \tag{4}
$$

The program checks $1\le i\le16$. When $d_i>M_{i-1}$, the first $i$ available positions are indispensable. Otherwise deleting any one of them would move the selected point of rank $i-1$ to at least $d_i$. Marking even just the position at $d_{i-1}$ as forced is therefore safe. The same test applies inward from the right by reflection.

The following counts refer to states passing the end checks after processing the displayed prime, before branching on the next one.

| Last prime | States |
|---:|---:|
| 19 | 2494 |
| 23 | 37106 |
| 29 | 703180 |
| 31 | 7536119 |
| 37 | 672416 |
| 41 | 337 |
| 43 | 1 |
| 47 | 0 |

The second stage visits 10,176,696 nodes including failures. The unique state at 43 has $a=4277461$ and omitted half-residues $(10,8,8,19,5,4)$ for $(23,29,31,37,41,43)$. There are 249 available positions in each block. Each of the 47 residues occurs at least three times in the first block and at least twice in the second. Omitting any of them leaves fewer than 248 positions. This contradiction and the even diameter give $H(632)\ge4278$.

[The two-stage program](../blocks.js) records the surviving shift followed by its six omitted half-residues, the two block sizes and the two minimum class counts modulo 47. It rejects a mismatch with the eleven reported integers. The [stage transcript](../blocks.txt) allows a comparison with an independent implementation.

### 3.3. A separate Lean proof using both rank directions

The previous enumeration identifies an extremal configuration surviving through 43. There is also a way to prove the diameter bound without classifying these configurations. In this alternative proof all positions remain in play, including those between the end blocks. For the rest of this subsection work in half units and put $D=2138$.

For a rank difference $s$ let $C_s$ be the sum of input bounds in a chosen partition of $s$ into jumps. A jump of size $j$ contributes $B_{j+1}/2$. Successive applications of (1) show

$$
z_{i+s}\ge z_i+C_s .
$$

Starting with $C_0=0$, a table supplies a cut $j$ for each positive $s$ and Lean checks $0<j\le s$ and $C_s\le C_{s-j}+B_{j+1}/2$. There is no need to prove that these partitions maximize the sum.

Suppose the omitted classes chosen so far rule out a set $M$ of positions. For each rank $i$, form a lower bound $L_i$ by taking the maximum of $C_i$, the previous bound plus one when $i>0$, and $L_j+C_{i-j}$ for a selected subset of predecessors $j<i$. Advance to the first position outside $M$. A bounded scan may stop early without invalidating the lower bound. If $L_i+C_{631-i}>D$, this branch is impossible.

Repeat the calculation for the reflected positions $D-z_{631-i}$, reflecting $M$ as well, to obtain lower bounds $R_i$. The two calculations imply

$$
L_i \le z_i \le D-R_{631-i}.
$$

In particular, $L_i+R_{631-i}=D$ forces the position $L_i$. Given a further prime $p$, its omitted class cannot contain any forced position. If all classes are represented the branch is impossible. Otherwise consider every still possible omitted class for that prime. The order of the primes can depend on the forced residues. A branch with insufficient recursion depth or no remaining prime and no contradiction causes verification to fail.

This proves soundness by induction on the remaining depth. In a hypothetical admissible tuple some omitted class exists for the chosen prime. That class survives the forced-position check, and adjoining it preserves every point of the tuple. Thus the corresponding child cannot have been excluded. The initial mask is empty. The completed finite computation yields the contradiction.

[The Lean search](../lean/Sieve632.lean) uses 1576 additional predecessor pairs. [The normalization proof](../lean/Bridge632.lean) obtains parity, the preservation of the omitted-class property under normalization and the bounds on all consecutive subtuples. [The final theorem](../lean/Blocks632.lean) combines these results. Its remaining premise `Historical` asserts the positive entries of the input table for smaller tuple sizes through 385. The earlier hypothesis `Classification` has been removed. The [separate JavaScript audit](../audit632.js) reconstructs the tables and visits 644,947 nodes, including 132,905 nodes that split into at least one child. Its counters are not inputs to the proof.

## 4. Propagation to 1000 points

For $k=1000$ take $D=6816$ and use the 68 entries listed in [wheel.js](../wheel.js). All are drawn from the historical inputs in Section 1. This reduced list facilitates separate replay. Omitting inequalities can only weaken (2).

| Prime | Lifts tested | Passing (2) |
|---:|---:|---:|
| 3 | 2 | 2 |
| 5 | 8 | 8 |
| 7 | 48 | 37 |
| 11 | 370 | 134 |
| 13 | 1608 | 243 |
| 17 | 3888 | 352 |
| 19 | 6336 | 262 |
| 23 | 5764 | 46 |
| 29 | 1288 | 0 |

All $46\cdot28$ lifts at the last stage fail. By Lemma 2 no such candidate exists. Hence $H(1000)\ge6818$. The Lean certificate branches on classes directly, avoiding reconstruction of the large shifts. Its 12,376 stored rows share repeated subproofs.

## 5. The 55 smaller cases

The [edge calculation](../bounds.js) uses just the six inputs $j=338,341,342,343,370,385$ when $j\le k$, together with even spacing. Let $L_i$ and $R_i$ be distances to available positions measured from the left and right ends of $[0,D]$, indexed from zero. The right edge of the window need not be occupied. For $i+t=k-j$, (1) requires

$$
L_i+R_t\le D-B_j. \tag{5}
$$

Indeed $x_i\ge L_i$ and $x_{k-1-t}\le D-R_t$, and the intervening block has $j$ points including its endpoints. Only $k-338+1$ positions per end need to be inspected. If these necessary inequalities survive, the algorithm selects a prime for which the inspected positions together meet all classes. It branches on every possible nonzero omitted class and reapplies (5). When no such prime is found it declares the branch inconclusive. The computation for each row in Appendix A excludes the entire window ending two below the claimed even bound. The independent rank-path proofs in Lean use (1) directly.

**Example with one input.** For $k=400$, $D=2728$, use only $B_{385}=2656$. Both end windows of width 72 must supply 16 points, and $L_i+R_{15-i}\le72$ must hold. The following independent calculation enumerates all 480 shifts coprime to 2310.

```python
from math import gcd

counts = [0, 0, 0, 0]
for a in range(2310):
    if gcd(a, 2310) != 1:
        continue
    L = [t for t in range(73) if gcd(a+t, 2310) == 1]
    R = [t for t in range(73) if gcd(a+2728-t, 2310) == 1]
    if len(L) < 16:
        counts[0] += 1
    elif len(R) < 16:
        counts[1] += 1
    elif any(L[i] + R[15-i] > 72 for i in range(16)):
        counts[2] += 1
    else:
        counts[3] += 1
assert counts == [176, 222, 82, 0]
```

Every shift fails, giving $H(400)\ge2730$. Passing this test at a larger diameter would not supply an admissible tuple.

## 6. How much follows from the earlier approach?

The elementary split $H(k)\ge H(343)+H(k-342)$ improves 15 entries of [1]. It reaches the full value in Appendix A for just 344 and 345. To measure what follows from a more systematic calculation we recomputed (2) for *all* coprime shifts in six fixed wheels, taking the minimum terminal rank over the shifts for each size. Each run uses all historical inputs in Section 1, with no transfer of improved bounds between sizes. This is our implementation of a comparison based on the earlier partition idea. It is not a report of what the 2013 authors actually tabulated.

| Largest sieving prime | Sizes improved over [1] | Equal to Appendix A | Strictly below Appendix A |
|---:|---:|---:|---:|
| 2 | 15 | 2 | 53 |
| 3 | 40 | 6 | 49 |
| 5 | 53 | 20 | 35 |
| 7 | 55 | 26 | 29 |
| 11 | 55 | 32 | 23 |
| 13 | 55 | 40 | 15 |

For instance $k=364$ gives 2422 in the reference table, 2424 by the split, 2428 through 7, 2436 through 13 and 2442 here. Among the 15 rows exceeding the last comparison, $k=367$ has the largest additional gain, 10. Larger fixed wheels may recover further results. Neither the comparison nor the faster verification of a certificate establishes an algorithmic speedup. The case for reporting these data rests on identifiable finite improvements, explicit assumptions and reproducible verification.

## Appendix A. Smaller lower bounds

The columns headed by 7 and 13 are the fixed-wheel calculations of Section 6. The last column is relative to [1]. All differences concern lower bounds. The table omits 370 and 385 because those are input rows.

| $k$ | [1] | Through 7 | Through 13 | Here | Gain |
|---:|---:|---:|---:|---:|---:|
| 344 | 2334 | 2336 | 2336 | 2336 | 2 |
| 345 | 2336 | 2340 | 2340 | 2340 | 4 |
| 346 | 2340 | 2344 | 2344 | 2344 | 4 |
| 347 | 2344 | 2350 | 2350 | 2350 | 6 |
| 348 | 2348 | 2354 | 2354 | 2354 | 6 |
| 349 | 2354 | 2358 | 2358 | 2358 | 4 |
| 350 | 2358 | 2364 | 2364 | 2364 | 6 |
| 351 | 2360 | 2366 | 2366 | 2366 | 6 |
| 352 | 2364 | 2370 | 2370 | 2372 | 8 |
| 353 | 2370 | 2376 | 2376 | 2376 | 6 |
| 354 | 2376 | 2380 | 2382 | 2382 | 6 |
| 355 | 2378 | 2386 | 2388 | 2390 | 12 |
| 356 | 2384 | 2390 | 2390 | 2394 | 10 |
| 357 | 2388 | 2396 | 2396 | 2400 | 12 |
| 358 | 2394 | 2400 | 2402 | 2402 | 8 |
| 359 | 2398 | 2402 | 2406 | 2410 | 12 |
| 360 | 2404 | 2406 | 2414 | 2418 | 14 |
| 361 | 2408 | 2414 | 2420 | 2424 | 16 |
| 362 | 2412 | 2418 | 2426 | 2430 | 18 |
| 363 | 2418 | 2424 | 2430 | 2436 | 18 |
| 364 | 2422 | 2428 | 2436 | 2442 | 20 |
| 365 | 2432 | 2434 | 2442 | 2448 | 16 |
| 366 | 2438 | 2440 | 2448 | 2454 | 16 |
| 367 | 2442 | 2444 | 2450 | 2460 | 18 |
| 368 | 2448 | 2450 | 2456 | 2462 | 14 |
| 369 | 2454 | 2456 | 2462 | 2468 | 14 |
| 371 | 2532 | 2534 | 2534 | 2534 | 2 |
| 372 | 2536 | 2538 | 2538 | 2538 | 2 |
| 373 | 2538 | 2544 | 2544 | 2544 | 6 |
| 374 | 2542 | 2546 | 2546 | 2546 | 4 |
| 375 | 2546 | 2550 | 2550 | 2550 | 4 |
| 376 | 2550 | 2554 | 2554 | 2554 | 4 |
| 377 | 2556 | 2560 | 2560 | 2560 | 4 |
| 378 | 2560 | 2564 | 2564 | 2564 | 4 |
| 379 | 2562 | 2568 | 2570 | 2570 | 8 |
| 380 | 2566 | 2574 | 2576 | 2576 | 10 |
| 381 | 2572 | 2576 | 2580 | 2580 | 8 |
| 382 | 2578 | 2580 | 2582 | 2582 | 4 |
| 383 | 2580 | 2586 | 2590 | 2590 | 10 |
| 384 | 2586 | 2590 | 2596 | 2596 | 10 |
| 386 | 2658 | 2660 | 2660 | 2660 | 2 |
| 387 | 2662 | 2664 | 2664 | 2664 | 2 |
| 388 | 2664 | 2670 | 2670 | 2670 | 6 |
| 389 | 2668 | 2672 | 2672 | 2672 | 4 |
| 390 | 2672 | 2676 | 2676 | 2676 | 4 |
| 391 | 2676 | 2680 | 2680 | 2680 | 4 |
| 392 | 2682 | 2686 | 2686 | 2686 | 4 |
| 393 | 2686 | 2690 | 2690 | 2690 | 4 |
| 394 | 2688 | 2696 | 2696 | 2696 | 8 |
| 395 | 2692 | 2700 | 2702 | 2702 | 10 |
| 396 | 2698 | 2702 | 2708 | 2708 | 10 |
| 397 | 2704 | 2706 | 2714 | 2714 | 10 |
| 398 | 2706 | 2708 | 2720 | 2720 | 14 |
| 399 | 2712 | 2718 | 2724 | 2724 | 12 |
| 400 | 2716 | 2720 | 2730 | 2730 | 14 |

## Appendix B. Reproduction

From the directory containing [the reference comparison](../comparison.csv), run the following commands with Node.js and Lean 4.33.1.

```sh
node bounds.js | diff -u bounds.csv -
node wheel.js | diff -u wheel.csv -
node blocks.js | diff -u blocks.txt -
node papers/controls.js | diff -u papers/controls.txt -
node papers/audit-ranks.js
lean lean/RankBounds.lean
node audit632.js | diff -u audit632.txt -
bash lean/verify632.sh
```

The scripts require no third-party packages. The first three recompute the exclusions. The fourth supplies the controls, with a copy of the historical inputs for the comparison. A [separate reader](audit-ranks.js) replays the concrete Lean paths against the reference table. It visits 63,260 nodes across the 56 rank proofs. The Lean files use the standard library and local modules. The [build script](../lean/verify632.sh) compiles the sieve on Linux with the matching Lean toolchain. The general rank checker has a proof by induction. Concrete computations use `native_decide` and rely on the native compiler and runtime. For 632 Lean derives (1) from the historical bounds. For the other rows (1) is included in the stated input predicate. The computations exclude finite diameters and imply no improved upper bound for gaps between primes.

## References

1. Daniel Munro and contributors, [*Leaps in Bounds*, admissible-tuple table](https://github.com/daniel-munro/leaps-in-bounds/blob/9b6329b065f8f9fc5c07102e69d3ef0b98719c5e/literature/bounds/admissible-tuple.csv), revision `9b6329b`. See the individual entries for [632](https://leapsinbounds.org/constants/admissible-tuple-632/) and [1000](https://leapsinbounds.org/constants/admissible-tuple-1000/).
2. OEIS Foundation, [A008407](https://oeis.org/A008407), diameters of narrow admissible tuples. Historical computations by Thomas J. Engelsma and predecessors.
3. Andrew V. Sutherland, [*The quest for narrow admissible tuples*](https://sbseminar.wordpress.com/2013/07/02/the-quest-for-narrow-admissible-tuples/), 2013. See the discussion of 343, 370 and 385.
4. D. H. J. Polymath, [*New equidistribution estimates of Zhang type, and bounded gaps between primes*](https://arxiv.org/html/1402.0811v1), arXiv 1402.0811v1, Section 3.9.2, especially (3.6), (3.7) and the examples at 632 and 1000. The version matters for these section references.
5. [*More narrow admissible sets*](https://sbseminar.wordpress.com/2013/06/05/more-narrow-admissible-sets/), 2013, discussion of dynamic programming by Avishay Tal and others.

*Disclosure.* Computational exploration, formalization, implementation and writing involved substantial AI assistance. Independent mathematical review is pending.
