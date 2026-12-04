# Learned ranking and branching on the public MIXED development panel

The learned greedy search met 1,011 targets by the 524,288-unit deadline. Keeping competing primitive rules and occurrences on the typed frontier reduced that count to 565 with the same learned order. All methods ultimately met all 1,024 goals within their original per-case caps of 8,192. This retrospective panel tests costs on already-solvable inputs. The two targeted regression examples on which branching opens new routes are outside the panel.

| Method | Cold setup | Query | Final replay | Polynomial audit | Total units | Solved by deadline | Solved at case cap |
|---|---:|---:|---:|---:|---:|---:|---:|
| Greedy, inventory order | 0 | 362,236 | 21,248 | 173,258 | 556,742 | 965 | 1,024 |
| Greedy, learned order | 13,080 | 323,324 | 21,248 | 173,258 | 530,910 | 1,011 | 1,024 |
| Frontier, inventory order | 87 | 751,612 | 27,648 | 173,258 | 952,605 | 563 | 1,024 |
| Frontier, learned order | 13,535 | 721,404 | 27,648 | 173,258 | 935,845 | 565 | 1,024 |

Within the frontier, learning saved 30,208 query units at an additional cold cost of 13,448. The difference comes to 16,760 over the complete stream. Two more inputs finished before the deadline. With greedy selection, learning saved 25,832 units overall and 46 more inputs finished on time. Since every input was solved in each arm, these deadline gains represent throughput in the original fixed order. The comparison supplies no coverage gain for this panel and no estimate for new families.

The greedy arms reproduced the [previous public counts and total costs](../prospective-local-tactics/development/primitive-ordering.md). Both learned arms independently paid 3,973 units for TRAIN input reading, 7,145 for training proof acquisition, 1,450 for model formation and 512 for loading. Preparing the frontier's rank tables cost 87 units in inventory order and 455 in learned order. Selection outside the search cost zero in all arms. The query column already includes per-state ranking, search verification and internal incumbent selection. Logical costs use the existing benchmark charges. The independent polynomial product audit is charged to the stream deadline following the published panel convention.

## Verification and reproduction

The [protocol](../public-mixed-ranked-protocol.md) and test harness were frozen locally before either run. The four arms ran in forward and reverse order in two fresh Java 25 JVMs. All seven output files matched byte for byte. Each run used the solver's independent selected-path replay and the benchmark's exact polynomial check for every returned incumbent. The [post-run verifier](verify.py) additionally checks every distinct witness edge by integer-polynomial expansion, independently parses the input-to-output chains, recounts every target's nodes, recomputes every bill and confirms membership in the paired counts. It checked the 2,048 distinct proof paths in the dictionary, containing 12,800 steps in total. The separate Python verification work is an external audit of the receipts.

### Local freeze and subsequent publication

The local protocol commit was `f878da7ec51d9bc81a2c91fb2676dc40d54e6032`. After both runs and the audit had finished, the [published protocol revision](https://github.com/carstenartur/Regelsuche/commit/6cef20a6508cb8c6e9da98b033925e01c0dba61e) recorded the same tree, `0396158eb4dfcee2f3ff9f9f0d5275fab8d5a03e`, on the published feature parent. GitHub publication therefore documents the retrospective release. The local commit's timestamp and identity are authors' metadata. The following command reconstructs the full local commit payload, including its original parent and final newline, and prints the local commit ID.

```sh
git hash-object -t commit --stdin <<'RAW'
tree 0396158eb4dfcee2f3ff9f9f0d5275fab8d5a03e
parent d68f30aee7484bd82c4837610eb0d8e13b83fe38
author Codex <codex@openai.com> 1796422658 +0100
committer Codex <codex@openai.com> 1796422658 +0100

Freeze four-arm comparison on the public MIXED stream
RAW
```

### Reproduce the comparison

From the repository root, run once for each rotation into two new directories. Use Java 25 and the repository's Maven toolchain.

```sh
for rotation in 0 1; do
  mvn -pl regelsuche-learning -am test -Dtest=PublicMixedRankedStudyTest \
    -Dsurefire.failIfNoSpecifiedTests=false -Dranked.mixed.rotation="$rotation" \
    -Dranked.mixed.output="$PWD/mixed-ranked-$rotation"
done
python3 docs/research/public-mixed-ranked/verify.py mixed-ranked-0 mixed-ranked-1
```

The [comparison](comparison.json) contains full setup components, matched file hashes and paired contingency counts. The [compressed raw receipts](receipts/) contain one rotation, including each arm's 1,024 rows and the common witness dictionary.
