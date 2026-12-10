# Rekursive Formelsuche und gemeinsame Parameteranpassung

Stand: 2026-12-10. Diese Seite beschreibt den optionalen mathematischen
Baustein, seine Informationsgrenze und den zugehörigen Vergleich.

## Vertrag und Umsetzung

`EquationCandidateProvider` liefert typisierte `ScientificFormula`-Bäume.
Der unveränderliche `EquationCandidateContext` enthält ausschließlich
Anpassungszeilen, deren Zielwerte, portable Anfangsformeln aus Anpassungsdaten
und ein explizites Budget. Konstruktor und Arrayzugriffe kopieren die Daten.
Die vorgeschlagenen Formeln werden durch denselben `ScientificFormulaFit`
angepasst und durch die beiden bisherigen Holdouts geprüft. Es gibt keinen
neuen Zugriff auf externe Prüfwerte und keine Änderung der Standardprofile.

`RecursiveFormulaSearch` beginnt mit den Anfangsformeln und den Eingabespalten.
Es kann an jeder Knotenposition einen Ausdruck erweitern, einen Operator
ändern, einen Teilbaum beschneiden oder einen Teilbaum eines anderen
Überlebenden einsetzen. Spätere Generationen arbeiten auch an den neu
erzeugten Strukturen. Die begrenzte Auswahl behält niedrige Anpassungsfehler
und verschiedene Operator-, Eingabe- und Größenklassen. Es handelt sich nicht
um eine weitere Liste von fest ausgeschriebenen Zielgleichungen.

Der gemeinsame Anpasser zerlegt äußere Summen in lineare Basisfunktionen.
Er schätzt deren Gewicht und den Offset mit der vorhandenen pivotierten
QR-Regression. Die übrigen Literalvorkommen werden gemeinsam mit gedämpften
Gauss-Newton-Schritten angepasst; bei jedem Versuch werden die äußeren
Koeffizienten erneut geschätzt. Ganze konstante Potenzexponenten bleiben
diskrete Strukturentscheidungen. Gleiche Literalwerte an verschiedenen
Positionen bedeuten unabhängige Parameter. Der ausgegebene Formelbaum wird
in den ursprünglichen Zieleinheiten auf allen Anpassungszeilen nachgerechnet.

## Öffentlicher Aufruf

```java
var budget = EquationCandidateBudget.standard();
var options = EquationSearchOptions.standard().withRecursiveFormulaSearch(budget);
var result = RegelsucheDiscovery.discoverEquationsWithOptions(measurements, targets, options);
```

Für eigene Vorschlagsverfahren gibt es den bestehenden Aufrufstil mit zwei
zusätzlichen Argumenten:

```java
var result = RegelsucheDiscovery.discoverEquationsWithOptions(
    measurements, targets, EquationSearchOptions.standard(), List.of(provider), budget);
```

Eine weitere Überladung nimmt vor den Optionen die bisherigen `seriesIds`
entgegen. Sind zugleich eigene Anbieter und die rekursive Option aktiv,
begrenzt das explizite Anbieterbudget sämtliche neue Kernarbeit gemeinsam.
Es ersetzt dann das Budget der Option. Eigener Callback-Code muss das Budget
kooperativ beachten; das Java-Interface ist keine Prozessisolation.

## Arbeitsgrenzen und Diagnose

Das Budget begrenzt Vorschlagsversuche, Knoten, Tiefe, Parameter,
numerische Schritte, Archivgröße, Generationen und die Anzahl ausgeführter
Formelbaumknoten über Anpassungszeilen. Auch numerische Ableitungen und die
abschließende Nachrechnung verbrauchen dieses gemeinsame Auswertungsbudget.
QR-Arbeit wird durch Zeilen-, Parameter- und Iterationsgrenzen begrenzt, aber
nicht als Formelbaumknoten gezählt. Null Vorschläge oder Null Auswertungen
deaktivieren zusätzliche Arbeit; Null Iterationen erlauben weiterhin den
äußeren affinen Fit.

Das alte Standardportfolio hat seine bisherigen Grenzen. Das neue Budget
beschränkt die zusätzliche Pipeline, nicht rückwirkend die alte Suche.
Ein Zeitlimit wird nicht behauptet. Unterbrechungen bleiben erhalten.
Die Diagnose trennt Vorschläge, Anpassungsstarts, angenommene Fits,
Baumauswertungen, nichtendliche Definitionsbereiche und weitere Ablehnungen.
Die endgültige Validierung kann einen zuvor endlichen Fit nochmals verwerfen.

