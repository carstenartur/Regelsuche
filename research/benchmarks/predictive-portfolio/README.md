# Regelsuche mit gemeinsamer Modellauswahl

**Stand 1. Januar 2027.** Die optionale Auswahl verbessert den Test-RMSE auf 9 von 16 realen Reihen gegenüber Adaptive aus #1858. Der Median der relativen Verbesserungen liegt bei 0,33 %. Auf den 61 Aufteilungen verbraucht sie durchschnittlich 7,34 statt 4,69 Prozess-CPU-Sekunden. Beide hatten maximal 45 Sekunden auf einem Kern. Ein allgemeiner Wechsel des Standardverfahrens ist damit nicht begründet.

## Befunde

- Auf den 13 bekannten Reihen gewinnt die neue Variante acht Vergleiche gegen Adaptive. Der Median beträgt +0,35 %. Gegen die beste zuvor ausgeführte Fremdfamilie bleiben zwei Siege. Auto MPG liegt 14,57 % vor der Referenz. Die Modellauswahl wurde in Kenntnis früherer Ergebnisse entwickelt. Die nur drei Testjahrgänge erlauben keine belastbare Überlegenheitsaussage.
- Auf drei weiteren Reihen verbessert sich nur Linnerud gegenüber Adaptive. Gegen die beste von vier neu gemessenen Fremdfamilien liegt Linnerud um 0,018 % vorn. Vier Testbeobachtungen je Aufteilung und überlappende Aufteilungen machen diesen Unterschied praktisch unbrauchbar.
- Auf 60 von 61 Aufteilungen kam ein zertifizierter Vorschlag aus dem allgemeinen Profil zur Auswahl. Viermal wurde ein solcher Vorschlag gewählt. Gegenüber dem Vorversuch wurde die Vorhersage auf CNC-01, Linnerud-0 und Slump-02 besser und auf Linnerud-3 schlechter. Die Zeitreserve änderte sich ebenfalls.
- Der Vorversuch lieferte auf NOₓ 2015 nur den Mittelwert. Mit Zeitreserve sank der RMSE von 11,133 auf 8,695. Die ursprüngliche adaptive Kontrolle erreichte 7,646. Die abschließende Variante brauchte hier 34,53 CPU-Sekunden. Auf keiner der 61 Aufteilungen benötigte sie den Mittelwert als Notlösung.
- Auf den sechs passenden synthetischen Gesetzen erreicht die Näherungssuche bei σ = 0,001 einen RMSE zwischen 0,00011 und 0,00021. Bei den sechs weiteren Gesetzen werden drei Ergebnisse besser, eines gleich und zwei schlechter. Dieser Versuch misst Vorhersagen, keine symbolische Gleichheit.
- Die korrigierte Zuordnung von Graph- und Kompositionsmodellen meldet in beiden Positivkontrollen je einen erzeugten, zugelassenen und validierten Sieger. Die Vorhersagen blieben unverändert. Insgesamt bestanden 101 gezielte Tests.

## Testfehler nach Messreihe

Positive Werte in der letzten Spalte bedeuten eine Verbesserung gegenüber Adaptive. Die Referenz ist die jeweils stärkste getestete Fremdfamilie. Die ersten 13 Reihen folgen der Festlegung in #1858. Die drei weiteren stehen am Ende.

| Reihe | Adaptive | Neue Auswahl | Referenz | Verbesserung |
|---|---:|---:|---:|---:|
| CO | 0,62243 | 0,64258 | 0,58888 | -3,24 % |
| Profilgeräusch | 3,38176 | 3,37002 | 2,67584 | +0,35 % |
| Auto MPG | 5,01989 | 4,30950 | 5,04471 | +14,15 % |
| Batterielebensdauer | 204,38363 | 168,83992 | 162,61746 | +17,39 % |
| CNC | 0,23529 | 0,24181 | 0,24518 | -2,77 % |
| Betondruck | 6,73516 | 6,93512 | 5,74198 | -2,97 % |
| NOₓ 2015 | 7,64618 | 8,69480 | 6,64917 | -13,71 % |
| Schleifen | 1,58970 | 1,54044 | 1,46925 | +3,10 % |
| Kraftwerk | 4,24962 | 4,23637 | 3,68275 | +0,31 % |
| Setzmaß | 7,31869 | 7,42467 | 7,00179 | -1,45 % |
| Grundwasser | 0,41287 | 0,40578 | 0,38464 | +1,72 % |
| Verkehr | 281,24765 | 264,99380 | 244,69974 | +5,78 % |
| Rumpfwiderstand | 1,24882 | 1,21474 | 1,06210 | +2,73 % |
| Diabetes | 54,91592 | 55,62444 | 55,06677 | -1,29 % |
| Linnerud | 30,85905 | 24,76774 | 24,77231 | +19,74 % |
| Iris | 0,20321 | 0,22133 | 0,20661 | -8,92 % |

## Verwendung

Der Aufrufer trennt Fit-, Validierungs- und Testdaten vorab und legt den physikalisch zulässigen Bereich fest. Bei einer Prognose folgt die Validierung auf das Fitfenster. Das Testfenster beginnt danach. Die bisherigen APIs bleiben unverändert nutzbar.

```java
var profile = ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
        .cpuBudget(Duration.ofSeconds(2)).cpuScope(SearchBudget.CpuScope.PROCESS).build();
var budget = ScientificSearch.builder().cpuBudget(Duration.ofSeconds(39))
        .cpuScope(SearchBudget.CpuScope.PROCESS).build().budget();
var choice = PredictivePortfolio.fit(x, y, groups, domain, 20270101L,
        validationX, validationY, value -> value, budget.start(), true, List.of(profile));
double prediction = choice.selected().predict(row);
```

Die Funktion zur Rücktransformation wird nur zur Bewertung angewendet. Die Ausgabe des Modells bleibt in Trainingseinheiten. Der Aufrufer kann den ursprünglichen Kandidaten über baseline() prüfen. Bei Zeitabbruch ist dies der erste gültige, fertig angepasste Kandidat der verfügbaren Rangliste. Die neue Auswahl schützt vor einer Verschlechterung auf der Validierungsmenge. Auf zukünftigen Testdaten gibt es dafür keine Garantie.

[Versuch und Reproduktion](protocol.md) · [Einzelmessungen](measurements.csv) · [Zusammenfassung](comparison.csv) · [Künstliche Gesetze](laws.csv)
