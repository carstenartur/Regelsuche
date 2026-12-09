# Wissenschaftliche Gleichungen aus Messdaten

Das Discovery-SDK bietet mit `RegelsucheDiscovery.discoverEquations(x, y)` einen Einstieg für Java 25. Ein Forschungsprojekt übergibt Messreihen und erhält ausführbare Formeln, getrennte Validierungsfehler und gegebenenfalls einen Vorschlag für eine weitere Messung. Die mathematische Implementierung liegt im Modul `regelsuche-math-algorithms`. Der bestehende Lernpfad delegiert seine neun skalaren Vorlagen an dieselbe Implementierung und ordnet die stützenden Beobachtungen wieder den ursprünglichen Transformationspfaden zu. [Java-Beispiel](../java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen)

## Daten und Modellwahl

- Die Zeile `x[i]` enthält die numerischen Eingangsgrößen zur Zielgröße `y[i]`. Mindestens acht endliche Beobachtungen gleicher Breite sind erforderlich. Die ausgegebenen Variablen heißen in Spaltenreihenfolge `x0`, `x1` usw.
- Bei mehr als 1.024 Zeilen zieht der mathematische Kern eine deterministische Stichprobe. Die Suche erzeugt ihre Formeln und passt Koeffizienten und Exponenten ausschließlich im Anpassungsteil an. Standardmäßig sind ein Achtel der Zeilen mit den extremsten marginalen Rängen für die Randvalidierung reserviert. Ein weiteres Achtel der Zeilen dient der inneren Validierung. Bei gleichwertigen Rängen ergibt sich die Auswahl aus der Reihenfolge der Zeilen. Die Größen der drei Teilmengen stehen im Ergebnis.
- Der optionale Vektor `long[] seriesIds` hält ganze Messreihen in jeweils derselben Teilmenge. Negative und nicht fortlaufende IDs sind erlaubt. Mindestens drei unterscheidbare Serien sind erforderlich. Unterschiedlich große Serien können die Anteile der Teilmengen verändern.
- Jede Formel wird auf beiden Validierungsmengen als Vorhersagefunktion ausgeführt. Eine undefinierte Vorhersage schließt sie aus der Rangliste aus. Für die Rangfolge zählt das größere der beiden normierten Fehlerquadrate. Der Komplexitätszuschlag beträgt ein Prozent pro gezählter Operation bzw. Komplexitätseinheit. Eine numerische Untergrenze von 1e−15 verhindert, dass Rundungsunterschiede unterhalb dieser Skala die Wahl zwischen einfachen und komplexen Formeln entscheiden. Auf konstanten Teilmengen dient die Streuung aller Trainingsziele als Referenz, bei durchgehend konstantem Ziel dessen numerische Skala.
- Der Potenzansatz schätzt die Exponenten in `c * Π xᵢ^pᵢ` aus logarithmierten Beträgen mit pivotierter Kleinste-Quadrate-Anpassung. Das Vorzeichen und der Vorfaktor werden danach auf der ursprünglichen Zielskala bestimmt. Nahe kleine Bruchzahlen sind als Exponenten möglich. Die Suche prüft auch einzelne Summen, Differenzen und Quadratsummen als Basis einer Potenz. Damit werden Quotienten und Wurzeln zusammengesetzter Ausdrücke darstellbar. Die explizite Grammatik versucht höchstens 128 Konfigurationen und begrenzt die Beträge der Exponenten auf 20.
- Für einen frei geschätzten Ursprung in einem Potenzfaktor wird eine zusätzliche Suche auf der Skala des beobachteten Wertebereichs durchgeführt. Sie verwendet für die Vorauswahl höchstens 96 Anpassungszeilen und acht Eingangsgrößen, verfeinert den Ursprung kontinuierlich und passt den Kandidaten auf den gesamten Anpassungszeilen erneut an. Diese Suche kann lokale Minima übersehen.
- Der skalare Pfad bietet zusätzlich über sämtliche Anpassungszeilen geschätzte Polynome bis Grad drei. Das ermöglicht bei gekoppelten Größen mehrere plausible Erklärungen. Alle Hypothesen lassen sich über `result.ranked()` mit ihren unabhängigen Validierungswerten untersuchen.

