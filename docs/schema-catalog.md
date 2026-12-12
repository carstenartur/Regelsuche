# Schema-Katalog

Regelsuche verwendet versionierte JSON-Schemas für Evidence, Manifeste,
Reproduktionsreceipts und externe Integrationsverträge. Diese Seite bietet einen
fachlich gruppierten Einstieg; der vollständige Bestand liegt unter
[`docs/schemas/`](schemas/).

## Verwendung

- Ein Schema beschreibt die zulässige Struktur eines Artefakts.
- Die jeweilige Laufzeitimplementierung und der unabhängige Verifier prüfen
  zusätzlich semantische Beziehungen, Hashbindungen und Ressourcenbilanzen.
- Ein erfolgreiches Schema-Parsing allein autorisiert keinen mathematischen
  oder wissenschaftlichen Claim.
- Inkompatible Vertragsänderungen erhalten eine neue Schema-ID oder Version;
  vorhandene Evidence wird nicht stillschweigend umgedeutet.

## Capability- und Release-Status

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-capability-status-v1`](schemas/regelsuche-capability-status-v1.schema.json) | Öffentliche Capability- und Claim-Matrix mit Evidence-Roots und Blockern |
| [`regelsuche-release-readiness-run-v1`](schemas/regelsuche-release-readiness-run-v1.schema.json) | Laufübergreifende Release-Readiness-Evidence |
| [`regelsuche-autonomous-candidate-qualification-v1`](schemas/regelsuche-autonomous-candidate-qualification-v1.schema.json) | Qualifikation eines retained autonomen Kandidaten |
| [`regelsuche-autonomous-candidate-qualification-run-v1`](schemas/regelsuche-autonomous-candidate-qualification-run-v1.schema.json) | Gebundener Qualifikationslauf |
| [`regelsuche-autonomous-candidate-qualified-utility-v1`](schemas/regelsuche-autonomous-candidate-qualified-utility-v1.schema.json) | Gepaarter Held-out-Nutzen mit und ohne Kandidat |

## Exakte Werte und Polynomtheorie

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-exact-rational-scalar-v1`](schemas/regelsuche-exact-rational-scalar-v1.schema.json) | Strikte Parse-Evidence für den versionierten exakten Rationalzahlbereich; semantische GCD- und Hashprüfung erfolgt durch den unabhängigen Replay-Verifier |
| [`regelsuche-exact-rational-polynomial-content-v1`](schemas/regelsuche-exact-rational-polynomial-content-v1.schema.json) | Exakte Nennerbereinigung und primitive ganzzahlige Inhaltszerlegung rationaler Polynome mit vollständigem Budget-, Arbeits- und Replay-Vertrag |

Die fachlichen Grenzen, kanonische Hashbildung und JSON-Reproduktion sind unter
[Exact rational scalar domain v1](exact-rational-scalar-domain.md) und
[Exact rational polynomial content v1](exact-rational-polynomial-content.md)
dokumentiert.

