# Gemeinsamer Abbruch und explizite Verbraucherfähigkeiten

Diese Prüfung gehört zum Entwicklungsstand **0.5.6-SNAPSHOT**. Sie beschreibt
konstruierte Implementierungskontrollen, keine neue Benchmarkqualifikation.
Die beschriebenen neuen APIs gehören nicht zum veröffentlichten Release 0.5.5.

- Ausgangsstand: `4faea4f290b0d957e1b8fbeab8b09eb1dde7d996`.
- Geprüfte Implementierung: `0fcec43ebd5f51fe8953be41a535d9692a7361b3`.
- [Quellbundle](implementation.bundle), [Manifest](manifest.json),
  [vollständige Laufprotokolle](control-logs.tar.gz),
  [abschließender Python-Lauf](python-head-bound.log) mit
  [eingefrorenem Ausführungsstand](adapter-runtime.json.gz),
  [erste Verhaltensregressionen gegen den Ausgangsstand](baseline-regressions.patch)
  und [Abbruchkontrolle für aktive Messungen](ActiveCancellationControl.java).

Das inkrementelle Git-Bundle enthält den Implementierungscommit und benötigt
den genannten Ausgangscommit. Das Manifest enthält die SHA-256-Werte aller 27
geänderten Quell- und Testdateien sowie der erhaltenen Protokolle und Artefakte.
Damit bleibt der geprüfte Code auch vor einer Veröffentlichung des Feature-Branches
rekonstruierbar.

## Beobachtete Fehler und Korrekturen

Die beiden zuerst ergänzten Kernregressionen scheiterten gegen den Ausgangscode:
Eine bereits unterbrochene Suche ohne ausdrückliches Zeitlimit meldete
`COMPLETED`; außerdem begann ein Provider-Feedback, obwohl das gemeinsame
Fittingbudget bereits `TIME_LIMIT` festgestellt hatte. Der erste Lauf umfasst
acht Tests mit genau diesen zwei Fehlern und ohne ausgelassene Tests.

Eine weitere Kontrolle des noch unveränderten aktiven Messloops ergab
`observation_calls=1 spent=1 search_termination=CANCELLED`: Die Suche hatte den
Abbruch bereits erkannt, der äußere Loop kaufte trotzdem eine Messung. Nach der
Korrektur liefert derselbe Kontrollcode null Aufrufe, null Kosten und weiterhin
den sichtbaren Abbruch. Diese Kontrolle isoliert den alten Messloop mit dem
bereits korrigierten gemeinsamen Suchabbruch; sie ist kein historischer
Wettbewerbsfall.

| Grenze | Verhalten im korrigierten Code | Kontrolle |
| --- | --- | --- |
| Unbegrenzte Suche | Thread-Unterbrechung und ausdrückliches `cancel()` werden erkannt; der Interrupt bleibt gesetzt. | Geprüfter Mittelwert-Fallback, keine neuen Provider, `CANCELLED` auch ohne ausführliche Diagnostik. |
| Provider-Generierung und Feedback | Neue Überladungen erhalten dieselbe `EquationSearchDeadline`; nach einem erkannten Stopp beginnt kein optionales Feedback. | Deterministische Uhr, gemeinsame Objektidentität und Abbruch zwischen Fitting und Feedback. |
| Fertiger Provider-Kandidat | Der Kandidat bleibt erhalten und durchläuft weiterhin beide gewöhnlichen Holdouts. | Bei Ablauf unmittelbar vor Feedback: null Feedback-Aufrufe, identische Vorhersagebits und Holdoutwerte, sichtbares `TIME_LIMIT`, nativer Export verfügbar. |
| Konfigurierter HTTP-Provider | Die bestehende Requestgrenze und die restliche gemeinsame Suchzulage gelten gleichzeitig für den ganzen Response-Body. | Langsamer lokaler Body, ausdrücklicher Abbruch und Thread-Unterbrechung; kein Request oder Credential-Aufruf bei bereits abgelaufener Zulage. |
| Optionale Nacharbeit | Vereinfachungsvergleiche, Koeffizientenvergleiche und Messvorschläge prüfen den gemeinsamen Stopp; unfertige Vergleiche werden nicht als Ergebnisse veröffentlicht. | Kein zweiter Prädiktor startet, wenn der erste einen optionalen Vergleich abbricht. |
| Aktive Messungen | Dieselbe Zulage gilt über die initiale Suche, weitere Messgrenzen und alle Refits. | Keine neue Messung nach Abbruch; bereits bezahlte Messungen behalten Kosten und Beobachtung. |
| CLI und Python | Abbruch wird auch ohne konfiguriertes Zeitlimit ausgegeben und erhalten. | `SEARCH_TERMINATION=CANCELLED` ohne erfundenes `SEARCH_MILLIS`; keine stillschweigende erfolgreiche Vollsuche. |

