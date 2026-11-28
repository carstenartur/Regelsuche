# Learning when to use a learned primitive ordering

A lightweight selector recovers all 16 tight residual proofs previously lost by the learned ordering, at a cost of eight fewer timely mixed-stream solutions. It reaches **1,003/1,024 on MIXED and 224/256 on E**, compared with **1,011 and 208** for always using the learned ordering. Both streams start cold and have separate deadlines. The selector costs 409 units beyond the existing order model. On **512 new continuants** this selector chooses native search throughout and solves 341. The established learned ordering solves **352**, including eleven missed by every untrained control. The more expensive registered selector ties 352 but costs 43,580 more than always using the ordering, so its registered criterion fails.

## What is learned and paid

Both methods use the same primitive inventory. NATIVE branches using the primitive solver and passes a state size just measured by the scheduler directly to the goal check. Its receipt is query-local and bound to the immutable expression. ORDERED uses a greedy rule order learned from 26 separately replayed earlier proofs. Each candidate produced by either method goes through ordinary verification, independent final replay and a polynomial audit.

The registered ROUTED model tries both methods on 32 A–D tasks, paying for failed attempts as well as proofs. A depth-two tree can use the source's outer operator, the two child operators and work-budget bands. The whole original expression, instance id, benchmark name and expected winner never enter tree fitting as labels. At deployment the actual feature reads and dispatch are charged before the selected solver starts. Both forced controls run the same selector and pay the same setup and dispatch, then override only the solver choice.

The calibration pairs produced 23 shared successes, two ORDERED-only successes and seven shared failures. As a result, the registered tree chose ORDERED throughout. Removing every pair with a failure gave the same decisions. Deriving eight tighter budgets from already paid proofs and rerunning both methods produced seven ORDERED-only and one NATIVE-only success. The learned distinction was real: one old determinant with 144 work available needed 139+5 for a native proof, whereas 140+5 exceeded that cap for the ordered method. Its learned native branch applies at small budgets for a subtraction root. The budgets in F start at 256.

The lower-cost SUPPORT variant reuses the order training. A method is admitted in a root-operator category when it has at least two distinct successful proof sources and more such sources than distinct failed sources. Source deduplication is charged. Of the 26 order lessons, 25 had an addition at the root and one a subtraction. All were solved. This supplies sufficient repeat evidence for additions alone. The result is a learned choice between streams; this dataset cannot establish that removing failed order lessons would change SUPPORT's decision.

## Results

Counts below are verified completions by each stream's independent deadline of 524,288 logical units. The complete cost column includes failed searches, cold setup, per-case selection, final replay and audit.

| Method | Cold setup | MIXED / 1,024 | E / 256 | New F / 512 | Full work on F |
| --- | ---: | ---: | ---: | ---: | ---: |
| Historical branching (SHARED) | 0 | 861 | 224 | 341 | 473,046 |
| Branching with direct size receipt (NATIVE) | 0 | 874 | 224 | 341 | 469,769 |
| Untrained greedy (GREEDY) | 0 | 965 | 208 | 341 | 444,965 |
| Fixed learned ordering (ORDERED) | 13,080 | **1,011** | 208 | **352** | **449,080** |
| Registered paired selector (ROUTED) | 56,048 | 924 | 208 | 352 | 492,660 |
| Smaller paired selector (8 tasks) | 27,378 | 980 | 208 | 352 | 463,990 |
| Selector with eight replayed budget challenges | 65,569 | 902 | 208 | 352 | 503,205 |
| Original proof support (SUPPORT) | 13,489 | **1,003** | **224** | 341 | 484,794 |

On F the primary forced native and forced ordered arms achieved 340 and 352 timely solutions (341 and 352 within individual caps). Training with the budget feature alone and withholding failed pairs both yielded 352. The challenged arm always chose ORDERED on F and tied its forced-order control. The support arm always chose NATIVE on F and tied its forced-native control. On the two earlier streams SUPPORT selects ORDERED for every mixed input and NATIVE for every squared residual. Summing those separately cold development panels gives 1,227 versus 1,219 for fixed ORDERED; no evaluation panel showed a win over *both* identically charged forced methods within that panel. [Registered F result](results/verification-primary.json) · [Smaller calibration](results/verification-small.json) · [Generated challenges](results/verification-challenge.json) · [Training support](results/verification-support.json)

**Where the new F proofs came from.** The learned order gains 11 cases over untrained greedy and loses zero. Each gain is a single active site with a multistage cancellation at cap 512. On F/39 both reach the 31-node target. Ordinary greedy spends 491 on search and 26 on replay, exceeding the cap by five. ORDERED spends 439 and 26, fitting at 465. On the full stream ORDERED spends 4,115 more than GREEDY after training, or 20,689 less than NATIVE. All 341 native successes belong to the ordered solver's success set. Even a choice with hindsight between these two recorded outcomes can cover only 352; reaching any of the remaining 160 requires a different search trajectory or method under the same caps. On the mixed stream, even perfect free dispatch with the registered selector's actual setup could reach only 927. [Hindsight on F](results/hindsight.json) · [Development ceilings](development/hindsight-development.json)

