# Wissenschaftliche Reproduzierbarkeit

Regelsuche behandelt Reproduzierbarkeit als Teil des fachlichen Vertrags, nicht
als nachträgliche Sammlung von Logs. Konfiguration, Inputs, Inventar,
ausgeführte Arbeit, Ergebnisse, Fehler und Claim-Entscheidungen werden in
versionierten, hashgebundenen Artefakten festgehalten.

## Begriffe

| Begriff | Bedeutung in Regelsuche |
| --- | --- |
| Wiederholbarkeit | derselbe Checkout und dieselbe Umgebung erzeugen erneut dasselbe kanonische Ergebnis |
| Reproduzierbarkeit | eine deklarierte, gepinnte Umgebung rekonstruiert Ergebnis und Evidence aus den gebundenen Inputs |
| unabhängige Reproduktion | ein separates, begrenztes Artefakt wird ohne Vertrauen in den ursprünglichen Writer verifiziert und ausgeführt |
| diagnostische Vergleichbarkeit | Wandzeit, Durchsatz und Ressourcen werden mit Umgebung erfasst, sind aber nicht zwangsläufig byteidentisch |

Keine dieser Stufen beweist externe mathematische Neuheit oder allgemeine
Gültigkeit außerhalb des jeweiligen Vertrags.

## Reproduzierbare Einheit

Ein reproduzierbarer Lauf bindet mindestens:

- Repository-Revision und Dirty-Worktree-Policy;
- Schema- und Toolrevisionen;
- mathematische Inputs, Annahmen und Split-Identitäten;
- aktives Regelprofil und content-addressed Inventar;
- Such-, Lern-, Solver- und Ressourcenpolitik;
- Seeds und deterministische Tie-Break-Regeln;
- konfigurierte, ausgeführte, übersprungene und verbleibende Arbeit;
- Candidate- und Pfad-Lineage;
- Validation-, Counterexample- und Proof-Ergebnisse;
- Claim-Status, Blocker und Nicht-Claims;
- Hashes und Byteidentitäten aller autoritativen Artefakte.

Eine lose Sammlung erzeugter Dateien ohne Manifest und Cross-Bindings ist kein
vollständiges Reproduktionsartefakt.

## Kanonische und diagnostische Daten

### Kanonisch

Kanonische Felder bestimmen mathematische und wissenschaftliche Identität:

- normalisierte Ausdrücke und Annahmen;
- Regel-, Fall-, Corpus- und Programmidentitäten;
- Budgets und Work-Zähler;
- Ergebnisse und Terminalstatus;
- sortierte Lineage und Ressourcenbilanzen;
- Evidence-Roots und Claim-Entscheidungen.

Wo ein Vertrag Byteidentität fordert, werden UTF-8-Bytes, Feldreihenfolge,
Zahlenformat und Sortierung exakt festgelegt.

### Diagnostisch

Folgende Daten können umgebungsabhängig sein:

- Wandzeit und Durchsatz;
- Hardware, Runner und Container-Host;
- temporäre Pfade und Ports;
- Prozess-IDs;
- ausführliche Logs und nichtkanonische Traces.

Diagnostische Felder werden nicht in mathematische Content-Hashes aufgenommen,
sofern der konkrete Vertrag nichts anderes festlegt.

## Determinismus

Regelsuche reduziert unkontrollierte Quellen von Nichtdeterminismus durch:

- feste Seeds;
- kanonische Sortierung;
- deterministische Tie-Breaks;
- explizite Parallelitäts- und Collection-Grenzen;
- content-addressed Inputs und Inventare;
- vollständige Budget- und Terminalstatusbilanz;
- Wiederholung mit mehreren Parallelitätsgraden;
- Vergleich gegen unabhängige Hash- und Schema-Rekonstruktion.

Parallelität darf Reihenfolge und kanonisches Ergebnis nicht verändern. Ist ein
Algorithmus absichtlich probabilistisch, werden Seed und Samplingvertrag Teil
der Evidence.

## Negative Ergebnisse

Reproduzierbarkeit umfasst auch:

