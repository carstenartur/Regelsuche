# Verbleibende 33 Extremfälle: Ursachenprüfung ohne neue Fits

## Ergebnis und Reichweite

Diese nachgelagerte Diagnose erfasst **alle 33** Zeilen mit `arm=underflow-stable`,
`stratum=development` und `extreme=1` der abgeschlossenen Stabilitätsstudie.
Es wurden keine Modelle erneut angepasst oder ausgewählt. Die Studie und die
ursprüngliche Confirmation bleiben unverändert. Die Diagnose ist eine
Bestandsanalyse dieses gezielt angereicherten Entwicklungspanels, keine neue
Bestätigung und keine Schätzung einer allgemeinen Fehlerrate.

**15 Fälle liefern nicht endliche native Vorhersagen; 18 Fälle liefern ausschließlich
endliche Vorhersagen, überschreiten aber die festgelegte Grenze des skalierten RMSE.**
Für 14 der 33 Modelle liegt ein ausführbarer portabler AST vor. Seine erneute
Java-Auswertung stimmt an sämtlichen **1.984 externen Eingabepunkten** mit den bereits
gespeicherten nativen Vorhersagen überein. Bei den übrigen 19 Modellen fehlt ein
solcher AST. Deren gedruckte Formel wird deshalb nicht zur exakten Zuordnung eines
internen Laufzeitfehlers benutzt.

| Beobachtung | Fälle | Belastbarer Befund |
|---|---:|---|
| Nicht endlich, portabler AST | 1 | `log(0)` erzeugt an allen 6 betroffenen Punkten `-Infinity`; vollständige AST-Auswertung stimmt mit dem nativen Ergebnis überein. |
| Nicht endlich, opaker Evaluator | 14 | Insgesamt 1.112 gespeicherte `NaN`-Werte; die interne fehlgeschlagene Operation bleibt mit dem Archivbestand offen. |
| Endlich, konstantes Modell | 5 | Drei Nullmodelle und zwei Modelle mit Wert −1 verfehlen die externen Zielwerte. Alle fünf haben eine auf `1e-12` begrenzte Trainingsskala. |
| Endlich, affines portables Modell | 1 | Die gespeicherte Gerade verfehlt das externe Wachstum deutlich. |
| Endlich, nichtlineares portables Modell | 7 | Die tatsächliche AST-Auswertung bleibt am Ausgang endlich, trifft die externe Zielentwicklung aber unzureichend. |
| Endlich, opaker Evaluator | 5 | Die gemessenen nativen Ausgaben und Fehler sind endlich; der interne Rechenweg ist nicht archiviert. |

Die sechs Kategorien sind disjunkt und ergeben 33. „Extrapolation“ bezeichnet hier
die beobachtete Abweichung auf dem externen Panel, keine aus dem Formelnamen
abgeleitete interne Fehlerursache. Es gibt unter den portablen Modellen **keinen
beobachteten Punkt mit Nenner null**. Das belegt keine allgemeine Polfreiheit
zwischen den Punkten oder für die opaken Modelle.

## Was „extrem“ bei kleinen Trainingswerten bedeutet

Die unveränderte Studienmetrik verwendet

`s = max(1e-12, max(abs(y_train - median(y_train))))`

und `scaled_rmse = RMSE / s`. Ein endlicher Fall ist extrem, wenn dieser Wert
größer als `1e6` ist. Bei **11 der 18 endlichen Extremfälle** greift die Untergrenze
`s = 1e-12`. In diesen Fällen reicht bereits ein absoluter RMSE größer als
`1e-6`, um die vorab festgelegte Extremgrenze zu überschreiten. Das ändert ihre
Bewertung im Versuch nicht; es erklärt, warum die Gruppe sehr unterschiedliche
absolute Fehler enthält.

Beispiele aus den gespeicherten nativen Vorhersagen:

