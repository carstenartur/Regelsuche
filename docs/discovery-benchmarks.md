# Comparative Discovery Benchmarks

Issue #235 defines comparative evidence by capability and information regime. The benchmark layer must not collapse target-directed search, hidden-rule rediscovery, open-target conjecture generation, transfer, equality validation, proof and autonomous campaign control into one leaderboard.

The authoritative report schema is `regelsuche.comparative-benchmark/v1`. Every report carries the fixed policy:

```text
NO_UNIVERSAL_SCORE_TRACK_SCOPED_CLAIMS_ONLY
```

## Executable suite

The suite `comparative-baselines-initial/v3` measures three separate tracks.

### Target-directed search

Three internal Regelsuche strategies receive exactly the same input expressions, visible exact targets, default rewrite inventory and search budgets. The configured strategies are deterministic BestFirst, the project’s AStar variant and Beam search.

The report records target reachability, explored states, generated successors, path length and engine invocations separately. These results do not imply a universal strategy ordering, and runtime is deliberately excluded from canonical capability evidence.

### Equality validation

Three backends receive the same two real-polynomial equality statements with no assumptions and the same requested symbolic-certificate strength:

1. Regelsuche’s exact rational polynomial normal form;
2. external SymPy CAS, pinned in the verification environment;
3. external Z3, with proof-object retrieval on confirmed equalities.

Validation is not discovery. A backend that only checks equality is not scored as a failed conjecture generator. Likewise, a successful search path is not proof. Only the Z3 result may report `FORMAL_CERTIFICATE_RETAINED`; internal normal-form and SymPy certificates remain validation evidence.

The SymPy adapter rejects assumptions, division, calls and unsupported exponent forms before process invocation. A missing executable, timeout, translation rejection and mathematical refutation remain distinct outcomes.

### Target-free simplification competition

The equality-validation track uses external systems as validators: they receive both sides of a statement and decide equality. That role cannot show how Regelsuche compares as a rewriting system. The `SIMPLIFICATION_COMPETITION` track therefore executes eight target-free configurations:

1. Regelsuche untargeted best-first search over the default rewrite inventory, through `SearchProblem.withoutTarget()`;
2. a deterministic seeded randomized-valid rewrite control over the same production inventory and search budget;
3. external SymPy `simplify`;
4. external SymPy `factor`;
5. external SymPy `cancel`;
6. external SymPy `together`;
7. external SymPy `apart`;
8. external SymPy `trigsimp`.

No configuration receives the pinned reference form. The parity manifest `target-free-simplification/v2` therefore sets `targetVisible=false` and `hiddenReferenceVisible=false`.

Each configuration contributes exactly one output. Every SymPy configuration applies exactly one named native operation; there is no opaque operation-selection pipeline. Both internal configurations select one state from their target-free search using the same fixed policy that is part of the configuration hash: lowest `ExpressionScorer` total, then normalized expression text, then search depth. A reference-shaped state that was merely visited but not selected does not count as a hit.

All selected outputs are compared by the same surface judge, `ExpressionCanonicalizer`. A case is reached when the canonical hash of the selected expression equals the canonical hash of the pinned reference form. This avoids treating notation differences such as SymPy’s `**` and Regelsuche’s `^` as different results.

The reference is intentionally called a **pinned reference form**, not “the simplest form”. The current benchmark does not define a universal simplicity ordering and therefore cannot claim that a different equivalent output is worse in general.

#### Why the native operations are separate

`simplify`, `factor`, `cancel`, `together`, `apart` and `trigsimp` are materially different algorithms with different preferred output forms. Combining them into one hidden sequence or choosing the best result after observing the reference would give the external system an undeclared portfolio advantage.

Each operation therefore has its own backend ID, environment identity, policy hash and seven-case result matrix. The operation name and exact Python script are content-bound. A result from `factor` cannot silently stand in for a result from `simplify`, and an operation that leaves an expression unchanged remains visible rather than being replaced by a more favorable operation after evaluation.

#### Seeded randomized-valid control

