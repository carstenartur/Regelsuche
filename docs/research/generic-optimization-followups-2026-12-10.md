# Implementierte Folgeänderungen der generischen Optimierung

Stand: **10. Dezember 2026**. Diese Integrationsübersicht bindet drei Regelsuche-
und zehn Sandbox-Änderungen an veröffentlichte Quellen und die vorhandenen
Prüfnachweise. Sie beschreibt die Schritte von den kleinen Änderungen zur
regulären Integration; die [Transferübersicht](bouncy-castle-generic-implementation.md)
erläutert die Fähigkeiten und deren fachliche Grenzen.

## Regelsuche: allgemeine Discovery-Zugänge

Die drei Änderungen nutzen den gewöhnlichen Discovery-Katalog und Runner sowie
CLI und Web-Workbench. Die Programmpläne erhalten offene Aufruferpflichten;
die Java-Berechnungspläne verwenden den normalen Optimizer und dessen
unabhängigen Checker.

| Änderung | Gebundener Code | Voraussetzung in `main` | Vorhandener Nachweis und Grenze |
|---|---|---|---|
| D: allgemeine geordnete Programmpläne, PR #1630 | [9d247c6f](https://github.com/carstenartur/Regelsuche/tree/9d247c6ff2410c092ae78c690974f10a71ac75b2) | Die bereits integrierten Kerne einschließlich skalarer Reduktion #1624 und Transport #1627 | [38 Tests über 21 Module; nativer Hotspot-Gate grün](https://github.com/carstenartur/Regelsuche/blob/44451d195949ef1c33d7a8e66a796da95edf37b2/research/qualification/program-native-complexity-20261210/README.md). Kosten- und Transportbuchungen sowie die Assertions bleiben nach den Methodenaufteilungen erhalten. Kein lokaler vollständiger Gradle-Lifecycle. |
| E: rationale Mehrfachausgaben im Programmplan | [e441ce13](https://github.com/carstenartur/Regelsuche/tree/e441ce138af3d2be915e494c12819cde31680c53) | D als tatsächlich gemergter Vorgänger | [23 Tests über 21 Module; nativer Hotspot-Gate grün](https://github.com/carstenartur/Regelsuche/blob/95277dfef6eb913dbd1f1a34506f537efe605274/research/qualification/rational-program-native-20261210/README.md). Der eigene Rational-Transporthelper und die bestehende Kostendelegation sind enthalten; offene Pflichten bleiben sichtbar. |
| F: registrierte Java-Berechnungspläne | [25814b75](https://github.com/carstenartur/Regelsuche/tree/25814b75639fc394ba0687dcec989f6b6c2b820b) | Transport #1627 und explizite binäre Computation-Körper #1628 | [Frischer nativer Hotspot-Gate: 17 Hotspots, null Verletzungen](../../research/qualification/generic-integration-20261210-final/verification.json). Die ältere SDK-Archivqualifikation hat ihren eigenen Quellstand. |

Die [frische gemeinsame Quellenqualifikation](../../research/qualification/generic-integration-20261210-final/README.md)
bindet den separaten Referenzbaum [814baf99](https://github.com/carstenartur/Regelsuche/tree/814baf990de48f56b835ae12f23d9999de35dd27)
an 50 Tests in zehn Klassen über 21 Maven-Module, ohne Fehler oder Skips.
Der zugehörige Quellenverweischeck und der native Hotspot-Gate bestehen.
Dieser gemeinsame Lauf wird nicht als Einzelprüfung eines anderen Zweigs
oder als neu gebautes SDK-Archiv ausgegeben.

F hat zusätzlich eine [frühere gebundene Auslieferungsqualifikation](https://github.com/carstenartur/Regelsuche/blob/25814b75639fc394ba0687dcec989f6b6c2b820b/examples/external-consumers/java-computation-discovery-java25/QUALIFICATION-8e7ddaae.json)
auf Quellstand `8e7ddaae`: 56 Fach-/SDK-/CLI-/App-Tests, 20 Java- und
58 Python-Archivverträge, 13 öffentliche SDK-Module, identische Bytes und
Metadaten in 7.109 Java-/Python-Archivmitgliedern sowie drei Verbraucher mit
leeren Caches und 2/25/1 Tests. Diese Ergebnisse bleiben an jenem Baum gebunden.

## Sandbox: zehn getrennte Änderungen

Die [ursprünglichen Protokolle und XMLs](https://github.com/carstenartur/sandbox/blob/03c0af2a9a0a7d088514900d782776581c875e59/qa/math-optimization/results/2026-12-10-review-slices/README.md)
binden die folgenden Fokusläufe an ihre jeweiligen Quellen. Zahlen aus
verschiedenen Aufrufen sind keine disjunkte Gesamtabdeckung. Unmarkierte
Fokuszahlen bedeuten null Fehler und null Skips; die benannten Ausnahmen
bleiben erhalten.

| Änderung | Gebundener Code | Voraussetzung in `main` | Vorhandener Nachweis und Grenze |
|---|---|---|---|
| SDK-Pin | [23581fb8](https://github.com/carstenartur/sandbox/tree/23581fb80ef26fb73a77d8584b05d3a446e525af) | Ranking #2065 auf dem integrierten #2064-Stand | Historische saubere SDK-Bauten: 162 Tests plus getrennte vier Trace-Tests; zweiter Bau 166 Tests. Sieben JARs und acht POMs bytegleich, 23 Bootstrap-Verträge. Der Pin selbst führte keinen neuen JVM- oder UI-Lauf aus. |
| Gemeinsames Strukturprüfungsbudget | [85f3e7f9](https://github.com/carstenartur/sandbox/tree/85f3e7f993cca8cfa607a9ff1449bb4bdc3bb87b) | SDK-Pin | 11 Tests grün. Native LTK-/Apply-/Redo-Prüfung bleibt eigener Gate. |
| Effektbewahrende Wiederverwendung | [66426ac8](https://github.com/carstenartur/sandbox/tree/66426ac89d8a09a8173300fa9f844a58b2769b88) | Strukturprüfungsbudget | 19 Tests grün: acht Quelltests und elf Replay-Tests. Assist- und Workbench-Pfade sind separat nativ zu prüfen. |
| Geordnete öffentliche Potenzen | [13e61216](https://github.com/carstenartur/sandbox/tree/13e61216e233724a5da9cb3a18b9dd5d2c1257ac) | SDK-Pin | 31 Tests grün: sechs geordnete, neun feste und 16 Fensterfälle. Native Vorschau und Apply/Undo bleiben eigener Gate. |
| Quellgeprüftes Barrett-Verfahren | [ea50f9a0](https://github.com/carstenartur/sandbox/tree/ea50f9a0f426a5a5f4c775931b4a7fb496d0080c) | SDK-Pin | 20 Tests grün: vier Barrett-Quelltests und 16 Immutable-Value-Fälle. Keine Laufzeitmessung; native Anwendung separat. |
| Skalarakkumulatoren | [f5635181](https://github.com/carstenartur/sandbox/tree/f5635181dd5a1ae3f158b4aeb92afb3791859e77) | Strukturprüfungsbudget | 16 Tests grün: fünf Akkumulator- und elf Replay-Fälle. Expliziter Aufrufervertrag; keine automatische UI-Zulassung. |
| Quadratische Nenner | [98f34c38](https://github.com/carstenartur/sandbox/tree/98f34c388f93253bd0a86f8bef848de525b166de) | SDK-Pin; Metadatenkorrektur `4f24dc8e` ist Teil dieses Änderungssatzes | 62 gemeldete Fälle: **61 bestanden, ein Upstream-Skip**, keine Fehler. Native koordinierte Anwendung bleibt eigener Gate. |
| Private Arbeitspuffer | [87a7d00d](https://github.com/carstenartur/sandbox/tree/87a7d00d842877820523a9e622175b07b27fcba8) | Effektbewahrende Wiederverwendung | Vier eigenständige rote Quellregressionen erhalten; anschließend **elf Tests grün**. Der native Scratch-Assist wurde dabei nicht ausgeführt. |
| Binärfeldpotenzen (G) | [82dc3074](https://github.com/carstenartur/sandbox/tree/82dc3074ad092bfb4b88d5bfa3512ba2a269d7b6) | SDK-Pin | 14 Tests grün: sieben Potenz- und sieben Inversionsfälle. Native Vorschau und Apply/Undo bleiben eigener Gate. |
| Berechnete Byte-Packung (H) | [a0507e15](https://github.com/carstenartur/sandbox/tree/a0507e15fa1c4367834ca288e2eb420014ef86b8) | Binärfeldpotenzen G | Erster 30er-Lauf: **29 bestanden, ein Fixturefehler**; danach ein gezielter grüner Einzelreplay. Kein neuer vollständig grüner 30er-Lauf; native Optionen-/Initializer-Prüfung steht separat aus. |

Der SDK-Pin [23581fb8](https://github.com/carstenartur/sandbox/tree/23581fb80ef26fb73a77d8584b05d3a446e525af) erhält dieselbe Featureänderung wie
`8668dfb5` und zusätzlich den bereits für die Ranking-Änderung erzeugten
[Help-Nachweis](https://github.com/carstenartur/sandbox/blob/23581fb80ef26fb73a77d8584b05d3a446e525af/qa/math-optimization/results/2026-12-10-ranking-help-provenance/README.md).
Die [SDK-Quittung](https://github.com/carstenartur/sandbox/blob/23581fb80ef26fb73a77d8584b05d3a446e525af/qa/math-optimization/results/2026-12-10-sdk-general/README.md)
bindet weiterhin Regelsuche `7fed0cdb`, Baum
`cbdc82f7769253e079336a0ccc0f43b9b68fca5c`. Historische Help-Aufnahmen behalten
ihre tatsächliche SDK-/Adapteridentität; die Pin-Änderung erzeugt keine neue
native UI-Qualifikation und keine neue Maven-Central-Veröffentlichung.

Bei quadratischen Nennern ist die acht Dateien umfassende
[Metadatenkorrektur `4f24dc8e`](https://github.com/carstenartur/sandbox/commit/4f24dc8eb592ea56592b3f91d4822190ee29bd0f)
bereits im Familienzweig enthalten. Sie ist kein elfter Familienzweig. Der
übersprungene Upstream-Test benötigte die nicht gesetzte Property
`sandbox.math.bc.rational.upstream`; er gilt nicht als ausgeführte Qualifikation.

Für H ist der Fixturefehler samt diagnostischem Fehlreplay dokumentiert.
Erst der Test-only-Commit machte den isolierten positiven Einstieg öffentlich
und beseitigte dessen Warnung über eine unbenutzte private Methode. Der
anschließende einzelne Test bestand. Die vollständige 30er-Auswahl wurde danach
nicht erneut ausgeführt. Die Quelländerung der nativen Initializer-Prüfung von
20 auf 21 Schlüssel ist vorhanden; ihr nativer Lauf gehört zur folgenden CI.

Scratch erhält seine [vier roten Gegenproben und den grünen Elf-Test-Lauf](https://github.com/carstenartur/sandbox/blob/87a7d00d842877820523a9e622175b07b27fcba8/docs/results/scratch-source-projection-2026-12-10/verification.json)
mit den ursprünglichen Quellenidentitäten. Der mathematische Kern wurde durch
die vier zusätzlichen Quellkorrekturen nicht geändert.

## Reguläre Integration

Jeder abhängige Folge-PR erhält aktuelles `main` als Basis. Seine genannten
Voraussetzungen müssen dort bereits tatsächlich gemergt sein. Beim Übertragen
bleiben fremde Änderungen und alle strikten Compiler-Einträge erhalten;
anschließend gelten die Prüfungen für den neuen PR-Stand. So entstehen kleine,
reguläre Änderungen in der Reihenfolge Ranking → SDK-Pin → abhängige Familien,
mit Budget → Effekte → Scratch und Binärfeldpotenzen → berechneter Packung.
Im quadratischen Änderungssatz geht die enthaltene Metadatenkorrektur der
Quellfamilie voraus.

Die native UI-, Produkt-, Vorschau-, Apply-/Undo- und gegebenenfalls Redo-Prüfung
der jeweiligen Sandbox-Folgeänderung bleibt eine eigene CI-Aufgabe. Die
[Sandbox-Referenzzusammenstellung](https://github.com/carstenartur/sandbox/tree/03c0af2a9a0a7d088514900d782776581c875e59)
erhält zusätzliche Regressionen, ist aber durch die einzelnen Fokusläufe nicht
als vollständig ausgeführter Gesamt-Reaktor oder native UI qualifiziert.
Die Tabellen enthalten keine gemessenen Geschwindigkeitsversprechen; strukturelle
Kosten und explizite Aufruferverträge behalten ihre jeweiligen Grenzen.