## Discovery-Domänen und Lifecycle

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-discovery-domain-descriptor-v1`](schemas/regelsuche-discovery-domain-descriptor-v1.schema.json) | Versionierte Beschreibung einer Discovery-Domäne |
| [`regelsuche-domain-discovery-evidence-v1`](schemas/regelsuche-domain-discovery-evidence-v1.schema.json) | Vollständige domänenspezifische Discovery-Evidence |
| [`regelsuche-discovery-lifecycle-handoff-v1`](schemas/regelsuche-discovery-lifecycle-handoff-v1.schema.json) | Repräsentationsfreie Übergabe in nachgelagerte Stufen |
| [`regelsuche-domain-discovery-export-v1`](schemas/regelsuche-domain-discovery-export-v1.schema.json) | Manifestgebundener Domain-Export |
| [`regelsuche-domain-discovery-export-verification-v1`](schemas/regelsuche-domain-discovery-export-verification-v1.schema.json) | Verifikation persistierter Exportbytes und Wurzelbindungen |
| [`regelsuche-domain-generic-discovery-qualification-v1`](schemas/regelsuche-domain-generic-discovery-qualification-v1.schema.json) | Qualifikation über mehrere mathematische Objekttypen |

## Evolution und Flagship-Experiment

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-evolution-split-manifest-v1`](schemas/regelsuche-evolution-split-manifest-v1.schema.json) | TRAIN-/VALIDATION-/FINAL-TEST-Trennung |
| [`regelsuche-evolution-study-plan-v1`](schemas/regelsuche-evolution-study-plan-v1.schema.json) | Eingefrorene Populations-, Mutations- und Ressourcenpolitik |
| [`regelsuche-evolution-train-search-suite-v1`](schemas/regelsuche-evolution-train-search-suite-v1.schema.json) | Reale gepaarte TRAIN-Suchsuite |
| [`regelsuche-evolution-train-fitness-v1`](schemas/regelsuche-evolution-train-fitness-v1.schema.json) | Rohwerte und Blocker der TRAIN-Fitness |
| [`regelsuche-evolution-generation-report-v1`](schemas/regelsuche-evolution-generation-report-v1.schema.json) | Generation, Lineage, Diversität und Rejects |
| [`regelsuche-evolution-population-run-v1`](schemas/regelsuche-evolution-population-run-v1.schema.json) | Vollständiger Populationslauf und Terminalstatus |
| [`regelsuche-evolution-rewrite-program-population-execution-protocol-v1`](schemas/regelsuche-evolution-rewrite-program-population-execution-protocol-v1.schema.json) | Versionierte Identität von Population-Engine-, Mutator-, Proposal-Scheduling-, Seed- und Survivor-Semantik |
| [`regelsuche-evolution-rewrite-program-population-execution-plan-v1`](schemas/regelsuche-evolution-rewrite-program-population-execution-plan-v1.schema.json) | Bindung eines unveränderten Study-Plans an ein Population-Execution-Protokoll |
| [`regelsuche-evolution-rewrite-program-execution-protocol-bound-retained-run-v1`](schemas/regelsuche-evolution-rewrite-program-execution-protocol-bound-retained-run-v1.schema.json) | Retained TRAIN-Lauf mit Evaluator- und Population-Execution-Bindung |
| [`regelsuche-evolution-rewrite-program-execution-protocol-bound-checkpoint-v1`](schemas/regelsuche-evolution-rewrite-program-execution-protocol-bound-checkpoint-v1.schema.json) | TRAIN-Checkpoint, der Resume an dieselbe Population-Execution-Identität bindet |
| [`regelsuche-evolution-rewrite-program-execution-protocol-bound-checkpoint-artifact-v1`](schemas/regelsuche-evolution-rewrite-program-execution-protocol-bound-checkpoint-artifact-v1.schema.json) | Process-independent Manifest-last-Checkpoint, der nested TRAIN-State an Execution Plan und Protocol bindet |
| [`regelsuche-evolution-rewrite-program-train-diagnostics-v1`](schemas/regelsuche-evolution-rewrite-program-train-diagnostics-v1.schema.json) | Content-addressed TRAIN-only Proposal-, Mutationstyp-, Alpha-Struktur- und Lineage-Diagnostik für versionierte Scheduler |
| [`regelsuche-learned-pattern-rule-promotion-receipt-v1`](schemas/regelsuche-learned-pattern-rule-promotion-receipt-v1.schema.json) | Receipt der engen assumption-free Polynom-Pattern-Promotion; Evidence-Hashes sind gebundene Referenzen und noch keine unabhängig verifizierte Promotionsevidence |
| [`regelsuche-learned-pattern-rule-authorization-bundle-v1`](schemas/regelsuche-learned-pattern-rule-authorization-bundle-v1.schema.json) | Zeit-, Genome-, Gene- und Repository-gebundener Manifestvertrag für die konkreten Qualification-Roots; enthält bewusst keinen PASS-Status |
| [`regelsuche-learned-pattern-rule-counterexample-evidence-v1`](schemas/regelsuche-learned-pattern-rule-counterexample-evidence-v1.schema.json) | Gene-spezifische, content-addressed Counterexample-Evidence mit vollständig eingefrorenem deterministischem Replay-Budget |
| [`regelsuche-learned-pattern-rule-authorization-receipt-v1`](schemas/regelsuche-learned-pattern-rule-authorization-receipt-v1.schema.json) | Produktionszulassungsreceipt, das native Split-/VALIDATION-/FINAL-TEST-Evidence, Counterexample-Replay und den exakten Promotion-Receipt bindet |
| [`regelsuche-learned-rewrite-program-replay-evidence-v1`](schemas/regelsuche-learned-rewrite-program-replay-evidence-v1.schema.json) | Kandidaten- und plan-gebundene Programmausführung mit geordneten Ergebnissen, vollständiger primitiver Lineage und Interpreter-Work-Ledger |
| [`regelsuche-learned-rewrite-program-authorization-receipt-v1`](schemas/regelsuche-learned-rewrite-program-authorization-receipt-v1.schema.json) | Produktionszulassung eines kanonischen `RewriteProgram`, gebunden an Topologie, autorisierte Leaf-Regeln, deren Applicability-Schema-Hashes, versionierte Program-Applicability-Semantik, deterministischen Replay und Work-Semantik |