The control is reported as `SystemKind.ABLATION`, not as an external system and not as the ordinary Regelsuche configuration. It changes only the bounded scheduling order of production-valid rewrites.

A fresh `RandomMonteCarloSearchStrategy` delegate is created for every case. The frozen base seed is combined with the stable canonical source hash, so repeated calls on the same runner and independent clean runners consume the same per-case random stream. The base seed, derivation policy and delegate identity are part of the configuration policy hash.

The complete contract and claim boundary are documented in [Deterministic randomized-valid simplification control](randomized-valid-simplification-control.md).

#### Assumptions and current validation boundary

Cases may declare assumptions such as `x - 1 != 0` for rational cancellation. The selected Regelsuche and randomized-control paths retain the side conditions emitted by their rewrite steps; an output only counts when all emitted conditions occur in the case’s canonical assumption contract.

The external adapter can bind symbol-scoped assumptions directly. Composite declarations such as `x - 1 != 0` cannot currently be represented as SymPy symbol assumptions and remain visible as a configuration limitation. An independent assumption-aware validator for every produced output is therefore still a machine-readable coverage gap. The benchmark does not claim that this gap is already closed.

#### Retained primary head-to-head outcome

The pinned corpus contains seven algebraic cases. The primary Regelsuche-versus-SymPy-`simplify` result remains unchanged and is not rewritten merely because additional diagnostic operations are added:

| Case | Family | Regelsuche untargeted best-first | SymPy `simplify` |
|---|---|---|---|
| `(x + 0) * 1` → `x` | identity | reached | reached |
| `x * 0 + y` → `y` | annihilator | reached | reached |
| `(a + b) * (a + b)` → `(a + b) ^ 2` | power-folding | reached | reached |
| `x + x` → `2 * x` | linear-combination | reached | reached |
| `(2 * x + 4) / 2` → `x + 2` | rational-reduction | reached | reached |
| `(x^2 - 1) / (x - 1)` → `x + 1` | rational-cancellation | reached | reached |
| `(x^3 - 1) / (x - 1)` → `x ^ 2 + x + 1` | polynomial-division | **not reached** | reached |

Regelsuche reaches six of seven pinned reference forms, SymPy `simplify` reaches seven of seven. The expanded track claim remains `NEGATIVE`; losing evidence is not deleted or converted into a passing claim. The randomized control and the five additional named SymPy operation configurations each contribute seven retained per-case results to the canonical bundle. They diagnose operation-specific behavior but do not rewrite or replace the primary comparison.

#### What the first retained loss diagnosed

The first bundle recorded `(2 * x + 4) / 2` and `(x^2 - 1) / (x - 1)` as not reached. Replaying the untargeted search showed that this was not a search-budget effect. Four atomic capabilities were missing, and each is now a separate rule:

- `ast_distribute_division_over_sum` — `(A ± B) / C → A / C ± B / C`;
- `ast_cancel_division_factor` — `(A * B) / A → B`, retaining `A != 0` unless the factor is a known non-zero literal;
- `ast_fold_numeric_arithmetic` — exact integer arithmetic only;
- `ast_square_literal_split` — exposes a perfect-square literal to the existing difference-of-squares rule.

No single benchmark-shaped shortcut was added for the two repaired cases.

#### Why the track keeps a loss

Closing every benchmark-exposed gap inside the measured configuration would turn the benchmark into self-confirmation. Exact univariate polynomial division is implemented as `ast_polynomial_exact_division`, but it belongs to the standard-disabled pack `core-exact-polynomial-division`.

Consequently:

- the default benchmark inventory still misses the cubic case;
- the capability can be evaluated explicitly with `--enable-pack core-exact-polynomial-division` or profile `all`;
- changing its default status requires a conscious benchmark-version and evidence update.

This keeps implementation progress separate from the frozen configuration used for the retained comparison.

## Retaining losses instead of hiding them

The publication gate is **claim consistency**, not success. A comparative benchmark that can only be published when the local system wins every case cannot produce information about competing systems.

The gate is fail-closed in these ways:

- every configured evaluation must exist — the writer requires the complete Cartesian matrix per track;
- every result must have disposition `EXECUTED`; an unavailable, timed-out or crashed system means the evidence was not produced and must not replace a prior complete bundle;
- a claim status must equal the status derived from its own track’s results;
- every measured track must carry a retained claim.

An `EXECUTED` but incorrect result is legitimate retained evidence. Deleting it would be selective reporting.

The expected matrix size is derived from the number of same-track configurations and cases. Adding a named operation therefore cannot be accidentally omitted by forgetting to update a separate hard-coded result total.

## Information parity

Each track has one `InformationParityManifest` containing visibility flags and hashes for the input corpus, inventory, budget, Research Brief, qualification split and mandatory evaluations. Each configuration references exactly one same-track manifest.

The current suite keeps all hidden-reference, family-label, TEST-label, qualification-label and review-label visibility flags false. Target visibility is true only for target-directed search and equality validation. The simplification competition sets it false.

The two internal simplification configurations share the exact same input corpus, default rewrite inventory and `SearchHeuristic` budget. Their different scheduling policies remain configuration identities, not hidden information differences. All six external configurations receive the same source expression and declared assumptions; only the one explicitly named native SymPy operation differs, and that difference is bound into the configuration identity.

## Canonical evidence

One run replaces the complete output directory:

```text
<run>/
  report.json
  parity-manifests/
  configurations/
  cases/
  results/
  claims/
  coverage-gaps/
```

Every configuration, case, result and claim is SHA-256 linked. Resource accounting is fail-closed:

```text
configuredWork = executedWork + skippedWork + remainingWork
completedMandatoryEvaluations <= mandatoryEvaluations
```

Publication additionally requires the complete Cartesian matrix of every configuration and every case in the same track. If even one configured evaluation is missing, the writer rejects the run before replacing prior retained evidence.

Repeated runs with the fixed environment must produce byte-identical bundles. The verifier also checks that every standalone retained object is exactly the corresponding object embedded in `report.json`.

## Explicit coverage gaps

Unmeasured work is not omitted. The report currently retains machine-readable gaps for:

- an equality-saturation competitor with exact side-condition provenance;
- a multi-domain simplification corpus;
- independent assumption-aware validation of every simplifier output;
- hidden-rule rediscovery with an independent induction engine beyond the two search schedulers below;
- open-target discovery with an information-equivalent external generator;
- fully held-out cross-family transfer;
- adaptive scheduling when multiple campaign branches remain eligible and uniform allocation across unlike stage resources;
- discovery-component ablations.

The public #355 controller comparison independently executes production feedback, fixed-uniform candidate slots and a fixed schedule without feedback. The retained matrix records both formation branches and all ten resource dimensions for every controller. [Protocol and measured results](autopilot-controller-comparison-results.md).

The randomized-valid simplification control and the six named native SymPy operation baselines are no longer coverage gaps: each is a configured seven-case matrix whose operation or scheduling policy is content-bound. A remaining gap disappears only when its required raw evidence is executed and retained under the corresponding information-parity manifest.

## Hidden-rule rediscovery with two search schedulers

Track B reuses the 20 opaque tasks from #227. The two configurations change the
search scheduler between BestFirst and the project's A* implementation. Both
use the same learner, primitive inventories, observable concrete endpoints,
search limits, holdouts and post-hoc evaluator. Generalized reference rules
and family labels reside in the evaluation-only test catalog. The evidence
records the input and limits for each case, the active inventory, candidate
and validation evidence, search work and failures for both configurations.

| On the fixed 20 cases | BestFirst | Project A* |
| --- | ---: | ---: |
| Accepted rediscoveries | 19 | 19 |
| Formation search states explored | 64 | 64 |
| Formation transformations generated | 66 | 66 |
| False positives / executed negative holdouts | 0 / 38 | 0 / 38 |
| Skipped negative holdouts | 2 | 2 |