`ScientificFormulaFit.Status.TIME_LIMIT` unterscheidet den Laufzeitabbruch von
einem Evaluationslimit oder numerischem Fehler. Ausführliche Suchdiagnostik ist
weiterhin optional; ihr Abschalten entfernt den Abbruchgrund nicht mehr.
Die CLI verwendet für alle Kreuzvalidierungsmodi denselben konfigurierten
Discovery-Einstieg. Die sechs Fold-Suchen und die finale Suche teilen
weiterhin eine Laufzeitzulage, ihre deterministischen Arbeitskontingente bleiben
pro Suche unverändert.

## Modell, Archiv, nativer Transport und Formelausgabe

`EquationModel.capabilities()` beschreibt vier unterschiedliche Fähigkeiten:

- `STRUCTURED_FORMULA`: die vom Modell angebotene typisierte Familienformel.
- `ARCHIVE_FORMULA`: ein ausführbarer skalarer Baum innerhalb der Grenzen der
  Archivsyntax; annotierte Signalmodelle, opaque direkte Auswerter und zu breite
  oder tiefe Bäume erhalten diese Fähigkeit nicht.
- `NATIVE_PROGRAM`: die Beschreibung der tatsächlich ausgeführten Vorhersage,
  einschließlich unterstützter Guards und Spezialoperationen.
- `ORDERED_EXPRESSION`: eine vollständige Projektion des nativen Programms in
  die geordnete gewöhnliche Formelsprache.

Die endgültigen Codecs prüfen weiterhin die tatsächlich angegebenen Spalten,
Metadaten und Dokumentgrenzen. Ein Anzeigenstring ist keine zusätzliche
Ausführungsautorität. Mit `--export-native true` gibt die CLI die Fähigkeiten
als `MODEL_CAPABILITIES` aus. Der Python-Adapter hält sie in
`model_capabilities_`; eine ältere Antwort ohne dieses Feld bleibt ausdrücklich
ohne diesen Fähigkeitsnachweis.

Guards werden nicht entfernt und nicht endliche Werte werden nicht ersetzt.
Die Tests unterscheiden reine Formeln, Simple-Constant-Wrapper, direkte opaque
Auswerter, native Guards und die unterschiedlichen Breiten- und Tiefengrenzen
von Archiv und nativem Transport. Bestehende native Rückspielkontrollen prüfen
auch signierte Null, Unter-/Überlauf, Unendlichkeiten und NaN-Klassen.

## Tatsächlichen Formelverbraucher getrennt prüfen

Eine kleine, unabhängig konstruierte Kontrolle reproduziert die Grenze einer
äußeren symbolischen Vereinfachung:

```text
exp(1000.0 - 1000.0*x_0)
```

Bei den Eingaben `1`, `1.5` und `2` ergibt die geordnete Auswertung
`1`, ungefähr `7.124576406741286e-218` und `0`. SymPy 1.14.0 schreibt den
Ausdruck als `1.97007111401705e+434*exp(-1000.0*x_0)`. Der anschließende
NumPy-Verbraucher liefert an allen drei Punkten NaN. Ein Vergleich allein
zwischen nativer und geordneter Ausgabe sieht diese drei Endlichkeitswechsel
nicht.

`audit_native_export` benennt deshalb den bisherigen Vergleichsauswerter als
`ordered_numpy` und den tatsächlichen Verbraucher zunächst als `NOT_CHECKED`.
Ein ausdrücklich benannter Callback kann den wirklichen Formelverbraucher
aufrufen:

```python
audit = estimator.audit_native_export(
    probe_inputs,
    consumer=actual_consumer,       # (submitted_formula, copied_inputs) -> predictions
    consumer_name="consumer-and-version",
)
```