**Why support can be cheap.** Compare the number of distinct successful proofs with an upper bound from failed training rows. Once enough different successes establish the criterion, further structural identity comparisons cannot change the answer. If this upper bound is inconclusive, the implementation counts failures exactly. It reached the same admissions as full counting in the differential tests. For the 26 lessons it inspected only three sources for identity (21 units). Additional formation and loading cost 388 and 21, respectively. The initial full within-class counting pilot would have spent 33,333 for the cold model compared with 13,489 after the change. The faster acquisition preserves the selected methods. On E the native direct-size receipt needs only 251 for each of the 16 formerly exact-cap proofs, and the three units of support dispatch fit under 256.

The public mixed and squared-residual E streams were already known during development. The [registered protocol](protocol.md) fixes F's family, budgets, primary arms and success criteria. A separate [public specification of the secondary experiments](supplements.md) fixes their interpretation. F consists of 512 three-site continuants with mathematically equivalent local algebraic expansions. The full expression structure differs from the previous families. The study intentionally measures exact algebra with a finite rule inventory on synthetic inputs.

The [registration](https://github.com/carstenartur/Regelsuche/commit/3fa0edf8cc814ee813ff96d83163f856605b0f7c), [secondary specification](https://github.com/carstenartur/Regelsuche/commit/9ba6a011919ee4084fac415b95b344a999dd17d5) and [complete solver and evaluator freeze](https://github.com/carstenartur/Regelsuche/commit/cc0a0d865db8aec2ae1ec1854f7e2044c0db7eb3) were public before generating F. Each of four comparisons ran in two fresh Java 25 JVMs with reversed arm order. Independent Python validation covered the 512 disjoint F polynomials, their target sizes, every returned primitive proof, both work limits, the training receipts, fitted decisions and forced choices. The affected eight-module reactor passed 4,692 tests with 18 conditionally skipped. All 1,938 tested Java sources matched the complete freeze. The local build used the cached Surefire 3.5.6; the project pins 3.5.4. The native context-size check retained its original thresholds and passed after refreshing its reference from an independently green main commit. These comparisons measure logical work, not elapsed time.

## Java entry points

```java
var orderFit = LearnedPrimitiveOrdering.fit(genome, orderLessons);
var fit = PrimitiveMethodSelector.fit(genome, orderFit.model(), calibrationTasks);
var selector = PrimitiveMethodSelector.load(genome, fit.model());
var result = selector.solve(task);
boolean solvedWithinTheOriginalBudget = result.solved();

var supportFit = ProofSupportedOrdering.fit(genome, orderLessons);
var support = ProofSupportedOrdering.load(genome, supportFit.model());
var alternative = support.solve(task);
```

Charge the order fit's acquisition and formation, the selector fit work and the final model load. SUPPORT forms its own order model and shares the original lesson solves within its fit. When starting from an already trained ordering, account for its provenance and previously incurred cost in cold comparisons. Compare both study arms with `solveForced(task, method)` to preserve the paid dispatch. The modes apply to native node-count goals. An observed or custom-objective session takes its native fallback.

## Reproduction

From the repository root use Java 25, Maven and Python 3. Each invocation creates a new output directory. Running at the complete freeze reproduces the original case seed.

```sh
set -eu
seed=cc0a0d865db8aec2ae1ec1854f7e2044c0db7eb3
study="$PWD/docs/research/prospective-method-selection"
work=$(mktemp -d)
for r in 0 1; do
  for mode in primary small challenge support; do
    pairs=8; challenge=false; support=false
    case "$mode" in
      small) pairs=2 ;;
      challenge) challenge=true ;;
      support) support=true ;;
    esac
    mvn -B -ntp -pl regelsuche-learning -am -Dtest=PrimitiveMethodStudyTest \
      -Dsurefire.failIfNoSpecifiedTests=false -Dmethod.phase=final \
      "-Dmethod.research=$PWD/docs/research" "-Dmethod.freeze=$seed" "-Dmethod.rotation=$r" \
      "-Dmethod.pairsPerStream=$pairs" "-Dmethod.challenges=$challenge" "-Dmethod.support=$support" \
      "-Dmethod.output=$work/$mode$r" test
  done
done
python3 "$study/verify.py" "$work/primary0" "$work/primary1" F --freeze "$seed"
python3 "$study/verify.py" "$work/small0" "$work/small1" F --freeze "$seed" --pairs-per-stream 2
python3 "$study/verify.py" "$work/challenge0" "$work/challenge1" F --freeze "$seed" --challenges
python3 "$study/verify_support_rows.py" "$work/support0" "$work/support1" F --freeze "$seed"
python3 "$study/selection_ceiling.py" "$work/primary0/F"
```

The short development verification summaries link to the complete compressed verifier output and its digest. Each panel archive contains its mathematical ledgers and its proof paths, with the panel name as the top directory. Extract `F.tar.gz` next to the corresponding `training.json.gz` to compare the archive against a fresh JVM run with the same checker. The manifest gives SHA-256 hashes for the uncompressed bytes from both opposite rotations. [Development archives](development/) · [Frozen F archives and reconciliations](results/)
