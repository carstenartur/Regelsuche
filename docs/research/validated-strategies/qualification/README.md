# Qualifikation des übernommenen Quellstands

Quellstand: `06d2e85387b64d3931f26bfa404f732ba954d0fa`. Die 58 gezielten
Produktionsprüfungen und 32 Forschungsprüfungen bestanden unter Java 25 und
Maven; ihre vollständigen Logs stehen im [Kalkülarchiv](../calculus-results/README.md).
Die folgenden beiden unabhängigen Nachweise ergänzen diese Tests.

## Tatsächliche Maven-Produktartefakte

Der gewöhnliche Maven-Pfad

```bash
mvn -B '-P!product-reactor' -pl regelsuche-discovery-sdk -am -DskipTests package
```

bestand für alle zwölf Reaktorpositionen. Die bereits ausgeführten Tests
wurden für diese reine Paketprüfung übersprungen. Der erste Offlineversuch
fand das noch nicht gecachte, bereits deklarierte `maven-jar-plugin:3.5.1`
nicht; ein Online-Lauf lud die unveränderten Abhängigkeiten über Central.

Alle **11 erzeugten Produkt-JARs mit 4.504 Klassen** wurden geprüft. Ihre
Klassen stimmen mit den normalen `target/classes` überein:

| Bestandteil | Produkt-JAR | Forschungs-Testausgabe |
| --- | --- | --- |
| `ScientificAntiderivatives` | Mathematikkern | Produktionsabhängigkeit |
| `LogIntegralEquationCandidates` | Mathematikkern | Produktionsabhängigkeit |
| `DerivativeEquationCandidates` | In allen JARs abwesend | vorhanden |
| `LocalPolynomialDerivatives` | In allen JARs abwesend | vorhanden |
| `ScalarIntegralSearch` | In allen JARs abwesend | vorhanden |
| `ScalarWeakBalance` | In allen JARs abwesend | vorhanden |

[JAR-Nachweis](maven-production-artifacts.json) ·
[Gesamtreceipt](qualification-receipt.json)

## Unveränderter nativer Methoden-Hotspotcheck

Die 37 Originalquellen des Extractors v0.1.10, Commit
`b409bed957c31d63ce7b6ef37205890f0f0ebd9a`, wurden gegen die dokumentierten
Git-Blobs und SHA-256-Werte geprüft. Alle 19 ursprünglichen JDT-/Runtime-
Abhängigkeiten stimmen ebenfalls mit ihrer Provenienz überein. Ein kleiner
Scratch-Einstiegspunkt ruft die ursprüngliche Implementierung auf; er
ersetzt keine Metrik, Rangfolge oder Schwelle. Der Projekt-Reporter und
`config/quality/complexity-hotspots.json` blieben unverändert.

| Ergebnis | Wert |
| --- | ---: |
| Vom Originalscanner ausgewählte Java-Quellen | 4.544 |
| Gemessene Methoden | 35.093 |
| Maximale kognitive / zyklomatische Komplexität | 64 / 33 |
| Hotspots | 17 |
| Verletzungen / aktive Ausnahmen | 0 / 0 |
| Reporter-Exitcode | 0 |
| Entscheidung | PASSED |

[Hotspotbericht](hotspot-report/complexity-hotspot-report.md) ·
[Quellenabdeckung](source-coverage.json) ·
[Unveränderte Richtlinien](repository-policy-verification.json)

Die vorhandene Scannerregel `path.contains("/build/")` schließt 72
getrackte Buildvertragstests aus. Alle ausgelassenen Pfade sind dokumentiert;
es wurde kein neuer Ausschluss eingeführt. Der Nachweis betrifft diesen
nativen Methodencheck und die Artefaktgrenze. Er behauptet keinen vollständigen
AI-Knowledge-Lifecycle und keinen erfolgreichen gehosteten CI-Lauf.

## Vollständige Belege wiederherstellen

```bash
python3 docs/research/validated-strategies/qualification/restore_raw.py \
  /tmp/regelsuche-qualification
```

Der neue Zielordner erhält 28 verlustlos archivierte Dateien: sämtliche Logs,
ursprüngliche Receipts, alle 4.544 Quellprüfsummen, beide JAR-Klasseninventare,
Originalquellen-/Dependency-Verifikation und die verwendeten Scratch-Helfer.
[Manifest](raw-manifest.json) und Restaurierung prüfen alle Größen und
SHA-256-Werte. Die eigentlichen JARs und heruntergeladenen Abhängigkeiten
sind nicht im Archiv; die reguläre Maven-Paketierung erzeugt die Produkte.

Die archivierten Scratch-Kommandos enthalten die damaligen lokalen Pfade
und sind Ausführungsbelege. Ihre Wiederverwendung auf einer anderen Maschine
setzt entsprechende Pfade und die dort genannten, gepinnten Quellen und
Abhängigkeiten voraus. Die Java-Helfer liegen als Evidenz im Archiv, sodass
sie den Produktions- oder Forschungsquellraum nicht erweitern.
