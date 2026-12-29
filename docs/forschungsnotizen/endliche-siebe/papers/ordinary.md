# Three longer coprimality gaps for primorials

*Regelsuche · Research note 1 · Review draft 1 · 28 December 2026*

## Abstract

Let $P_n$ be the product of the first $n$ primes, beginning with 2. We give explicit gaps of lengths 2058, 3562 and 5190 between consecutive units for $n=100,150,200$, respectively. These give constructive improvements of 4, 4 and 18 over the lower bounds printed by Weeks. Each claim can be checked directly from one integer by a short computation. We also isolate the contribution of changing the underlying covering by checking every permutation of the five reserve primes in each of the three published examples.

## 1. Statement

Write $h(n)$ for the least positive $u$ such that every interval of $u$ consecutive integers contains an integer relatively prime to $P_n$. Periodicity makes this the maximum distance between consecutive integers coprime to $P_n$.

**Theorem 1.** The following bounds hold. The third column reports the explicit constructions in [1, pp. 33–34], also listed in [2, p. 19].

| $n$ | $p_n$ | Weeks | This work | Excluded interior positions |
|---:|---:|---:|---:|---:|
| 100 | 541 | 2054 | 2058 | 2057 |
| 150 | 863 | 3558 | 3562 | 3561 |
| 200 | 1223 | 5172 | 5190 | 5189 |

All entries in the two middle comparison columns are lower bounds. The rows are independent.

**Proof.** For each row let $A$ be the positive integer given in Appendix A and $B$ the corresponding new bound. Direct Euclidean division gives

$$
\{t\in\{0,\ldots,B\}:\gcd(A+t,P_n)=1\}=\{0,B\}.
$$

Appendix A gives the complete calculation in executable form. The three interiors contain 10,807 integers in total. The $B-1$ consecutive integers starting at $A+1$ contain no unit. Hence $h(n)>B-1$. The endpoints additionally certify that the exhibited gap has exactly length $B$. $\square$

## 2. Finding the witnesses

Start at the odd left endpoint $A_0$ of a published gap of length $B_0$. Every odd offset from $A_0$ is removed by 2. For even offsets use the coordinate $t$ in $A_0+2(t+1)$. An odd prime $p$ covers precisely

$$
t\equiv -(A_0+2)\,2^{-1}\pmod p.
$$

On $0\le t<B_0/2-1$ count the sites covered exclusively by each prime. The search makes primes with at most two exclusive sites movable. It keeps this classification when changing the class of 193 from 42 to 29 in the first example and of 271 from 205 to 99 in the second. These are choices made during exploration.

Let $U$ be the sites in the target interval left uncovered by the fixed primes. A movable prime may be left in reserve or assigned a class meeting at least two sites of $U$. For a partial assignment with $m$ movable primes and $c$ assigned primes, let $z$ count sites still uncovered. We minimize

$$
F=z-(m-c).
$$

**Completion criterion.** If $F\le0$, inject the $z$ holes into the $m-c$ unused primes and prescribe the residue of each assigned hole. This covers the entire target. Conversely, from any full cover with the fixed classes unchanged, set aside the movable classes meeting at most one element of $U$. The remaining holes number at most the classes set aside. Thus this representation preserves feasibility.

A stochastic move replaces the class of one movable prime or releases it. Coverage counts permit evaluation of the change in $F$ using only the two affected classes. A fraction of the proposals first choose a hole. Improving and neutral moves are accepted, and a worsening move of size $\Delta$ is accepted with probability $\exp(-\beta\Delta)$ under the schedule in the replay code. Failure within a finite budget has no exclusion meaning.

After completion extend the covered interval to the first uncovered sites on either side. If the maximal covered interval is $[\ell,u)$ and $r_p$ are the chosen classes, solve

$$
A\equiv 1\pmod 2,\qquad A\equiv -2(r_p+1-\ell)\pmod p.
$$

The Chinese remainder theorem applies to these pairwise coprime moduli. The gap is $2(u-\ell+1)$. An independent gcd test then discards all details of the search.

| $n$ | Initial target $[\ell,u)$ | Replay seed | Step of first completion in this replay |
|---:|---:|---:|---:|
| 100 | $[-1,1026)$ | 12345 | 124633 |
| 150 | $[0,1780)$ | 12345 | 117275 |
| 200 | $[-1,2591)$ | 17192 | 92437 |

