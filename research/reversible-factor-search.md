# Target-directed search on the additive factor/distribution fragment

## Structure-preserving replay of the public panel

The `regelsuche.reversible-factor-add/v2` fragment retains the parser's AST grouping at the source, target and every primitive edge. All 13 historical tasks keep their original minimum distances. The distribution fitness-valley case has seven reachable states in its bounded closure. Its 11 primitive calls enumerate 26 proposals. The grouped three-step control now yields the following native path, independently replayed in both breadth-first modes and iterative deepening.

1. `a*x+a*y+(b*x+b*y) → a*(x+y)+(b*x+b*y)`
2. `a*(x+y)+(b*x+b*y) → a*(x+y)+b*(x+y)`
3. `a*(x+y)+b*(x+y) → (a+b)*(x+y)`

The two versioned tables list every primitive witness and the search and replay costs. [Breadth-first and bidirectional results](reversible-factor-search-structural-v2.tsv) · [Iterative-deepening results](reversible-factor-id-structural-v2.tsv)

Finite v1 archives can be opened when independent reconstruction from their recorded seeds, assumptions and budgets reproduces the complete envelope byte for byte. A table captured before the correction for `x+a*(b+c)` omits the reciprocal edge to `x+(a*b+a*c)` and fails reconstruction.

## Frozen comparison

Use every `SYNTAX_EXACT` row of the unchanged #620 `historical-rediscovery-corpus.json`, its published source, target and oracle depth. Compare one-sided breadth-first search, bidirectional breadth-first search and the complete bounded closure under the same four native primitives, empty initial assumptions and a fixed controller. The `VALUE_EQUIVALENT` row has a different target relation. Add a public three-step control from `a*x + a*y + (b*x + b*y)` to `(a+b)*(x+y)` for an interior meeting, with the original formatted expression transport and exactly the same fragment. Also test depth limits, exhausted shared work, changed assumptions and forged steps.

Use the two declared inverse pairs `ast_factor_common_left` / `ast_distribute_left_add` and `ast_factor_common_right` / `ast_distribute_right_add`. The four rules express left and right distributivity over scalar addition. Admit a formatted transition only when the actual opposite primitive reproduces its starting syntax with no new assumptions. This restriction matters because expression formatting can erase intermediate grouping. Set the fragment language bound to 63 AST nodes per formatted state and allow 10,000 primitive-engine calls per policy or oracle run. Count calls plus their entire returned primitive proposal lists for forward traversal, reverse traversal and independent directed witness replay, including inverse probes. This is a visible-target diagnostic with no discovery consumer.

Use `pair(a*x+a*y, b*x+b*y)` to `pair(a*(x+y), b*(x+y))` as a second two-step control. The ordered function arguments keep the two independent sites separated during formatted transport. Retain both supplementary rows, including any unreached target.

## Results

The SHA-256 of the unchanged source corpus is `53bff974a9ecb101b85e01f202d095fb2a99f5f33127ed7ec0e4ade2685ac422`. All three algorithms agreed on all 13 selected rows. Three targets had a one-primitive witness, and the complete bounded closures excluded the other ten. To exhaust the closure even for positive rows, the oracle searched for a fresh variable absent from the source. These four primitives can only move or duplicate existing subterms. Reading the minimum primitive distance for the actual target from every retained state gives the independent reference. The oracle used each row’s frozen state cap and a 100,000-transition ceiling. All closures completed within their limits.

| Frozen panel (13 rows) | Primitive engine calls | Generated primitive proposals |
|---|---:|---:|
| Exhaustive oracle | 35 | 40 |
| One-sided BFS, including replay | 30 | 32 |
| Bidirectional BFS, including replay | 28 | 28 |

The three positives (`factor-common-left`, `factor-common-right`, `distribution-fitness-valley-control`) cost both searches the same work. On two negative rows the target frontier terminated after one call with no proposals, accounting for the smaller aggregate. On the separate two-site `pair` control, both searches used 12 calls and generated 24 proposals. The bidirectional path met after one layer from either endpoint. Its two forward primitive steps each used `ast_factor_common_left`, with a fresh directed replay of both applications. The grouped three-step control remained unreachable within its depth and cost the bidirectional arm 7 calls and 12 proposals versus 4 and 4 one-sided. These counts concern this four-rule fragment, its formatted syntax and logical engine work. Runtime and target-blind discovery were outside the comparison.

The [full table](reversible-factor-search.tsv) includes paths, per-direction and replay costs and every negative result. Each `calls/proposals` pair includes all inverse probes and every returned native candidate. A shortest distance of `-1` denotes absence from the exhausted bounded closure.

```sh
# Original v1 reports: run this command on commit 3deeb363f4ca12fc912cd9456ec13eb6e92169b3.
./gradlew :regelsuche-search:test --tests '*ReversibleFactorSearchTest' --tests '*BoundedReachabilityOracleTest' \
  :regelsuche-experiments:test --tests '*ReversibleFactorComparisonTest'
cmp docs/research/reversible-factor-search.tsv \
  regelsuche-experiments/build/reports/reversible-factor-search/comparison.tsv
```

### Iterative deepening on the same public panel

The [registered control](reversible-factor-id-protocol.md) used one-sided iterative-deepening depth-first search on the same cases, primitives, assumptions and call allowance. Each new depth pass charged its own work. A successful path was replayed independently. Repeated states were excluded only while present on the active path.

| Policy on the 13 syntax-exact cases | Primitive engine calls | Generated primitive proposals |
| --- | ---: | ---: |
| Exhaustive oracle | 35 | 40 |
| One-sided BFS with replay | 30 | 32 |
| Bidirectional BFS with replay | 28 | 28 |
| Iterative deepening with replay | 34 | 36 |

All three policies agreed with the minimum primitive lengths from the complete oracle on all 13 rows. Three were reachable and ten were absent. Of the iterative arm's 34 calls and 36 proposals, directed replay used 7 calls and generated 12 proposals. On the additional two-site control, iterative deepening recovered the length-two witness using 15 calls and 30 proposals. On the separate grouped control it found no path within depth three and used 6 calls and 6 proposals. The [full per-case table](reversible-factor-id.tsv) includes both controls and the actual directed witnesses. There is no target-blind or runtime comparison here.