Das Ergebnis unterscheidet `EVALUATED` und `EVALUATION_FAILED`. Es behält
Endlichkeitsmasken, nicht endliche Klassen, signierte Null und beobachtete
Abweichungen; Fehler erzeugen keinen Ersatzvektor. Der Callback erhält keine
Zielwerte. Sein Name ist eine vom Aufrufer gelieferte Identität, keine externe
Attestierung. Der SymPy-Kontrollverbraucher ersetzt weder die tatsächliche
ERBench-Autorenprüfung noch deren unveränderte Erfolgsschwellen.

## Ausgeführte Prüfungen und erhaltene Fehlversuche

| Lauf | Ergebnis |
| --- | --- |
| Erste Kernregressionen gegen den Ausgangscode | 8 Tests, 2 erwartete Verhaltensfehler, 0 Fehler beim Testaufbau, 0 ausgelassen. |
| Erster erfolgreicher Kernnachlauf | 34 Tests, alle bestanden. |
| Vollständiger fokussierter Nachlauf nach der Implementierung | 102 Java-Tests: 55 Kern-, 19 Discovery- und 28 SDK-/CLI-Tests; alle bestanden, keine ausgelassen. |
| Zusätzliche präzise TIME_LIMIT-Retentionskontrolle | Die ganze Deadline-Testklasse mit 13 Tests besteht; zwölf überschneiden sich mit dem vorherigen Lauf. Insgesamt wurden damit 103 unterschiedliche Java-Tests erfolgreich geprüft. |
| Vollständiger fokussierter Python-Nachlauf am endgültigen Code | 94 Tests, alle bestanden, keine ausgelassen. 20.626 Klassenpfad-, JVM- und Bridge-Dateihashes wurden davor eingefroren und danach unverändert bestätigt. |
| Frühere unterbrochene Maven-Läufe | Drei Prozesse endeten durch OS-Kill mit Exit 137 während Kompilierung oder Teststart. Die zugrunde liegende Ursache wurde nicht festgestellt; sie werden nicht als Solverergebnis gewertet. |
| Erster Python-Aufbau | 81 bestanden, 2 fehlgeschlagen und 11 Setupfehler durch den fehlenden installierten Modulalias `regelsuche_srbench_regressor`. Nach Herstellung beider vorgesehenen Bridge-Module bestand derselbe vollständige Testumfang. |

Die Rohprotokolle enthalten auch die früheren erfolgreichen Zwischenläufe.
Der frühere vollständige Python-Lauf war vor der letzten kleinen
Abbruchkorrektur im Kern ausgeführt worden. Der gesondert erhaltene abschließende
Lauf wiederholt deshalb alle 94 Tests gegen den endgültigen kompilierten Stand;
der frühere Lauf und sämtliche Aufbaufehler bleiben erhalten.
Die Zusammenfassung zählt unterschiedliche Tests und addiert Wiederholungen
nicht als zusätzliche Belege. Verwendet wurden Temurin 25.0.5.1+2, Maven 3.10.2,
Python 3.12, NumPy 2.3.5, SymPy 1.14.0, scikit-learn 1.8.0, pandas 2.2.3 und
pytest 9.2.0. Die letzten Java-Läufe begrenzten sowohl Maven als auch
Test-JVMs auf 512 MiB Heap und zwei aktive Prozessoren.

## Reproduktion

Der beobachtete lokale Implementierungscommit wird nicht durch einen späteren
Publikationscommit ersetzt. Ein Connector kann denselben Quellbaum unter einer
anderen Commit-ID veröffentlichen. Das Bundle erhält den hier geprüften Commit
unabhängig davon; die folgende Wiederherstellung setzt ein Git-Repository mit
dem öffentlichen Ausgangscommit voraus:

```bash
task_bundle="$PWD/docs/research/execution-contract-20261213/implementation.bundle"
git fetch origin 4faea4f290b0d957e1b8fbeab8b09eb1dde7d996
git bundle verify "$task_bundle"
git fetch "$task_bundle" HEAD:refs/regelsuche/execution-contract-20261213
task_checkout=$(mktemp -d)
git worktree add --detach "$task_checkout/source" refs/regelsuche/execution-contract-20261213
git -C "$task_checkout/source" rev-parse HEAD
```

Die letzte Zeile muss `0fcec43ebd5f51fe8953be41a535d9692a7361b3` liefern.
Das neue Worktree enthält den geprüften Code; dieser Befund verlangt keinen
funktionierenden GitHub-Commitlink für die lokale ID. Neue CI- oder
Publikationsprüfungen müssen ihren eigenen tatsächlichen Commit nennen.