Weitere Flagship-Verträge für Freeze, Reveal, Baselines und Work Accounting
liegen ebenfalls im Schema-Verzeichnis und sind in
[Flagship Freeze Execution](evolution-rewrite-program-flagship-freeze-execution.md)
beschrieben. Die mathematische Grenze des Promotion-Receipts steht unter
[Promotion gelernter Pattern-Regeln](learned-pattern-rule-promotion.md); die
stärkere Production-Qualification und der Stored-Receipt-Replay einer einzelnen
Pattern-Regel stehen unter
[Learned pattern rule authorization](learned-pattern-rule-authorization.md).
Zusammengesetzte Strategien haben eine eigene Grenze unter
[Learned RewriteProgram authorization](learned-rewrite-program-authorization.md):
Die Programmtopologie bleibt explizit, jede Source muss eine unabhängig
autorisierte Leaf-Regel verwenden, und Applicability wird nicht in ein
künstliches einzelnes Pattern verflacht.

`verifyLearnedPatternAuthorizationEvidence` erzeugt für einzelne Pattern-Regeln
eine deterministische Java-Fixture und prüft Schemas, Content-Hashes,
Split-Disjunktheit, VALIDATION-/FINAL-TEST-Parität, Counterexample-Budget und
Receipt-Querverweise mit dem unabhängigen Python-Verifier
`scripts/verify-learned-pattern-authorization.py`.
`verifyLearnedRewriteProgramAuthorizationEvidence` erzeugt zusätzlich ein
zusammengesetztes Programm mit Sequence, Choice, Repeat, Guard, Priorisierung
und Pruning. Der unabhängige Verifier
`scripts/verify-learned-rewrite-program-authorization.py` prüft dessen
Genome-/Plan-/Candidate-Bindungen, Leaf-Receipts und Leaf-Applicability-Schemas,
versionierte Program-Applicability-Semantik, kanonische Content-Hashes,
Ablaufgrenze, primitive Lineage, Pruning-Vollständigkeitsstatus und mechanisches
Work-Ledger.

## Benchmarks, Kosten und Reproduktion

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-historical-rediscovery-corpus-v1`](schemas/regelsuche-historical-rediscovery-corpus-v1.schema.json) | Eingefrorener Korpus für Reachability-, Richtungs- und Suchpolitikdiagnosen mit Negativkontrollen |
| [`regelsuche-generational-rule-mining-campaign-v1`](schemas/regelsuche-generational-rule-mining-campaign-v1.schema.json) | Generationengetrennte, exact-gated Schatteninventare mit Kandidatenentscheidungen und kumulativem Reachability-Vergleich |
| [`regelsuche-comparative-benchmark-v1`](schemas/regelsuche-comparative-benchmark-v1.schema.json) | Track-spezifische Vergleiche unter Informationsparität |
| [`regelsuche-candidate-independent-benchmark-run-v1`](schemas/regelsuche-candidate-independent-benchmark-run-v1.schema.json) | Kandidatenunabhängiger Benchmarklauf |
| [`regelsuche-discovery-cost-ledger-v1`](schemas/regelsuche-discovery-cost-ledger-v1.schema.json) | Vollständige Discovery- und Qualifikationskosten |
| [`regelsuche-amortization-report-v1`](schemas/regelsuche-amortization-report-v1.schema.json) | Amortisations- und Break-even-Auswertung |
| [`regelsuche-autonomous-discovery-result-card-v1`](schemas/regelsuche-autonomous-discovery-result-card-v1.schema.json) | Evidence-abgeleitete Ergebnisdarstellung |
| [`regelsuche-independent-reproduction-artifact-v1`](schemas/regelsuche-independent-reproduction-artifact-v1.schema.json) | Inhalt und Identität des Reproduktionspakets |
| [`regelsuche-independent-reproduction-artifact-v2`](schemas/regelsuche-independent-reproduction-artifact-v2.schema.json) | Inhalt und Identität des Reproduktionspakets |
| [`regelsuche-independent-reproduction-artifact-v3`](schemas/regelsuche-independent-reproduction-artifact-v3.schema.json) | Inhalt und Identität des historischen Reproduktionspakets mit Gradle 9.9.2 |
| [`regelsuche-independent-reproduction-artifact-v4`](schemas/regelsuche-independent-reproduction-artifact-v4.schema.json) | Inhalt und Identität des aktuellen Reproduktionspakets mit Gradle 9.9.3 |
| [`regelsuche-independent-reproduction-receipt-v1`](schemas/regelsuche-independent-reproduction-receipt-v1.schema.json) | Ergebnis eines Reproduktionslaufs |
| [`regelsuche-independent-reproduction-receipt-v2`](schemas/regelsuche-independent-reproduction-receipt-v2.schema.json) | Ergebnis eines Reproduktionslaufs |
| [`regelsuche-independent-reproduction-receipt-v3`](schemas/regelsuche-independent-reproduction-receipt-v3.schema.json) | Ergebnis eines Reproduktionslaufs im v3-Vertrag |
| [`regelsuche-independent-reproduction-receipt-v4`](schemas/regelsuche-independent-reproduction-receipt-v4.schema.json) | Ergebnis eines Reproduktionslaufs im v4-Vertrag |

## Solver und Proof

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-solver-obligation-v1`](schemas/regelsuche-solver-obligation-v1.schema.json) | Solver-neutrale mathematische Obligation |
| [`regelsuche-solver-result-v1`](schemas/regelsuche-solver-result-v1.schema.json) | Strukturiertes Backend-Ergebnis |
| [`regelsuche-solver-portfolio-report-v1`](schemas/regelsuche-solver-portfolio-report-v1.schema.json) | Auswahl, Ausführung und Konflikte eines Solver-Portfolios |
| [`regelsuche-open-target-conjecture-proof-v2`](schemas/regelsuche-open-target-conjecture-proof-v2.schema.json) | Proof-Evidence für Open-Target-Kandidaten |