- keine Kandidaten erzeugt;
- Ziel nicht erreicht;
- Gegenbeispiel gefunden;
- Backend nicht verfügbar;
- Timeout oder technische Unterbrechung;
- mandatory Fall übersprungen;
- Nullresultat unter eingefrorenen Schwellen;
- Vergleichstrack verloren.

Solche Ergebnisse werden nicht entfernt oder durch einen Ersatzlauf
überschrieben. Ein vollständiges negatives Ergebnis ist wissenschaftlich
wertvoller als ein selektiv veröffentlichter Erfolg.

## Checkout-eigener Verifikationsvertrag

Der aktuelle vollständige Maven-Reaktor wird aus dem Repository-Root gestartet:

```bash
mvn -B -ntp -Pfull verify
```

Er führt die im Vollprofil gebundenen Tests, Evidence-Verifier,
Containerintegrationen und unabhängigen Reproduktionen aus. JDK 25, Maven
3.9.9+ aus der 3.x-Linie, Linux amd64, Docker und ein sauberer committed
Quellstand sind die Voraussetzungen für diese vollständige Qualifikation.
Der CI-Produktjob ergänzt die Profile `sdk-release,web-workbench-image`.
Isolierte JMH-, SymPy-, Git-freie und fachliche Qualifikationen bleiben eigene
Maven-Aufrufe; erst deren erforderliche Ergebnisse und die abschließende
Coverage-/Collection-Prüfung tragen den geschützten Check
`Checkout-local ciCheck`. GitHub Actions enthält keine alternative fachliche
Erfolgsdefinition.

Für fokussierte lokale Prüfung:

```bash
mvn -B -ntp -pl regelsuche-core -am test
```

Das ausgewählte Modul und seine Reaktorabhängigkeiten bestimmen diesen
begrenzten Prüfumfang. Die vollständige Zuordnung steht in
[Testing und Verifikation](testing.md).

## Qualifizierte Referenz-Campaign

```bash
mvn -B -ntp verify
```

Der normale Produktreaktor erzeugt die aktuelle Hidden-Rule-Evidence in App.
`MavenQualifiedReleaseReadinessIT` im abschließenden Aggregatmodul führt damit
den bestehenden qualifizierten Runner und den Java-Verifier aus. Die gebundene
Campaign-, Qualification-, Utility- und Release-Readiness-Evidence liegt unter:

```text
regelsuche-quality-aggregate/target/reports/release-readiness-qualified/
```

Im Vollprofil vergleicht `MavenPublicReproductionIT` zusätzlich zwei unabhängig
gebaute Maven-Produkte und den gepinnten Container byteweise. Der ältere
Standalone-Aufruf
`./gradlew :regelsuche-release:runQualifiedReleaseReadinessWithHiddenRuleEvidence`
und seine `regelsuche-release/build/reports/`-Ausgaben bleiben als eigener Weg
erhalten; sie liefern keine Ersatzinputs für die aktuelle Maven-Prüfung.
Siehe [Release Readiness](release-readiness.md).

## Vergleichende Benchmarks

Die aktuelle öffentliche Reproduktion gehört zu `MavenPublicReproductionIT`
im Vollprofil. Der folgende Shell-Einstieg ist ein Kompatibilitätsalias für
exakt `mvn -B -ntp -Pfull verify` und akzeptiert keine zusätzlichen Argumente:

```bash
bash scripts/run-comparative-benchmarks-verification.sh
```

Es gelten dieselben Maven-Voraussetzungen. Die Vergleichsberichte liegen unter
`regelsuche-quality-aggregate/target/reports/maven-public-reproduction/comparative/`.

Vergleichstracks binden Informationszugriff, Inventare, Budgets,
Konfiguration-mal-Fall-Matrizen und Coverage Gaps. Ergebnisse unterschiedlicher
Tracks werden nicht in einem universellen Score zusammengeführt.

Siehe [Comparative Discovery Benchmarks](discovery-benchmarks.md).

## Unabhängiges Reproduktionsartefakt

Das unabhängige Artefakt enthält nur deklarierte Inputs, Runtimebestandteile,
Verifier und erwartete Wurzeln. Es soll eine Reproduktion ermöglichen, ohne den
ursprünglichen Writer oder den vollständigen Entwicklungscheckout als Autorität
zu verwenden.