Vom Repository-Stamm mit Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Reihe:

```bash
JAVA_TOOL_OPTIONS='-Xmx512m -XX:ActiveProcessorCount=2' MAVEN_OPTS=-Xmx512m \
mvn -B -pl regelsuche-discovery-sdk -am \
  -Dtest=EquationSearchDeadlineTest,EquationCandidatePipelineTest,EquationModelCapabilitiesTest,ScientificExpressionExportTest,ScientificFormulaFitTest,ModelValidationTest,ConfiguredFormulaProviderTest,ConfiguredEquationSearchTest,EquationDeadlineCliTest,EquationNativeExportTest,EquationFitCliTest,EquationFitProviderCliTest,RepeatedEquationValidationTest,ActiveEquationExperimentsTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Dieser Befehl umfasst im gespeicherten Commit alle 103 Tests. Um die beiden
ersten Fehler nachzuvollziehen, den gespeicherten `baseline-regressions.patch`
in einem gesonderten Checkout des Ausgangscommits anwenden und denselben
Maven-Aufruf auf `-pl regelsuche-math-algorithms` und
`-Dtest=EquationSearchDeadlineTest` begrenzen. Erwartet werden dort zwei
Assertion-Fehler, keine erfolgreiche Qualifikation.

Für die Python-Kontrollen müssen die oben genannten Pakete sowie beide
Bridge-Module im Python-Pfad liegen. Die folgenden Schritte verwenden genau
den vom erfolgreichen SDK-Test gemeldeten Klassenpfad:

```bash
task_runtime=$(mktemp -d)
cp scripts/erbench/equations.py "$task_runtime/regelsuche_srbench_equations.py"
cp research/srbench/experiment/methods/regelsuche/regressor.py "$task_runtime/regelsuche_srbench_regressor.py"
python - "$task_runtime/classpath.txt" <<'PY'
import pathlib, sys, xml.etree.ElementTree as ET
report = ET.parse('regelsuche-discovery-sdk/target/surefire-reports/TEST-de.regelsuche.sdk.discovery.cli.EquationDeadlineCliTest.xml')
value = next(p.attrib['value'] for p in report.getroot().find('properties')
             if p.attrib['name'] == 'java.class.path')
pathlib.Path(sys.argv[1]).write_text(value)
PY
export REGELSUCHE_CLASSPATH="$(cat "$task_runtime/classpath.txt")"
PYTEST_DISABLE_PLUGIN_AUTOLOAD=1 \
PYTHONPATH="$task_runtime:research/srbench/experiment:research/srbench" \
JAVA_TOOL_OPTIONS='-Xmx512m -XX:ActiveProcessorCount=2' \
python -m pytest -q research/srbench/test_regressor.py \
  research/srbench/test_provider_catalog.py research/srbench/test_native_export.py \
  research/srbench/test_search_deadline.py
```

## Grenzen und Folgerung

Dies ist weiterhin eine kooperative Ausführungsgrenze. Ein bereits laufender
Familienfit, ein beliebiger nicht kooperierender Callback, Datenvorbereitung
und die verpflichtende Holdoutprüfung abgeschlossener Kandidaten können sie
überschreiten. Die Formelverbraucherprüfung besitzt ebenfalls keinen eigenen
Prozesswächter. Ein externes hartes Prozesslimit und eine Reserve für Abschluss,
Transport und Export bleiben erforderlich. Ein abgebrochener optionaler
Vereinfachungsvergleich kann einen anderen bereits validierten Kandidaten
belassen als ein vollständiger Lauf.

Der unveränderte Standard ist weiterhin `joint` mit `parsimonious`; es wurde
kein Standardzeitlimit eingeführt. Keine mathematische Familie, kein
Fehlermaß, keine Schwelle, kein Holdoutsplit und kein Fehlernenner wurden zur
Verbesserung eines Ergebnisses verändert. Kein historischer ERBench-Fall wurde
neu ausgeführt oder gewertet, und die vorbereitete Deadline-Anschlussstudie
wurde nicht fortgesetzt. Allgemeine Laufzeitverbesserung, zusätzliche
Wettbewerbserfolge und eine Vollqualifikation des aktuellen Heads folgen aus
diesen Kontrollen nicht. **`NOT_QUALIFIED` bleibt bestehen.**