## Prüfung und gepaarter Vergleich

Siebzehn neue Mathematiktests prüfen gemeinsame innere Konstanten,
mehrere äußere Koeffizienten, diskrete Exponenten, nichtendliche Werte,
deterministische Erschöpfung, rekursive Generationen ab bloßen Eingabespalten,
eine Änderung tief in einer Formel mit drei Eingaben und die Unveränderlichkeit
des Anbieterkontexts. Änderungen ausschließlich an Holdout-Zielwerten lassen
Anbieterdaten, Anfangsformeln und Anpassungsarbeit unverändert. Drei Anbieter
teilen nachweislich einen Auswertungszähler. Alte Optionskonstruktoren und die
vorherige Rangliste bei deaktivierter Erweiterung bleiben verfügbar.

Zwei weitere SDK-Tests prüfen den öffentlichen Anbieterpfad und die bestehende
Optionsschnittstelle. Die abschließende lokale Maven-Qualifikation besteht
35 Tests: 32 im Mathematikmodul, zwei SDK-Integrationstests und den vollständigen
gepaarten Versuch. Darin enthalten sind bestehende Prüfungen für Diagnose,
einfache Konstanten und die beiden exakten Polynomfamilien. Die betroffenen
Produktions- und Testquellen bestehen die strengen Compilerläufe.

Der [vorab festgelegte gepaarte Versuch](PROTOCOL.md) verwendet den eingefrorenen
Commit `d4be8ae4c` und dieselben Arbeitsobergrenzen auf zwölf Signalziehungen,
drei affinen Kontrollen und drei unabhängigen Rauschkontrollen. Sämtliche
[36 Einzelzeilen mit Formeln, Fehlern und Kosten](results.tsv) sind erhalten.
Ein späterer Lauf nach der reinen Aufteilung in Hilfsmethoden reproduziert
alle 36 Zeilen in jeder Spalte außer der gemessenen Wandzeit exakt.

Die unabhängige Codeprüfung fand anschließend zwei Vertragsfehler, die dieses
Panel nicht traf: gleiche additive Teilbäume mit freien Literalvorkommen wurden
zu früh zusammengefasst, und ein sehr tiefer Rekombinationsbaum konnte vor der
Budgetprüfung eine Decoder-Ausnahme auslösen. Jetzt bleiben identische
parametrisierte Terme unabhängig; nur nachweislich parameterfreie Wiederholungen
werden zusammengefasst. Knoten und Tiefe werden vor der Rekonstruktion geprüft.
Drei neue Regressionstests sichern Parameteranzahl, erhaltene Struktur und den
konkreten tiefen Rekombinationsfall. Der vollständige Lauf nach beiden
Korrekturen besteht 35 Tests und reproduziert weiterhin alle 36 Panelzeilen in
jeder Spalte außer der Wandzeit. Ein Gewinn aus symmetrischen Parameterstartwerten
wird daraus nicht abgeleitet.

| Familie | Treffer einmalig | Treffer rekursiv | Median externes NMSE einmalig | Median externes NMSE rekursiv |
| --- | ---: | ---: | ---: | ---: |
| 0: Exponentialfunktion einer Sinus-/Linearkombination | 0/3 | 0/3 | 0,004187 | 0,00006053 |
| 1: Tangens hyperbolicus einer gemischten Summe | 3/3 | 0/3 | 1,84 × 10⁻³¹ | 0,03357 |
| 2: Kosinus eines verschobenen Logarithmus | 0/3 | 0/3 | 0,05036 | 0,05036 |
| 3: Reziproke trigonometrische Kombination | 3/3 | 3/3 | 0 | 0 |
| Affine Kontrolle | 3/3 | 3/3 | 8,97 × 10⁻³² | 2,35 × 10⁻³¹ |
| Unabhängiges Rauschen | 0/3 | 0/3 | 1,00047 | 1,00047 |

