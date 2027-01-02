# Wo gehen die 41 Vorhersagen verloren?

Die 41 Aufgaben stammen aus [#1870](../transfer54/README.md). Selbst die nachträglich beste der acht Menüoptionen verlor dort gegen die je Aufgabe beste Referenz. Der vollständige Suchplan wurde jetzt auf den Trainingszeilen ausgeführt. Seine 18.230 archivierten Einträge enthalten in 29 Fällen eine bessere Formel und einmal eine gleich gute. **Bei Auswahl ohne äußere Zielwerte bleibt davon ein Sieg.** Das ist ein explorativer Test auf bereits untersuchten Aufgaben.

## Welche Strukturen sind darstellbar?

[Referenzprüfung](replay.csv) und [Einzelfälle](cases.csv). Fehler sind RMSE geteilt durch die Standardabweichung der Trainingszielwerte. Gleichstand gilt bis 1e-8. Die Spalten rechts verwenden die nachträglich beste archivierte Formel.

| Beste Referenz | Fälle | Als Gesamtformel zugelassen | Numerischer Treffer im Archiv | Besser | Gleich | Schlechter |
|---|---:|---:|---:|---:|---:|---:|
| Extra Trees | 13 | 2 | 2 | 7 | 0 | 6 |
| Random Forest | 1 | 0 | 0 | 1 | 0 | 0 |
| Histogram Gradient Boosting | 3 | 0 | 0 | 3 | 0 | 0 |
| LightGBM | 3 | 0 | 0 | 3 | 0 | 0 |
| CatBoost | 4 | 0 | 0 | 3 | 0 | 1 |
| XGBoost | 3 | 0 | 0 | 0 | 0 | 3 |
| Gaußkern-Ridge | 11 | 11 | 0 | 10 | 0 | 1 |
| Linear | 3 | 3 | 3 | 2 | 1 | 0 |
| Gesamt | 41 | 16 | 5 | 29 | 1 | 11 |

Die aus den Trainingswerten nachgebauten Referenzen reproduzieren die gespeicherten Prüfausgaben von #1870. [export.py](export.py) übersetzt Gewichte, skalierte Gaußfunktionen und numerische Baumverzweigungen mit den realen Schwellen in let und offer. Der Import verwendet nur eine numerische Teilmenge ohne fehlende Werte. Der normale Parser lehnt 21 Ausdrücke wegen Größe oder Tiefe und vier Programme wegen der Anzahl der Deklarationen ab. Die Grenzen gelten für die gewählte Darstellung. Das schließt kürzere äquivalente Ausdrücke nicht aus.

Der getrennte Diagnoselauf wertet jede Zuweisung über den vorhandenen Termparser aus. Das gestattet auch das Prüfen langer Programme, ohne sie für die Suche freizuschalten. Der größte absolute Unterschied auf Trainings- und Prüfeingaben beträgt bei 38 Referenzen weniger als 1e-12 Trainingsstandardabweichungen. Die drei XGBoost-Übersetzungen weichen bis zu 7,87e-5 Standardabweichungen ab. Die Übersetzung verwendet eine balancierte Summe in binary64 und bildet die ursprüngliche Akkumulation nicht exakt nach. Für alle Vergleiche gelten die ursprünglichen Referenzwerte.

Ein numerischer Treffer verlangt für jede Prüfausgabe und den Trainings-RMSE eine Abweichung von höchstens 1e-8 Trainingsstandardabweichungen. Das belegt keine algebraische Identität. Anscombe, agefat und fgl treffen die lineare Referenz. Bei Relaxin und gravity treffen einfache Partitionen die Waldvorhersagen. Die fünf Treffer belegen keine Neuerzeugung eines kompletten Waldes. Die Prüfung deckt das Archiv ab, verworfene Zwischenentwürfe vor der Aufnahme sind darin nicht enthalten.

## Wie entscheidet die Auswahl?

```java
var trace = library.explainPrediction(x, y);
var winner = trace.candidates().get(trace.selected());
var folds = winner.folds();
var model = trace.model();
```

Der gleiche Auswahlpfad wie predictModel dokumentiert je Rezept die Fehlerquadratsumme, Zeilennummern je innerer Falte und den Auswahlgrund. Alle 54 gewählten Modelle reproduzieren die bisherigen Prüfausgaben. Unter den 41 Problemen gewann die nachträglich beste Menüoption 12-mal die interne Auswahl, hatte 28-mal höheren inneren Fehler und verlor einmal durch die Reihenfolge bei Gleichstand.

Bei motors enthalten die Trainingsdaten die Temperaturen 150, 170 und 190. In jeder inneren Falte bleiben zwei Temperaturen zum Anpassen. Fünf Optionen erreichen die gleiche innere Fehlerquadratsumme, die lineare gewinnt nach Reihenfolge. Bei 220 beträgt ihr normierter Prüfwertfehler 1,4373 gegenüber 0,4172 für Menüoption 6. Selbst letztere verliert gegen die Kernreferenz mit 0,1647. Im größeren Archiv erreicht power/all6 nachträglich 0,0344.

## Was lässt sich ohne Kenntnis der äußeren Zielwerte erreichen?

[ValidationProbe](ValidationProbe.java) vergleicht den bisherigen Menüsieger mit allen Stufennamen, die sowohl im Gesamtlauf auf den Trainingsdaten als auch in allen drei inneren Trainingsläufen vorkommen. Für jeden Namen gilt der Kandidat mit dem kleinsten Trainingsfehler, dann die kleinere Operationszahl. Ein Wechsel erfordert eine strikt kleinere innere Fehlerquadratsumme. Nicht endliche Ergebnisse können nicht gewinnen. Zu kleine Falten behalten das Menü. Die Stufennamen können von Falte zu Falte unterschiedliche Strukturen repräsentieren.

[Ergebnisse für alle 54 Aufgaben](validation.csv). Gegenüber #1870 verbessern sich 21, 12 bleiben gleich und 21 verschlechtern sich. Der Median sinkt von 0,6956 auf 0,6654. Gegen die jeweils beste Referenz ergeben sich 2 Siege, 1 Gleichstand und 51 Niederlagen. Angell und Orthodont gewinnen, der frühere Sieg bei crabs geht verloren. Gegen CatBoost allein steht es 26 zu 28, gegen Extra Trees 25 zu 29.

Bei den 41 ausgewählten Niederlagen gewinnt nur Angell gegen die Referenz. Gegen den bisherigen Menüsieger verbessern sich 18, sieben bleiben gleich und 16 verschlechtern sich. Der Median steigt von 0,6212 auf 0,6395. In 28 der 30 nachträglich konkurrenzfähigen Fälle hatte die Stufe des Archivsiegers eine höhere innere Fehlerquadratsumme als die gewählte Option. Bei Assay fehlte der Name in der Schnittmenge, bei topo ergab combine/all keinen endlichen inneren Fehler. Der Sieg bei Angell gelang über eine andere Stufe.

In elf Archiven fehlt eine gleich gute Vorhersage. Zehn betreffen zu große Baumübersetzungen. PBG lässt sich als Gaußkernmodell anbieten. Besonders auffällig sind die drei XGBoost-Aufgaben Moore, epil und pottery. Keine davon wird durch nachträgliche Auswahl aufgeholt. Diese Befunde begründen keinen allgemeinen Vorteil einer bestimmten Erweiterung.

## Wiederholung und Grenzen

[reproduce.sh](reproduce.sh) in einem leeren Ausgabeordner starten. PRIOR zeigt auf die entpackten Messnachweise zu #1870 mit train, test, truth und pred. CP ist der absolute Java-Klassenpfad dieses Standes. [Versionen](../series59/versions.md) wie zuvor. FIRST_CPU benennt einen verfügbaren Kern. Die Originalmessung nutzte parallele Prozesse auf getrennten Kernen. Jeder Lauf bleibt unter der Grenze von 45 Prozess-CPU-Sekunden. Maximal 8,13 s beim Archivlauf und 15,05 s beim separaten Auswahlversuch mit vier Suchläufen zu je höchstens 8,5 kooperativen CPU-Sekunden. Die Archivsuche verwendet den Plan aus #1870 mit 37 kooperativen Sekunden. Die Referenzzeiten stammen aus #1870. Übersetzung, Nachprüfung und nachträgliche Auswertung sind Diagnoseaufwand außerhalb des Wettbewerbs.

Die Dateien cases.csv und validation.csv verwenden nullbasierte Indizes. index bezeichnet den Eintrag im separaten Archivlauf, menu_index die nachträglich beste der acht Optionen. Die Auswahl erhält weder die externe Referenz noch ihre Parameter. Das nachträgliche Minimum über viele Kandidaten ist optimistisch. Auch die beste Referenz je Tabelle ist eine nachträgliche Wahl. Die 41 Aufgaben wurden wegen bekannter Niederlagen ausgesucht. Ein neuer unabhängiger Wirksamkeitsnachweis steht aus.