These are three successful paths chosen after exploration. They provide no estimate of the success probability or relative running time.

## 3. What changing the cover accomplished

Weeks [1] first covers a target with $n-5$ primes and assigns five further primes to five holes. We reconstructed the three printed examples at the original target lengths. The table gives offsets in the original integer interval, before compression.

| $n$ | Target length | Holes after $n-5$ primes | Largest gap after permuting the five assignments |
|---:|---:|---|---:|
| 100 | 2048 | 456, 774, 1238, 1284, 1580 | 2054 |
| 150 | 3550 | 1792, 1938, 2238, 3142, 3304 | 3558 |
| 200 | 5170 | 1602, 1660, 1738, 1756, 1840 | 5172 |

For each reserve prime the five holes have distinct residues. Every way to fill them with those primes therefore uses a bijection. For each of the $5!$ assignments we extend in both directions until reaching a unit. The 360 assignments in total attain the three published distances, and none exceeds them for the respective fixed base covering. Theorem 1 goes beyond this restricted operation. Other initial coverings, including the full collection of 44 saved checkpoints mentioned in [1], are outside this comparison.

The contribution is the explicit finite improvement relative to [1,2]. The covering formulation, use of spare primes and CRT reconstruction have precedents in [1]. We make no claim of an exact value, new asymptotic estimate or exhaustive priority search.

## Appendix A. Complete witnesses and independent verification

Adjacent digit strings concatenate in Python 3. Run this code with assertions enabled. Trial division constructs the prime list independently.

```python
from math import gcd, isqrt, prod

primes = [p for p in range(2, 1224)
          if all(p % q for q in range(2, isqrt(p) + 1))]
assert (primes[99], primes[149], primes[199]) == (541, 863, 1223)
rows = [
    (100, 2058, int(
        "174865956736966494729465105122395828063062122778423990461189"
        "630411906082238505331108293981093292165273575684142338495422"
        "150947386476731006579041900002657465862616081440597359530027"
        "1787820036080992408483534450786584337879"
    )),
    (150, 3562, int(
        "639530168534351108754343413347301179520005813618792944607740"
        "474595673124978507297560253565645675728762055638831538821906"
        "937769669193870339124355696735397182250653233025181615744078"
        "411439745718869315680982683763703118612549684799972270766257"
        "355266001994375309382493779331951787039160643355931582037596"
        "171200012511950676302529865525437754720223983921503146562580"
        "99"
    )),
    (200, 5190, int(
        "853991810270181164164819188686392885567812042719627588651887"
        "529981049852055342589334669788335803311574693888544497021877"
        "947529654728609645311006664050932235704579262044174751283674"
        "774614620364511058261427696950895587219851295397989844342157"
        "307765376489213936562179179815199372417579279848114962889694"
        "667881975436674150850835192905549797696427286556306776152165"
        "280241444259246667862500392890318006128632536566265418407551"
        "833155040510715527716786580779454690153730961854975772844243"
        "34317958448929239367799793738919"
    )),
]
for n, B, A in rows:
    P = prod(primes[:n])
    units = [t for t in range(B + 1) if gcd(A + t, P) == 1]
    assert units == [0, B], (n, units)
    print(n, B, len(units))
```

The [independent sieve](review/verify.js) reads these decimal digits from this file, reconstructs the prime list by the sieve of Eratosthenes and crosses out arithmetic progressions of offsets. This provides a check insensitive to the implementation of the Euclidean algorithm.

The accompanying [integer checker and search replay](../jacobsthal.js) and [control experiment](review/controls.js) can be run with Node.js. The separate [Lean file](../lean/PrimorialGaps.lean) proves lower bounds for every length satisfying the interval property by checking the interiors with `native_decide`. This uses Lean's native computation trust boundary. The adjacent-unit check above is slightly stronger for each particular witness.

## References

1. Alben Weeks, [*Computing Jacobsthal's Function on Primorials. Exact Values and Constructive Bounds*](https://hexagonmath.org/pdf/2610.00660v1#page=33), 2610.00660v1, pp. 33–34, 2026.
2. Alben Weeks, [*Explicit Polynomial Bounds for Jacobsthal's Function*](https://hexagonmath.org/pdf/2611.01459v1#page=19), 2611.01459v1, p. 19, 2026.

*Disclosure.* The experimental search, code, formalization and drafting involved substantial AI assistance. Independent mathematical review is pending.