Both schedulers miss the observable endpoint on case 020. Candidate validation
uses the existing #227 evaluator. The benchmark tests the effect of scheduler
choice with the same induction pipeline. The current Maven app test suite produces
`app/target/reports/hidden-rule-pilot/comparison.json`. The checkout verification compares the canonical report with
a fresh execution in the pinned benchmark image.

## Shared-fragment rewriting and equality saturation

This opt-in comparison covers the unconditional part of #235 Track E2. BestFirst
and the proof-required EqSat strategy receive the same source, the same ordered
inventory of eight built-in exact pattern rules, and the operator-count objective.
Both use Regelsuche's parser. The shared fragment has variables, integer leaves,
ordered addition, subtraction and multiplication, and literal powers from 1 to 4.
Three controls retain the reason that guarded division, symbolic powers or
function calls cannot enter this lane. The guarded control retains its supplied
assumption alongside the two unsupported results.

The reference operator count is used after extraction. The judge checks exact
polynomial equality and requires that the selected result introduced no assumptions.
BestFirst preserves binary grouping and retains a concrete path. Replay applies
each named rule to the recorded occurrence and checks the resulting ordered AST.
Each available EqSat proof is retained as encoded certificate bytes with a SHA-256
hash and checked after decoding against independently supplied endpoints and rule
definitions. The proof-object flag refers to this certificate. A checked equality
certificate and a miss on the cost target can occur in the same result. An EqSat
fallback without a certificate receives a separate proof-unavailable verdict.

| Input | Reference operator count | BestFirst | EqSat |
| --- | ---: | ---: | ---: |
| `(x + 0) * (1 * (y + 0))` | 1 | 1 | 1 |
| `(x + 0) * 0 + y` | 0 | 0 | 0 |
| `(x - 0) - (y - 0)` | 1 | 1 | 1 |
| `(x + 0) * (x + 0)` | 1 | 1 | 1 |
| `x + (y + z)` | 2 | 2 | 2 |
| `(x - x) + y` | 0 | 2 | 2 |

Both systems reach five of the six reference costs. EqSat retains valid equality
certificates for all six outputs. The annihilation case now extracts `y` after a
fix for cached parent matches invalidated by child unions. Both miss the
cancellation case because the shared inventory does not include that rule.
The report retains path depth, state and successor counts separately from
e-nodes, scans and proof work.
Each system has a separately declared budget in its native units. These results
support a comparison of qualified outputs on the fixed cases.

The historical standalone Gradle invocation was:

```bash
./gradlew :regelsuche-benchmarks:run \
  --args='--shared-rewrite-fragment build/reports/shared-rewrite-fragment.json'
```

The path is relative to the Java process working directory. The single report
uses `regelsuche.shared-fragment-rewrite-benchmark/v1`. The current complete Maven verification below retains two independently
built checkout reports and the pinned-container report under
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/shared`
and compares their bytes.
Assumption-aware EqSat and cross-system matched work remain open.

## Reproduction and verification

The complete benchmark contract is part of the checkout-owned Maven full lifecycle:

```bash
mvn -B -ntp -Pfull verify
```

The existing `bash scripts/run-comparative-benchmarks-verification.sh` command
is a compatibility alias for exactly this lifecycle. It intentionally rejects
arguments rather than translating Gradle flags or accepting options that could
skip the required checks. Run Maven directly for custom options.

Required host tools for the full lifecycle are Java 25, Maven and a reachable
Docker daemon on a supported platform. The comparative reproduction is performed
by the existing `MavenPublicReproductionIT` Failsafe execution, not a second
verification implementation. It builds two independent Maven source copies and
a pinned container, runs the existing comparative producer and validates and
compares their complete public evidence. The existing pinned SymPy/Z3 and
Python schema/byte controls execute within the isolated worker. The hidden-rule,
shared-fragment and preparation-panel controls are retained.

The comparison outputs are retained under
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/comparative`.
The full lifecycle deliberately includes the other required reproduction checks.
See [Maven verification migration](maven-verification-migration.md) and
[#749](https://github.com/carstenartur/Regelsuche/issues/749) for the remaining
build-authority work. This alias does not authorize an external study or release.