## Plugins, Artefakte und Trust State

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-plugin-artifact-index-v1`](schemas/regelsuche-plugin-artifact-index-v1.schema.json) | Content-addressed Plugin- und Paketindex |
| [`regelsuche-plugin-artifact-resolution-v1`](schemas/regelsuche-plugin-artifact-resolution-v1.schema.json) | Deterministischer Auflösungsplan |
| [`regelsuche-plugin-signature-v1`](schemas/regelsuche-plugin-signature-v1.schema.json) | Detached Signaturmanifest |
| [`regelsuche-plugin-trust-store-v1`](schemas/regelsuche-plugin-trust-store-v1.schema.json) | Publisher-Keys und Widerrufe |
| [`regelsuche-plugin-trust-store-revision-v1`](schemas/regelsuche-plugin-trust-store-revision-v1.schema.json) | Signierte monotone Trust-State-Revision |
| [`regelsuche-plugin-trust-store-chain-checkpoint-v1`](schemas/regelsuche-plugin-trust-store-chain-checkpoint-v1.schema.json) | Lokaler Replay- und Fork-Schutz |
| [`regelsuche-plugin-checkpoint-operation-v1`](schemas/regelsuche-plugin-checkpoint-operation-v1.schema.json) | Vollständiger externer Checkpoint-Vorgang mit Scope, Intent und erwartetem/neuem Paar |
| [`regelsuche-plugin-distribution-operation-result-v1`](schemas/regelsuche-plugin-distribution-operation-result-v1.schema.json) | Bestätigter, abgewiesener oder unbekannter Vorgangsausgang, getrennt von lokaler Verfügbarkeit |
| [`regelsuche-plugin-package-config-v1`](schemas/regelsuche-plugin-package-config-v1.schema.json) | Explizite begrenzte Package-/PostgreSQL-CLI-Konfiguration |
| [`regelsuche-plugin-package-status-v1`](schemas/regelsuche-plugin-package-status-v1.schema.json) | Authority-geprüfter aktiver Package-Zustand |
| [`regelsuche-plugin-artifact-verification-v1`](schemas/regelsuche-plugin-artifact-verification-v1.schema.json) | Artefakt- und Signaturprüfung |
| [`regelsuche-plugin-artifact-gate-v1`](schemas/regelsuche-plugin-artifact-gate-v1.schema.json) | Fail-closed Ladeentscheidung |

## UI- und Diagnoseverträge

| Vertrag | Zweck |
| --- | --- |
| [`regelsuche-ast-rule-radar-v1`](schemas/regelsuche-ast-rule-radar-v1.schema.json) | AST-Positionen und lokal anwendbare Regeln |
| [`regelsuche-ast-rule-radar-search-v1`](schemas/regelsuche-ast-rule-radar-search-v1.schema.json) | Korrelation mit dem globalen Suchlauf |

HTTP-Verträge sind nicht Teil dieses Katalogs. Die verbindliche REST-Referenz
ist die mit der Anwendung ausgelieferte OpenAPI-3.1-Spezifikation.

## Pflege

Neue Schemas benötigen:

1. eine stabile `$id` und eindeutige Version;
2. strikte Behandlung unbekannter und doppelter Felder, soweit der Vertrag dies
   vorsieht;
3. positive und negative Charakterisierungstests;
4. einen unabhängigen Verifier für semantische Beziehungen;
5. eine fachliche Dokumentationsseite oder einen Eintrag in diesem Katalog;
6. eine explizite Migrations- oder Inkompatibilitätsentscheidung.

## Exact Darboux analysis

`regelsuche.darboux-analysis-request/v1` and `regelsuche.darboux-analysis-run/v1` are closed canonical runtime contracts in `DarbouxAnalysisJson`. The [exact-analysis documentation](discovery/darboux-analysis.md) describes all fields, operation scopes and explicit replay; the [source-bound qualification](research/darboux-extensions-20261212/README.md) records bounded validation. Original `darboux-planar@v1` transport remains unchanged.