| Fall | Absoluter RMSE | Skalierter RMSE | Konkreter Befund |
|---|---:|---:|---|
| `03b849e53983d11f15873887` | 0,000125852 | 125.851.677 | Größter Punktfehler etwa 0,001744 bei Ziel 562,433940 und Vorhersage 562,435684. Die Trainingsziele liegen nahe null. |
| `307635d56a6db107c0b5d666` | 0,0000266043 | 26.604.264 | Alle Trainingsziele und die gewählte Vorhersage sind null; externe Ziele reichen bis etwa −0,000193. |
| `dc9aa32b238d8832f96f74af` | 7.166,94 | 7,16694 × 10¹⁵ | Alle Trainingsziele sind −1; extern erreicht das Ziel 99.212,589, während das Modell −1 liefert. |
| `e1b60fdd6edc0e8ac4f9ec6c` | 3,04166 × 10²⁹ | 3,04166 × 10⁴¹ | Native Vorhersage am größten Fehlerpunkt 3,70586 × 10³⁰ bei Ziel 9,27581 × 10⁻²⁵; opaker Evaluator. |

Damit stehen in derselben Extremkategorie sowohl nahezu richtige endliche
Vorhersagen bei winziger Trainingsskala als auch sehr große absolute Fehler.
Eine nachträgliche Änderung der Schwelle oder der Skalierung wäre eine neue
Versuchsdefinition und wurde hier nicht vorgenommen.

## Direkt überprüfte Mechanismen und Gegenbeispiele

**Definitionsbereich: `4b056af21c226ef9c998dcb0` (oeis_2809).**
Der archivierte AST enthält `log(x0)` am Knoten `root/0/1/1`. Genau an den
externen Zeilen 13, 14, 20, 22, 44 und 47 (nullbasiert) ist `x0 = 0`.
`Math.log(0)` und der gesamte Modellbaum liefern dort `-Infinity`; die nativen
Vorhersagen enthalten genau dieselben sechs Ausfälle. Ein Beispiel hat Zielwert
0 und Vorhersage `-Infinity`. Die übrigen 58 Ausgangswerte werden ebenfalls
exakt reproduziert. Hier ist die Ursache auf eine konkrete native AST-Operation
und konkrete Eingaben zurückgeführt.

**Endliche Fehler sind nicht automatisch Pole: `16111716dc7976592e679230`.**
Der Nenner `exp(x2)-x3` hat an den gespeicherten Prüfpunkten einen kleinsten
Absolutwert von etwa 12,234. Am größten Fehlerpunkt ist `x2 ≈ 20,05395`; das
Modell liefert etwa −5,12057 × 10⁸, das Ziel dagegen 5,71288 × 10⁹. Der geprüfte
AST belegt hier einen großen endlichen Fehler ohne beobachteten Nenner null.

**Überlauf in einem Zwischenwert kann einen endlichen Ausgang haben:
`d8f72eed34b3c7d4ed3c655a`.**
Im AST von `(1+1/(x1/x0))/(exp(x1+x0)+3,50675… × 10⁴⁶)` läuft der
Exponentialterm an 64 von 128 externen Punkten nach `Infinity`. Die anschließende
Division liefert weiterhin endliche Ausgangswerte. Der größte Fehler liegt
jedoch an einer anderen Zeile: Ziel etwa 204,728 gegenüber Vorhersage
−8,97 × 10⁻⁴⁵. Ein Zwischenwert-Überlauf allein erklärt deshalb nicht die gesamte
Extrapolationsabweichung dieses Modells.

**Unpassendes externes Wachstum: `df3decaed359cdd6c2ace3fd` (oeis_506).**
Die gespeicherte Gerade `−48 + 56*x0` liefert bei Eingabe `[5,4]` den Wert 232,
während das externe Ziel 137.438.953.472 ist. Das Trainingsintervall hat Ziele
zwischen 8 und 64. Der innere Validierungsfehler ist null; dieser Befund reicht
auf diesem kleinen Trainingsbereich nicht aus, um die externe Form zu bestimmen.

## Grenzen und Konsequenz für die nächste Untersuchung

