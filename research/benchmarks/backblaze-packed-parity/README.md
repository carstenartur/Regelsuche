# Joint parity synthesis on the complete Backblaze encoder

[Start with the technical overview, code examples and two charts](OVERVIEW.md) · [Review the Java changes](REVIEW.md)

The default Java 25 builder directly packs the selected byte contributions.
For each input column it verifies zero and every nonzero value against
the linear extension of the eight basis words. A product-cache hit is
compared against every selected source value. For explicit synthesis use
`TableXorReductionSdk.preparePackedParityWithXorSearch`. This alternative
bypasses the cache, shares repeated XOR pairs and verifies its synthesized
words against the source. Both methods encode with the same packed loop.

The [builder comparison](amortization/factors/phases/variants/direct/)
motivated the change. The [direct circuit experiment](amortization/factors/phases/variants/execution/)
executes generated gates without product tables. Historical measurements
below used the original synthesis builder. Follow the historical revision
for exact reproduction of the old build path.

The public SDK entry is
`TableXorReductionSdk.preparePackedParity(table, matrix, inputCount, outputCount)`.
It returns an immutable snapshot. `matchesSource` binds a use to the original
coefficient and selected table values. `encode` validates windows and aliases
before writing, and leases a private scratch array for each concurrent call. The adapter for the
pinned public codec checks the live source on every invocation and uses the
upstream default loop on unsupported geometry, aliases, changed coefficients,
changed tables or invalid ranges. As in the upstream comparison, the caller
must keep buffers and tables stable throughout the call. No code in Backblaze is modified.

## How to Read the Throughput Tables

