# Joint parity synthesis on the complete Backblaze encoder

The Java-25 mathematics kernel derives a linear byte map for each data shard from
its eight basis values across all selected parity rows. It shares repeated XOR pairs
between output-bit equations and evaluates the resulting circuit once per possible
input byte. An exhaustive, independent comparison against the supplied matrix and
multiplication table covers every one-byte contribution. During encoding, one
packed lookup and one word XOR per data shard now advance up to four parity
outputs. The performance experiment measures the packed evaluation. Compile-time
XOR sharing by itself does not change the resulting lookup table.

The public SDK entry is
`TableXorReductionSdk.preparePackedParity(table, matrix, inputCount, outputCount)`.
It returns an immutable snapshot. `matchesSource` binds a use to the original
coefficient and selected table values. `encode` validates windows and aliases
before writing, and uses a separate scratch array per call. The adapter for the
pinned public codec checks the live source on every invocation and uses the
upstream default loop on unsupported geometry, aliases, changed coefficients,
changed tables or invalid ranges. As in the upstream comparison, the caller
must keep buffers and tables stable throughout the call. No code in Backblaze is modified.

## Reproduce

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
Checksums are replaced by a final full reference parity check. Rates are payload
MB/s. Raw output includes every window, the per-fork median, and first-call
time. Compare the median across fork medians to the *fastest* original median
on each geometry, and inspect both ranges. The proposed 15% threshold requires a
ratio of at least 1.15 and disjoint fork ranges in addition to parity/recovery.

These workloads and the packing strategy were selected on known development
geometries. Processor, JVM, throughput and architecture-specific results must
be reported together. The optional qualification workflow runs the same Maven
entry point on native x86-64 and AArch64 runners.