Alle 33 ausgewählten Expressions und ihre vollständigen Trainingsfingerprints
stimmen mit dem ursprünglichen Portfolio überein. Der bereits geprüfte
Unterlauf-Fix und die bestehende Stabilitätsoption ändern diese 33 Auswahlen
somit nicht. Die vielen opaken Modelle begrenzen die nachträgliche Ursachenprüfung:
Die native Ausgabe ist bekannt, die erste interne Operation mit einem ungültigen
Wert dagegen nicht. Aus `NaN` allein lässt sich nicht zuverlässig zwischen
Definitionsbereich, Überlauf, ungültigem Zwischenprodukt oder einer expliziten
Schutzbedingung unterscheiden.

Aus diesen Beobachtungen folgen drei getrennte, noch zu prüfende Arbeitshypothesen:

1. **Definitionsbereich vor der Nutzung prüfen.** Für portable Formeln lassen
   sich Logarithmus, Wurzel, Potenz und Nenner über einen ausdrücklich festgelegten
   Einsatzbereich prüfen. Für den nachgewiesenen `log(0)`-Fall wäre eine Ablehnung
   dieser Formel am Rand sachlich begründet. Externe Zielwerte aus diesem Audit
   dürfen dabei keine Auswahlhilfe für einen erneuten Bestätigungstest werden.
2. **Konstante oder praktisch informationslose Trainingsziele gesondert behandeln.**
   Ein perfekter Trainingsfehler eines konstanten Modells identifiziert keine
   verlässliche externe Form. Der nächste Versuch sollte Mehrdeutigkeit oder
   fehlende Abdeckung explizit messen, statt einen kleinen inneren Fehler als
   ausreichenden Nachweis zu behandeln.
3. **Native Auswertungen diagnostizierbar archivieren.** Für die 14 opaken
   Nichtendlichkeitsfälle braucht eine genaue Ursachenzuordnung einen mit dem
   Modell gespeicherten ausführbaren Ausdruck oder klar bezeichnete native
   Zwischenwertdiagnostik. Die vorliegende Analyse erfindet dafür keine Zählung
   nach vermuteten Formelfamilien.

Dies sind Hypothesen für eine getrennte Untersuchung, keine bereits bewiesenen
Verbesserungen und keine nachträgliche Reparatur dieser Ergebnisse.

## Integrität, Dateien und Reproduktion

`residual-causes.json` enthält alle 33 Fälle einschließlich Eingabebereichen,
Training-/Ziel-/Vorhersagebereichen, erster nicht endlicher beziehungsweise
größter endlicher Fehlerzeile, konkreten Eingaben, Originalvergleich,
Skalierung und AST-Knotenbelegen. `residual-causes.tsv` ist die kompakte vollständige
Fallliste. `portable-traces.json.gz` enthält die binären Java-double-Ergebnisse
sämtlicher AST-Knoten an allen externen Punkten der 14 portablen Modelle.

Geprüft wurden die im Studienpanel gebundenen Hashes aller verwendeten Trainings-,
Extern- und Probe-Dateien, die eingefrorenen Auswahl-Hashes aus den Statusbelegen,
die unveränderten ursprünglichen Portfoliozeilen, die Gesamtzählung 33/15/18 und
eine unabhängige Neuberechnung aller RMSE-Werte. Die Hashes aller gelesenen
Dateien wurden am Ende erneut verglichen. Die Original-Completion bleibt
`2d46568c413912ef90bf11cbf1c49f4fd4c95cb05f0f34529b1ef10ed15ddd7a`.

Studien-Freeze: `6d1af786b7e2f106dd4c6f1647ee1100e58ff5368b41d0fdf1e76c8f7d541fd0`.
Scores: `630b550f49fe97692354e10cadf6bd7c5025413df0aee1db1c94a9ba1fa2e66a`.
Die beiden Diagnoseskripte und ihre SHA-256-Werte stehen im Ergebnis-JSON.

Ausführung im ursprünglichen gemeinsamen Workspace: `python3 -B residual_causes.py`.
Das Skript verwendet ausschließlich vorhandene Dateien und den in der Studie
festgelegten Java-Pfad/Klassenpfad. Seine Ausgabedateien liegen außerhalb des
eingefrorenen Studienverzeichnisses. Der Java-Helfer implementiert dieselben
skalaren Operationen wie `ScientificFormula.Op.evaluate`; die Übereinstimmung
mit den gespeicherten nativen Vektoren wird vor Freigabe des Berichts geprüft.