Der Vertrag umfasst insbesondere:

- Manifest mit vollständiger Dateimitgliedschaft;
- SHA-256 und Bytelängen;
- symlink-sichere Pfadprüfung;
- Schema- und Cross-Artifact-Verifikation;
- Ausführungsreceipt mit explizitem Ergebnis;
- keine implizite Aufwertung von Claims.

Details: [Independent Reproduction](independent-reproduction.md).

## Containerreproduktion

Container dienen als gepinnte Ausführungsumgebung, nicht als eigene
wissenschaftliche Semantik. Das Runtime-Image enthält nur die benötigte
Distribution und Tools; der Writer im Checkout und der Consumer im Container
werden getrennt verglichen.

Ein erfolgreicher Containerlauf muss:

1. die gebundenen Inputs verwenden;
2. dieselben kanonischen Artefakte erzeugen;
3. vollständige Fehler- und Ressourcenstatus retainen;
4. keine Source-Tree-Datei verändern;
5. byteidentische Wurzeln liefern, soweit vorgeschrieben.

## Split- und Leakage-Reproduzierbarkeit

Bei TRAIN-/VALIDATION-/FINAL-TEST- oder CALIBRATION-/TEST-Verträgen werden nicht
nur Dateien, sondern Informationsgrenzen reproduziert.

Verifier prüfen je nach Experiment:

- disjunkte Case-, Family-, Exact-, Alpha-, Input- und Target-Identitäten;
- verbotene Referenzen in Source- und Runtime-Oberflächen;
- Abwesenheit späterer Ergebnisse zum Freeze-Zeitpunkt;
- stage-spezifische Reveal-Autorisierung;
- genau einmalige FINAL-TEST-Nutzung;
- vollständige Exposure- und Selection-Bindung.

Ein mathematisch identischer Lauf mit verletzter Informationsgrenze gilt nicht
als Reproduktion desselben wissenschaftlichen Experiments.

## Performance-Reproduktion

Performancewerte benötigen zusätzlich:

- JDK/JVM und Toolversion;
- Hardware oder Containerumgebung;
- Warm-up, Forks, Iterationen und Stichprobenpolitik;
- Einheit und Benchmarkidentität;
- Allocation-Messung, soweit unterstützt;
- Vergleich von Referenz- und optimiertem Backend bei identischer Semantik.

Wandzeit darf ein Engineering-Ratchet begründen, ersetzt aber keine kanonischen
primitive, programminternen, äußeren Such- oder Exact-Audit-Work-Zähler.

## Archivierung

Ein archivierter wissenschaftlicher Stand bindet:

- unveränderliche Release- oder Commitrevision;
- Quellcode und Runtimeartefakte;
- Roh-Evidence und generierte Tabellen/Abbildungen;
- Schema- und Toolrevisionen;
- Claim- und Limitationsdokumentation;
- Zitationsmetadaten;
- DOI oder einen vergleichbaren unveränderlichen Archivverweis.

Ein später aktualisiertes Repository darf nicht als identisch mit dem
archivierten Evaluationsstand dargestellt werden.

## Grenzen

Auch eine erfolgreiche technische Reproduktion bestätigt nur:

- dass der deklarierte Lauf erneut ausgeführt wurde;
- dass die gebundenen Artefakte und Entscheidungen rekonstruiert wurden;
- dass die dokumentierten Invarianten in der geprüften Umgebung gelten.

Sie bestätigt nicht automatisch:

- mathematische Wahrheit außerhalb des Validators;
- formalen Proof ohne entsprechende Solver-Evidence;
- externe Neuheit;
- Interessantheit oder Bedeutung;
- Skalierbarkeit auf andere Corpora oder Domänen;
- produktive Betriebsreife.

## Siehe auch

- [Independent Reproduction](independent-reproduction.md)
- [Release Readiness](release-readiness.md)
- [Discovery- und Forschungsstand](discovery-status.md)
- [Testing und Verifikation](testing.md)
- [Schema-Katalog](schema-catalog.md)