Mit `best()` erhält man den Sieger der beschriebenen Auswahl. Zusätzlich prüft `parsimonious()`, ob eine einfachere Formel auf denselben zurückgehaltenen Punkten praktisch gleich gut abschneidet. Die mittlere Differenz der quadrierten Vorhersagefehler muss innerhalb eines geschätzten Standardfehlers der gepaarten Differenzen liegen, getrennt für jede der beiden Teilmengen. Zusätzlich darf dieser mittlere Mehrfehler in keiner der beiden Gruppen den mittleren quadratischen Fehler des ursprünglichen Erstplatzierten überschreiten. Dabei gelten dieselben Rundungstoleranzen wie beim gepaarten Vergleich. Dadurch kann eine einzelne sehr große Abweichung die Vereinfachung nicht allein rechtfertigen. [Herleitung und Messwerte](parsimonious-selection/README.md)

Unter den zulässigen Alternativen werden eine geringere Strukturkomplexität und dann weniger kontinuierlich angepasste Parameter bevorzugt. Das ist bei korrelierten Messungen eine Auswahlheuristik. Die zurückgegebenen Formeln und Fehler bleiben einzeln prüfbar.

## Ein Experiment vorschlagen

`result.measurement()` vergleicht die beste Formel mit Alternativen, deren beide Validierungsfehler innerhalb der vorgegebenen Schwellen liegen. Dazu kombiniert die Suche beobachtete Quantile einzelner Eingangsgrößen mit Koordinaten bereits gemessener Punkte. Für eine kontinuierliche Einzelgröße kann sie zwischen zwei Werten interpolieren. Sie vergleicht den Unterschied der Prognosen mit der Zielstreuung und dem geschätzten Validierungsfehler. Bereits vorliegende Koordinaten werden anhand aller übergebenen Trainingszeilen ausgeschlossen. Der Vorschlag enthält die Koordinaten, die zwei Formeln und ihre numerischen Vorhersagen.

Damit kann ein Anwender eine behauptete Abhängigkeit gezielt testen. Die Versuchsanordnung bestimmt, ob die vorgeschlagene Kombination praktisch herstellbar ist. Zusätzliche physikalische Nebenbedingungen oder Einheiten werden derzeit vom Anwender geprüft. Ein fehlender Vorschlag bedeutet, dass die begrenzte Suche keinen geeigneten Unterschied gefunden hat. Jedes Ergebnis ist eine empirische Hypothese.

## Benchmarkprotokoll

