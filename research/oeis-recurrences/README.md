# Exact recurrence discovery on OEIS prefixes

On 15 selected OEIS entries, the public discovery SDK forecast all six unseen terms for **12 entries**. The existing constant-coefficient finder succeeded on two and a finite-difference baseline on one. Seven external transfer cases succeeded under the same search bounds. The three negative-expectation entries produced abstentions. A sixteenth, intentionally conflicting synthetic continuation produced one false positive apiece for both recurrence finders. The [preregistered protocol](protocol.md) fixes families, data split, methods and limits before scoring ([protocol commit](https://github.com/carstenartur/Regelsuche/commit/dc257d888ff45ffa2895cc6f3bfb9bbcca836e5b)). The polynomial recurrence kernel used for the recorded measurements is [the checked SDK revision](https://github.com/carstenartur/Regelsuche/commit/b609c0b9a7daea00b0bf8fdc4f5a58341b5ca27e).

## Which cases were solved?

Each cell counts full six-term successes over the specified denominator. In the last row the two non-abstaining methods got two terms right before the first error.

| Frozen group | Entries | Constant order ≤4 | Differences degree ≤4 | Polynomial order ≤2, index degree ≤2 |
|---|---|---:|---:|---:|
| Known development case | [Catalan](https://oeis.org/A000108) | 0/1 | 0/1 | 1/1 |
| Close development relative | [Central binomial coefficients](https://oeis.org/A000984) | 0/1 | 0/1 | 1/1 |
| Transfer, lattice paths | [Motzkin](https://oeis.org/A001006), [central Delannoy](https://oeis.org/A001850) | 0/2 | 0/2 | 2/2 |
| Transfer, permutations | [Involutions](https://oeis.org/A000085), [derangements](https://oeis.org/A000166) | 0/2 | 0/2 | 2/2 |
| Transfer, binomial sums | [Apéry for ζ(2)](https://oeis.org/A005258), [Franel](https://oeis.org/A000172) | 0/2 | 0/2 | 2/2 |
| Transfer, product | [Factorials](https://oeis.org/A000142) | 0/1 | 0/1 | 1/1 |
| Positive controls | [Fibonacci](https://oeis.org/A000045), [square pyramidal numbers](https://oeis.org/A000330) | 2/2 | 1/2 | 2/2 |
| Challenge | [Baxter permutations](https://oeis.org/A001181) | 0/1 | 0/1 | 1/1 |
| Negative expectations | [Primes](https://oeis.org/A000040), [partitions](https://oeis.org/A000041), [Thue–Morse](https://oeis.org/A010060) | 0/3 | 0/3 | 0/3 |
| Synthetic counterexample | Fibonacci until first change at index 16 | 0/1 | 0/1 | 0/1 |

Across the 16 cases the new SDK recorded 12 EXACT, 1 WRONG and 3 ABSTAIN. The constant finder recorded 2/1/13 and differences 1/0/15 in the same order. The SDK returned no candidate on the three negative-expectation entries. On q19 both recurrence finders reproduced Fibonacci, so their third forecast was 987 while the synthetic continuation specified 988. The correct and modified sequences have identical 14-term inputs. The extra terms distinguish them; the prefix cannot. The sample was selected for known mathematical variety and tractable recurrences. A rate for all of OEIS or a proof of the infinite law would require different evidence.

For Apéry numbers the public fit returned three coefficient polynomials, in lag order, giving

$$
(n+2)^2 a_{n+2}=(11n^2+33n+25)a_{n+1}+(n+1)^2 a_n.
$$

Starting with OEIS indices 0–13 the sixth consecutive prediction was 1,313,106,114,867,738,897 at index 19. The [frozen forecasts](forecasts.tsv) contain every coefficient row, exact prediction and charged fit workload. The [scores](scores.tsv) retain all abstentions and the length of the correct initial rollout.

## Data boundary and budget

The SDK receives only 14 signed integers, the true first index and a constant zero parameter. It receives no reference function, identifier, name, class, formula, catalog, internet lookup or previous case history. The JUnit evaluator computes all 48 forecasts, writes the forecast table and only then opens the answers. This is a reproducible separation of inputs inside the application; the public fixtures are visible to a developer. Case names and families were public and the Catalan family informed development. The near relative is reported separately, as are the three broader clusters represented by pairs of transfer entries. No fitting uses the suffix as a rolling input.

The constant finder admits orders 1–4 and receives the entire prefix. It uses the project's existing exact rational fit over long observations. All selected prefixes and reference suffixes fit in signed long. The independent difference baseline stops at the first constant row through degree four. The new search admits orders 1–2, index degree 0–2, parameter degree zero, at most 100,000,000 work units per fit and a 32,768-bit size limit. All three arms perform one fit and at most six prediction steps per case. The work column is the SDK's internal fit counter; the baselines expose no comparable work counter. The 16 SDK fits used 35,121 charged units in total (range 646–4,227 per case). No fit exhausted its limit. The operation totals across the three algorithms were not measured. The independent Python replay uses integer polynomial evaluation, rational arithmetic and Newton's binomial formula for finite differences.

## Reproduce offline

Java 25 and Maven dependencies are required for fitting. Python 3.10 or later uses only its standard library. Run from the repository root. The two diffs should be empty.

```sh
mvn -pl regelsuche-discovery-sdk -am -Dtest=OeisBlindRecurrencePanelTest -Dsurefire.failIfNoSpecifiedTests=false test
panel=docs/research/oeis-recurrences
sha256sum --check "$panel"/SHA256SUMS
measured=regelsuche-discovery-sdk/target/oeis-recurrences
diff -u "$panel"/forecasts.tsv "$measured"/forecasts.tsv
diff -u "$panel"/scores.tsv "$measured"/scores.tsv
python3 "$panel"/verify_evidence.py --evidence "$measured"
python3 scripts/test_oeis_prefix.py
```

The test uses [anonymous prefixes](../../../regelsuche-discovery-sdk/src/test/resources/oeis-recurrences/prefixes.tsv) and [separate answers](../../../regelsuche-discovery-sdk/src/test/resources/oeis-recurrences/answers.tsv). Regenerate both deterministically with `python3 docs/research/oeis-recurrences/prepare_panel.py`. The only modified sequence is q19, where one was added to the last four of six withheld Fibonacci terms. All official cases use exactly 20 consecutive terms. The versioned extracted records already include them, so no supporting b-files are required.

## Local identification of an observed prefix

The optional command searches every contiguous alignment in the local [catalog](catalog.tsv). It preserves signs, zeroes and arbitrary-precision integers. Each result gives the A-number, the sequence's official offset and the matched starting index. Multiple hits within and across entries remain visible. Adding `--at` requires a particular starting index. For instance, the three values below match six of the 15 entries at index zero. An empty result concerns the chosen catalog and available length.

```sh
python3 scripts/oeis_prefix.py lookup --catalog docs/research/oeis-recurrences/catalog.tsv --at 0 1,1,2
```

Java SDK callers can read the same catalog through `de.regelsuche.sdk.discovery.reference.OeisSequenceIndex`. The following query reports all six alternatives at index zero. Use `Optional.empty()` to search all alignments, including overlaps.

```java
var summary = OeisSequenceIndex.find(catalogPath,
        List.of(BigInteger.ONE, BigInteger.ONE, BigInteger.TWO),
        Optional.of(BigInteger.ZERO),
        hit -> System.out.println(hit.id() + " at " + hit.matchIndex() + ", source " + hit.sourceBlob()));
```

Each match also carries the official sequence offset and the declared Git revision. The return value supplies that revision and totals for rows and matches, including empty results. The reader streams one row at a time and does not store the matches. It validates the header, A-numbers, SHA syntax and exact signed decimal integers. If a later row is malformed, an `IOException` follows any matches already delivered to the callback. Validating the provenance against upstream requires the pinned source objects. The independent discovery panel calls the recurrence finder directly and never opens the lookup catalog.

To regenerate the exact catalog, use a local Git repository containing the following official revision. The command streams selected .seq Git blobs from the pinned tree and writes the TSV atomically. It disables lazy network fetches, so a partial clone needs the requested trees and blobs locally. The published extract was reproduced byte for byte from those objects without the LFS supporting files. The importer takes the first component of %O for the index and joins %S, %T and %U for the published signed terms. It excludes records tagged dead or allocated. Omit the IDs to process all sequence records and omit `--terms` to keep all listed terms. Lookup and import are separate manual commands; neither is called by the SDK or panel.

```sh
python3 scripts/oeis_prefix.py import --repo /path/to/oeisdata --revision bad7b4f6390ba97a8a74ae5622c6dd7da5606216 \
  --terms 20 --output /tmp/oeis-panel.tsv A000040 A000041 A000045 A000085 A000108 A000142 A000166 A000172 \
  A000330 A000984 A001006 A001181 A001850 A005258 A010060
diff -u docs/research/oeis-recurrences/catalog.tsv /tmp/oeis-panel.tsv
```

## Source and licence

The source is **The On-Line Encyclopedia of Integer Sequences**, published by the OEIS Foundation Inc. at <https://oeis.org/>. The [official Git export at the pinned revision](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216), [data format](https://oeis.org/eishelp1.html), [search hints](https://oeis.org/hints.html) and [download page](https://oeis.org/wiki/Download) document the source and available bulk formats. Every catalog row includes the Git blob ID of the complete official record, independently checked against the upstream tree. The [OEIS data license](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/LICENSE) is [Creative Commons Attribution-ShareAlike 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The numeric catalog, derived panel fixtures and data-bearing forecast table are distributed under that licence. Changes consist of truncating, selecting fields, dividing the values into prefixes and suffixes, assigning opaque case IDs and adding the declared synthetic counterexample.