**Packed** means the Regelsuche encoder that combines up to four output bytes per lookup. For 17+3 it uses three bytes of an integer. The original implementation built that table using XOR search. These throughput comparisons measure the entire prepared encoder against the fastest original loop for each geometry. The [controlled builder comparison](OVERVIEW.md#what-the-search-actually-finds) holds the layout fixed and tests what the search itself contributes.

## Local x86-64 results

On one AMD EPYC 9V74 with OpenJDK 25.0.5+8-LTS, every complete parity and
recovery check passed in a 117-JVM development run and a fresh 117-JVM Maven
confirmation. The table shows the final median of three fork medians in decimal
payload MB/s, with the minimum and maximum fork medians in parentheses.

| Geometry | Fastest original | Original MB/s | Packed MB/s | Packed / original |
|---|---|---:|---:|---:|
| 17+3, 200,000 bytes | OutputInputByteTable | 582.468 (539.639–624.070) | 1,600.419 (1,554.683–1,840.232) | 2.748× |
| 17+3, 4,096 bytes | InputOutputByteTable | 604.270 (499.647–620.244) | 1,552.212 (1,112.289–1,802.355) | 2.569× |
| 10+4, 1,048,576 bytes | InputOutputByteTable | 421.950 (305.309–432.716) | 1,401.500 (1,178.426–1,592.711) | 3.321× |

Across these three geometries, each packed fork also exceeded every original
fork. The development run on this same machine yielded 2.826×, 2.254× and
3.660×. Both runs use the same input seeds and geometries. The second run
includes source-mutation, alias and partial-write controls and executes the
public SDK facade. The median first packed call (preparation plus one complete
encode) took 31.13 ms, 19.51 ms and 47.60 ms in table order. The faster
steady-state results apply to repeated encoding with one prepared geometry.

[Complete confirmation windows](results/x86-confirmation.csv) ·
[Development windows](results/x86-development.csv) · [Runtime](results/x86-host.txt)

## Native hosted confirmation

The first published revision of the SDK and adapter ran successfully on
native AArch64 and AMD64, using Java 25.0.5.1+2-LTS. Each platform supplied 117
distinct JVM rows including five timed windows per fork. On all three geometries
the packed fork range was above the range of the strongest original.

| Native runner | Geometry | Fastest original MB/s | Packed MB/s | Ratio |
|---|---|---:|---:|---:|
| AArch64 | 17+3, 200,000 | 603.562 | 1,626.683 | 2.695× |
| AArch64 | 17+3, 4,096 | 618.274 | 1,566.641 | 2.534× |
| AArch64 | 10+4, 1,048,576 | 458.185 | 1,446.472 | 3.157× |
| AMD64 | 17+3, 200,000 | 644.790 | 2,008.966 | 3.116× |
| AMD64 | 17+3, 4,096 | 647.272 | 2,017.122 | 3.116× |
| AMD64 | 10+4, 1,048,576 | 491.889 | 1,700.630 | 3.457× |

The source commit is `0d21dcece20cf79b7c27fe6f8feb57d4423aba77` in
[run 47884162099](https://github.com/carstenartur/Regelsuche/actions/runs/47884162099).
Both downloaded archives matched the SHA-256 recorded by the GitHub artifact API.
These data preserve the archives' original CSV and host files.

| Runner | Archive ID | SHA-256 of ZIP | Raw evidence |
|---|---:|---|---|
| AArch64 | 16090295208 | `72eed084e88f5136cd01286aef7f6ac3f63400f691a87b80002baa8879185578` | [windows](results/hosted-arm64.csv) · [host](results/hosted-arm64-host.txt) |
| AMD64 | 16087169669 | `08a89645a253c071598c79bcf9bc28eb53083e5f910f1059b39a50d7152f50e0` | [windows](results/hosted-x86.csv) · [host](results/hosted-x86-host.txt) |

## Reproduce

The ordinary Maven SDK tests replay both retained hosted CSV files, checking the
117 forks per architecture and the reported speed criterion on each of the
three measured geometries. Supplying `backblaze.checkout` selects fresh native
measurements instead.

Use JDK 25 and a clean checkout of Backblaze/JavaReedSolomon at
`d3c481dc69471e0c47ff6f67f33d53bde941675e`. From the root of Regelsuche, provide
the absolute path to the checkout and a **new** result directory:

```sh
mvn --batch-mode --no-transfer-progress -pl regelsuche-optimization-sdk -am \
  -Dtest=PackedParityPlanTest,BackblazeQualificationTest -Dsurefire.failIfNoSpecifiedTests=false \
  -Dbackblaze.checkout=/absolute/path/to/JavaReedSolomon \
  -Dbackblaze.resultDir=/absolute/path/to/new-results test
```

The same deterministic qualification entry point can run directly from a checkout:

```sh
java research/benchmarks/backblaze-packed-parity/RunQualification.java \
  . /absolute/path/to/JavaReedSolomon /absolute/path/to/new-results
```

It compiles the original upstream sources and the actual checked-in SDK, validates
the upstream revision, shuffles all 117 jobs once with seed 4711 and launches one
JVM at a time. The three historical Sandbox geometries are 17+3 at 200,000 bytes
(offset 0), 17+3 at 4,096 (offset 7), and 10+4 at 1,048,576 (offset 13).
Each of the twelve stock loops and the new plan receives three seeds/JVMs per
geometry. After preparation, each process performs byte-exact oracle parity
and decode checks, then three warmup and five measured windows of at least
200 ms each. Every measured public encode mutates the next input byte first.
A final full reference parity check also verifies the last measured output. Each JVM reuses one shard set throughout measurement. Rates are payload
MB/s. Raw output includes every window, the per-fork median, and first-call
time. Compare the median across fork medians to the *fastest* original median
on each geometry, and inspect both ranges. The proposed 15% threshold requires a
ratio of at least 1.15 and disjoint fork ranges in addition to parity/recovery.

These workloads and the packing strategy were selected on known development
geometries. Processor, JVM, throughput and architecture-specific results must
be reported together. The optional qualification workflow runs the same Maven
entry point on native x86-64 and AArch64 runners.

The result parser also accepts a single completed CSV. It rejects missing forks,
duplicate jobs and medians inconsistent with the five recorded windows:

```sh
java research/benchmarks/backblaze-packed-parity/RunQualification.java /absolute/path/to/forks.csv
```

## Setup Cost and Reuse

The [amortization experiment](amortization/README.md) isolates plan construction,
times fresh batches against the default codec, and measures allocation and
working-set sensitivity across JDK 25, 27 and 28 EA.