Die ICML-Veröffentlichung von Shojaee et al. nennt 239 Aufgaben, darunter 43 synthetische Oszillatoren. Der hier verwendete veröffentlichte Datenstand enthält 240 Aufgaben mit 44 Oszillatoren. Der öffentliche Parquet-Export ist auf Revision `f4101e201952bb35cab8332b6dcf337b6df02aa8` fixiert. Der Import prüft die sechs Dateihashes und die Gesamtliste der Aufgaben. Er liest Identifikatoren und Zahlenmatrizen. Referenzgleichungen, Variablennamen und wissenschaftliche Beschreibungen gelangen nicht in die Java-Suche. [ICML-Proceedings](https://proceedings.mlr.press/v267/shojaee25a.html) · [Datenrevision](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8)

Pro Aufgabe verwendet der Vergleich die ersten 1.024 Indizes einer NumPy-Permutation der veröffentlichten Trainingsdaten mit Seed 41871. Das sind dieselben Messpunkte wie im vorherigen Prototypversuch. Der Java-Kern teilt diese Punkte selbst in Anpassungs- und Validierungsmengen. Gemessen wird anschließend auf allen 2.103.143 ID-Testpunkten von Transform und den jeweils 500 ID- und 500 OOD-Punkten der einzelnen Synth-Aufgaben. Eine Aufgabe besteht einen Testbereich, wenn jede einzelne Vorhersage einen relativen Fehler von höchstens zehn Prozent hat. Bei Zielwert null ist eine exakt vorhergesagte Null erforderlich. Ein nichtendlicher Wert lässt die Aufgabe durchfallen. Der normierte quadratische Fehler (NMSE) ist im Test die Fehlerquadratsumme geteilt durch die Quadratsumme um den Mittelwert der Testziele.

## Ergebnisse des ersten Versuchs

Der [Folgeversuch mit additiven und rationalen Gleichungen](sparse-equation-discovery.md) vergleicht diesen Stand mit der erweiterten Suche auf denselben vier Trainingsziehungen.

| Auswahl im Java-Kern | Transform ID / 111 | Synth ID / 129 | Synth OOD / 129 | Synth beide / 129 |
|---|---:|---:|---:|---:|
| Einzelgrößen einschließlich der Polynom-Anpassungen | 0 | 17 | 48 | 15 |
| Einzelgrößen und einfache Potenzprodukte | 27 | 18 | 48 | 16 |
| Zusätzlich zusammengesetzte Faktoren mit festen Rechenoperationen | 39 | 18 | 48 | 16 |
| Gesamte Suche einschließlich frei geschätzter Verschiebung | **41** | **18** | **49** | **16** |
| Sparsame Alternative auf demselben Kandidatenbestand | 41 | 18 | 49 | 16 |
| Auswahl nur anhand des inneren Fehlers im zulässigen Kandidatenbestand | 41 | 18 | 51 | 16 |

Der frühere separate Versuch mit den ursprünglichen neun Java-Vorlagen, separater Auswahl je Merkmal und einer zufälligen inneren Validierungsmenge kam auf 0, 16, 48 und 15 Treffer. In einem Python-Prototyp kamen einfache Potenzprodukte auf 27 Transform-Aufgaben, eine zusätzliche quadratische Suche insgesamt auf 28. Die ersten beiden Zeilen der Tabelle vergleichen Formen **innerhalb des heute integrierten Suchpfads**, mit identischen Anpassungszeilen und identischer Validierung.

Die weiteren Ziehungen der Trainingspunkte mit Seeds 121, 2025 und 777 ergaben beim gewöhnlichen Java-Sieger 43, 43 und 42 Transform-Treffer, auf beiden Synth-Testbereichen 18, 18 und 16. Die Testdaten sind bei allen Wiederholungen identisch. Im Hauptlauf erfüllten bei den 44 synthetischen Oszillatoren null Aufgaben die maximale 10-%-Abweichung. Die Randvalidierung verbessert die gemeinsame Trefferzahl im Hauptlauf gegenüber der Auswahl anhand der inneren Fehler nicht. Die Spalte OOD der numerischen Ergebnisse kann durch andere Teilfälle als die Spalte ID zustande kommen.

[Einzelwerte aller 240 Aufgaben](scientific-equation-discovery/results.tsv) · [Vergleich über vier Trainingsziehungen](scientific-equation-discovery/seeds.tsv) · [Automatische Messvorschläge](scientific-equation-discovery/measurements.tsv)

## Algebraische Nachprüfung

Im Hauptlauf wurden alle numerisch erfolgreichen Transform-Formeln der vier folgenden Auswahlen mit der veröffentlichten Referenz verglichen. Ein Treffer erfordert, dass sich der Quotient Referenz/Vorhersage unter den beobachteten Vorzeichenannahmen zu einem endlichen, von null verschiedenen konstanten Faktor vereinfacht. Dezimalzahlen im ausgegebenen Ausdruck werden dafür als exakte rationale Zahlen gelesen. Ein Zeitlimit von 20 Sekunden je Aufgabe bzw. eine ausbleibende Vereinfachung lässt einen Fall offen. Die Zahlen sind Untergrenzen für diesen Nachweis. Die ICML-Veröffentlichung verwendet einen anderen strukturellen Bewerter mit frei behandelten Modellparametern.

| Auswahl | Numerisch erfolgreich | Struktur bis auf Vorfaktor bestätigt | Verschiedene Ausgangsgleichungen unter den Bestätigungen |
|---|---:|---:|---:|
| Einzelgrößen und einfache Potenzprodukte | 27 | 23 | 16 |
| Zusätzlich zusammengesetzte Faktoren mit festen Rechenoperationen | 39 | 26 | 21 |
| Vollständige Suche, regulärer Sieger | 41 | 21 | 18 |
| Vollständige Suche, sparsame Auswahl | 41 | 25 | 20 |

Die frei geschätzte Verschiebung in `II.37.1_0_0` beträgt zum Beispiel 1,0000000918. Die Referenz enthält an dieser Stelle exakt 1. Der kleine Unterschied innerhalb des Nenners lässt sich durch einen globalen Faktor formal nicht ausgleichen. Für die sparsame Auswahl wurde nach Sichtung dieses allgemeinen Problems im ersten Lauf ein gepaarter Vergleich ergänzt. Seine Tests verwenden unabhängig generierte Daten, unter anderem mit einer tatsächlich nötigen nichtganzzahligen Verschiebung. Die erneute Auswertung auf dem bekannten Benchmark ist explorativ. [Geprüfte Formeln und Vorzeichenannahmen](scientific-equation-discovery/transform-structure.tsv)

## Zwei Einzelaufgaben

Bei `I.24.6_0_0` fand der Java-Kern aus vier anonymen Spalten den Ausdruck
`3.9999999374926207*x0*x3**(-2)*(x1**2+x2**2)**(-1)`.
Nach Zuordnung der Variablennamen entspricht das der Referenz für die Masse eines schwingenden Systems,
`4 E / (x² (ω² + ω₀²))`, bis auf einen konstanten Vorfaktor.
Die 20.000 Testpunkte ergeben einen NMSE von rund 1,12 × 10⁻¹⁴.
Die Summe von zwei Quadraten im Nenner entsteht aus der allgemeinen Suche über Eingangsgrößen.

Bei `Matsci18` sagen zwei einvariable kubische Modelle die beobachteten Spannungen gut voraus.
Die Temperatur ist in den bereitgestellten Messreihen nahezu vollständig durch die Dehnung bestimmt.
Der standardmäßige Java-Aufruf auf den 1.024 vorbereiteten Trainingspunkten schlägt selbst die Kombination
ε = 0,16359272599220276 und T = 505,1864318847656 vor. Die ausgewählte Formel in ε ergibt 163,4567.
Die alternativ gefundene Formel in T ergibt 77.328,4179.
Beide verwendeten Koordinaten stammen aus dem beobachteten Wertebereich.
Nach dem Einfrieren der Formeln und des Vorschlags ergibt die veröffentlichte Referenz am vorgeschlagenen Punkt
27.241,7150. Damit würde diese einzelne Beobachtung beide Erklärungen in Frage stellen.
Es handelt sich um eine Rechnung mit der synthetischen Referenz und ihren Benchmark-Einheiten.

## Reproduktion

Die üblichen Maven-Tests kommen ohne Benchmarkdownload aus. Für den vollständigen Vergleich werden die sechs
Parquet-Dateien der oben angegebenen Revision und Python ab 3.11 mit NumPy und PyArrow benötigt.
Der optionale symbolische Vergleich benötigt zusätzlich SymPy und einen POSIX-Rechner.
Zur Vorbereitung können die öffentlichen Dateien beispielsweise mit dem Hugging-Face-CLI geladen werden.
Alle folgenden Befehle werden im Wurzelverzeichnis des Projekts ausgeführt.

```bash
hf download pkuHaowei/llm-srbench --repo-type dataset \
  --revision f4101e201952bb35cab8332b6dcf337b6df02aa8 \
  --include '*.parquet' --local-dir target/llm-srbench-source
python scripts/prepare-scientific-equation-benchmark.py \
  --data-dir target/llm-srbench-source --out target/llm-srbench-data
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificEquationBenchmarkTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificEquationData="$PWD/target/llm-srbench-data" \
  -DscientificEquationOutput="$PWD/target/llm-srbench-results"
python scripts/audit-scientific-equation-benchmark.py \
  --data-dir target/llm-srbench-source --models target/llm-srbench-results/models.tsv \
  --scores target/llm-srbench-results/scores.tsv --variant full --seconds 20 \
  --output target/llm-srbench-results/symbolic.tsv
```

Der Java-Lauf schreibt zuerst alle 240 Modellentscheidungen. Erst danach liest er die Testdateien. Er erzeugt
`models.tsv`, `scores.tsv`, `proposals.tsv` und die einzelnen Vorhersagen des standardmäßig ausgewählten Modells
in `predictions.tsv.gz`. Für weitere Trainingsziehungen kann man die Datenaufbereitung mit
`--seed` und einem eigenen Ausgabeverzeichnis wiederholen.