Der primäre Signalwert fällt damit von **6/12 auf 3/12**. Auch die nachträgliche
Kandidatenabdeckung fällt von 6/12 auf 3/12. Die rekursive Variante verbessert
den stetigen Fehler aller drei Ziehungen der Familie 0, erreicht dort aber
keine vollständige Wiedergewinnung nach dem vorab gesetzten Grenzwert 1e-8.
Sie verliert die drei Wiedergewinnungen der Familie 1. Die gemeinsamen
Signal-Treffer der Familie 3 stammen aus der unveränderten Familie
`separable_product`. Die affinen Kontrollen bleiben vollständig richtig;
die Rauschkontrolle zeigt keine erfolgreiche externe Wiedergewinnung. Das
ist keine automatische Enthaltung von der Ausgabe eines Modells.

| Gesamtarbeit über 18 Aufrufe | Einmalig | Rekursiv |
| --- | ---: | ---: |
| Vorschlagsversuche | 5.680 | 8.158 |
| Anpassungsstarts | 5.680 | 8.007 |
| Ausgewertete Formelbaumknoten | 313.956.607 | 351.958.804 |
| Aufrufe mit Auswertungserschöpfung | 6 | 16 |
| Aufrufe mit Kandidatenerschöpfung | 0 | 2 |
| Gemessene SDK-Wandzeit, Summe | 3.147,527 ms | 3.007,204 ms |

Die Decken sind gleich, der tatsächliche Verbrauch ist verschieden. Die
beobachteten Zeiten wurden unter Java 25 und Maven 3.9.16 auf einem geteilten
Linux-Rechner gemessen. Unterschiedliche Operationen und QR-Arbeit kosten
unterschiedlich viel Zeit; die Summen sind keine allgemeine Geschwindigkeitsaussage.
Das Ergebnis rechtfertigt keinen Standardwechsel. Weitere Suchsteuerung
braucht neue unabhängige Aufgaben; dieses Panel wurde nicht nachträglich
zur Optimierung der Suchreihenfolge verwendet.

## Grenzen

Eine lokale Parameteranpassung kann an einem schlechten Start oder einem
singulären Problem scheitern. Ein anfänglich undefinierter Definitionsbereich
wird nicht durch eine zielgeleitete Domänenreparatur ersetzt. Die Suche ist
endlich und kann trotz vieler Versuche die benötigte Struktur verfehlen.
Fitting- und Holdout-Übereinstimmung sind empirische Evidenz; sie sind weder
ein Beweis einer Formelidentität noch eine Garantie auf einem kontinuierlichen
externen Definitionsbereich. Der portable Vertrag unterstützt höchstens acht
Eingaben und 1.024 Anpassungszeilen.

Die erfolgreiche Prüfung ab bloßen Eingabespalten betrifft `exp(sin(x))`.
Die Prüfung einer tiefen Änderung mit drei Eingaben startet mit einem
explizit gegebenen, noch unvollständigen Teilbaum. Diese Fähigkeitsprüfungen
belegen keine zuverlässige Entdeckung beliebiger dreidimensionaler Formeln.
Ein offizieller öffentlicher Wettbewerbsvergleich und ein externer
Sprachmodelllauf wurden nicht ausgeführt.

## Reproduktion

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificFormulaFitTest,RecursiveFormulaSearchTest,EquationCandidatePipelineTest,RecursiveFormulaDiscoveryTest,EquationSearchDiagnosticsIntegrationTest,SearchDiagnosticsTest,ExactObservedPolynomialTest,ExactMultivariateSearchTest,SimpleConstantSearchTest,RecursiveFormulaStudyTest \
  -Drecursive.study=true test
```

Die Module kompilieren die betroffenen Produktionsklassen und Tests zusätzlich
mit `-Xlint:all -Werror`. Das getrennte [Protokoll](PROTOCOL.md) enthält den
Befehl für den vollständigen gepaarten Vergleich.


## Fitting-only feedback and release integration

The common provider contract also has a default `observe(EquationCandidateFeedback)` hook. It receives only a consumed proposal and the shared fitter's result before that proposal is validated. Existing providers require no implementation change. Observer exceptions add a sanitized provider-failure diagnostic and do not replace a valid mathematical fit. The callback remains caller-owned cooperative code.

The common pipeline is split into bounded seed preparation, provider dispatch, proposal fitting and final collection. This keeps the standalone recursive change below the existing complexity gate while preserving the shared budget. Its holdout-perturbation regression now compares both the provider's input context and its fitting feedback. The standalone branch includes current main's managed-Maven-cache and transport fixes; the local Java 25/offline Maven SDK qualification remains green.
