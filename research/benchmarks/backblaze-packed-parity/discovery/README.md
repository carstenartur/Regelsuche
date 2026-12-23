# Can Regelsuche Recover the Layout From Java?

The [original encoder](../OVERVIEW.md#where-the-packing-idea-came-from) used a chosen byte layout. This later research tool tests a narrower, reproducible question. Given the public coding-loop contract, fixed dimensions and a memory budget, can we infer a shared lookup index and recover a valid layout without passing in the shifts or invoking the existing layout planner?

## Replay

From the repository root with Git and a full JDK (tested locally on OpenJDK 21.0.13, CI targets 25), run the following commands. No upstream files are patched. The runner checks the raw Git blob IDs of all 17 compilation units against [the manifest](upstream.blobs) before compiling them in a temporary directory.

```bash
codec=$(mktemp -d)
git clone https://github.com/Backblaze/JavaReedSolomon.git "$codec"
git -C "$codec" checkout --detach d3c481dc69471e0c47ff6f67f33d53bde941675e
study=research/benchmarks/backblaze-packed-parity/discovery
bash "$study/run.sh" "$codec"
bash "$study/run.sh" "$codec" \
  "$codec/src/main/java/com/backblaze/erasure/InputOutputByteTableCodingLoop.java" \
  codeSomeShards 17 3 17408
```

The last three arguments specify inputs, outputs and the byte budget for the table payload. With 17,407 bytes the tool keeps the original loop. This model excludes array overhead, scratch buffers and setup time. It ranks candidates by contribution lookups per position. It makes no prediction of elapsed time.

## What Is Given and What Is Inferred?

1. [LoopReader](LoopReader.java) parses the source with the JDK compiler API. The seven parameter roles and the multiplication table symbol are known. The reader follows local aliases and derives the loop order, initialization strategy, access orientation and shared index from the syntax tree. The input byte depends on input and position, while the coefficient depends on output and input. At a fixed input all outputs therefore share a single 256-value index. A reversed lookup requires a transposed source view.
2. [Discovery](Discovery.java) tries to replace the separate contribution reads with one integer lookup. Its grammar includes shifts from 0 to 31, unsigned byte extraction and AND, OR, addition and XOR. It tries increasing positions to remove permutation symmetry. Single-bit probes reject lost bits and interference between outputs. For the reduction it checks the four one-bit input pairs. The first valid three-output choice is OR at 0, 8 and 16, followed by XOR. Other joins can agree on disjoint bits. The 49 probes count attempted shift placements, including failed AND placements.
3. [Regelsuche's independent verifier](../../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration/TableXorPacking.java) checks the source descriptor, required guards, canonical layout, projections and XOR identity. Its existing canonical layout requirement is a check after synthesis. It never supplies offsets to the search.
4. [CheckDiscovery](CheckDiscovery.java) executes the inferred shifts and operators, compares whole buffers with the original loops and the existing plan, and exercises the upstream codec with the candidate. The original codec reconstructs the missing shards.

This is conditional source analysis under a known API. It assumes well-typed inputs, stable tables and bounds, valid ranges, disjoint outputs and no other observable effects. The parser does not prove those conditions or perform Java name resolution. The verifier checks a mathematical descriptor. Neither component authorizes rewriting arbitrary Java. The prototype leaves the SDK default unchanged.

## Local Results

[Console output](result.txt) from the pinned Java sources and [the implementation commit](https://github.com/carstenartur/Regelsuche/commit/a7d7fb1a7b3a94bdeda77545e37a3b303a5fe17c).

| Check | Result |
|---|---|
| Original implementations | All six table permutations recognized, six logarithm/exponent variants skipped |
| 17 inputs and 3 outputs | 51 to 17 contribution reads per position, 17 KiB of word payload |
| Window comparisons | 6 loops × 3 geometries × 9 lengths × 2 offsets = 324 passed |
| Full codec recovery | 18 passed at 10+2, 17+3 and 10+4, losing one parity shard and the remaining loss budget in data shards |
| Source controls | Six renamings accepted, 42 changed reductions, indices or bounds rejected |
| Other controls | Asymmetric lookup values, overlapping layout rejection, one and five outputs, insufficient budget |

Only in-memory test copies are mutated. The measured timings in the [builder study](../amortization/factors/phases/variants/direct/README.md) belong to those implementations. This replay measures correctness and search decisions only.
