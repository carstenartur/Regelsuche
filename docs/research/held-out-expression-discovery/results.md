# Transfer auf unabhängige Formelfamilien

Die sechs zusammengesetzten Gesetze und drei Kontrollen wurden vor der ersten Messung vorgegeben. Die Tabelle zählt die erfolgreichen Ziehungen aus jeweils vier Trainingsziehungen pro Familie. Links vom Pfeil steht das breite Profil von PR #1492, rechts das erweiterte breite Profil. Pro Aufgabe muss eine einzige, anhand des Trainings gewählte Formel auf allen 512 externen Punkten innerhalb der relativen Fehlerschranke von 10 % bleiben. Die Spalte „Bestand“ ist die nachträglich bestimmte Obergrenze über die erzeugten Modelle. [Vorab festgelegtes Protokoll](protocol.md) · [Alle Einzelwerte und gewählten Ausdrücke](transfer.tsv)

| Fall (vier Ziehungen) | Reguläre Wahl | Relative Wahl | Bestand |
|---|---:|---:|---:|
| Phase aus Summenquotient | 0 → 4 | 0 → 4 | 0 → 4 |
| Glocke auf einer Differenz | 0 → 0 | 0 → 0 | 0 → 0 |
| Multiplikative Amplitude | 0 → 0 | 0 → 0 | 0 → 0 |
| Abklingen einer Schwingung | 0 → 0 | 0 → 0 | 0 → 0 |
| Wurzel einer Quotientensumme | 0 → 0 | 0 → 0 | 0 → 0 |
| Schwingung um geneigten Grund | 0 → 0 | 0 → 0 | 0 → 0 |
| Referenzpotenz | 4 → 4 | 4 → 4 | 4 → 4 |
| Nahe abweichende Potenz | 4 → 4 | 4 → 4 | 4 → 4 |
| Unabhängiges Rauschen | 0 → 0 | 0 → 0 | 0 → 0 |
| **Sechs zusammengesetzte Familien (24 Ziehungen)** | **0 → 4** | **0 → 4** | **0 → 4** |

Das erweiterte Profil fand in allen vier Ziehungen mit permutierten Spalten und frei gezogenen Frequenzen die Abhängigkeit von der zusammengesetzten Koordinate (a+b)/c. Bei jeder Ziehung lag der maximale relative Fehler der gewählten Formel auf beiden externen Prüfmengen sogar unter 10⁻⁷. Zwei der vier relativ ausgewählten Modelle stammen aus der Residualkorrektur, zwei weitere aus der Residualkalibrierung mit anschließender Prüfung einfacher Konstanten. Bei den übrigen fünf zusammengesetzten Familien überschritt selbst der beste Kandidat die 10-%-Schwelle. Der gemessene Transfer umfasst damit eine zusätzliche Gesetzesfamilie. Alle vier Zufallsantworten scheiterten in beiden Profilen.

Für die Präzisionskontrollen gilt zusätzlich eine Grenze von 10⁻⁷ für den größten relativen Fehler.

Für √c erreicht die relative Auswahl in beiden Profilen auf allen externen Punkten exakt die Referenzwerte. Bei c^0,5000007 liegt der größte relative Fehler über alle vier Ziehungen, ID und OOD bei 2,60 · 10⁻¹⁵. Die Suche kann in diesem Versuch die nahe bei 1/2 liegende Abweichung erhalten.

Über alle 36 Fälle wuchs der Gesamtbestand von 10.946 auf 12.175 Modelle. Die mediane Dauer eines SDK-Aufrufs betrug in diesem Lauf 540 ms für das Referenzprofil und 559 ms für das erweiterte Profil. Ein gesonderter Lauf mit den ursprünglichen PR-1492-Klassen reproduzierte für alle 108 Referenzeinträge die Kandidatenzahl, den gewählten Ausdruck, die Fehlerwerte und die Schwellenentscheidungen.

Nach der ersten Messung wurde in einem separaten Regressionstest für y=f+5 eine fehlende additive Residualkonstante behoben. Die hier berichtete Wiederholungsmessung mit dieser Änderung ergab für alle 216 Zeilen an beiden Fehlerschwellen dieselbe Entscheidung. Die sechs zusammengesetzten Gesetze prüfen den Transfer innerhalb dieser Stichprobe. Die Weiterentwicklung anhand des bekannten LLM-SRBench und seine andere Größenverteilung erlauben aus beiden Versuchen keine Hochrechnung auf beliebige unbekannte Naturgesetze.

## Lokal mit Maven und Java 25 ausführen

Im Projektstamm erzeugt der folgende Lauf die Einzelwerte. Der Test friert zuerst die Rangfolge jeder Ziehung und beider Profile anhand der Familien, Ausdrücke und relativen Auswahl ein. Bei der anschließenden Neuberechnung auf denselben Trainingsdaten wird der Fingerabdruck aller Kandidaten geprüft, bevor die Modelle an den unabhängigen Punkten gemessen werden.

```sh
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificHeldOutExpressionStudyTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  "-DheldOutExpressionOutput=$PWD/target/held-out-expression-discovery"
```

Der SHA-256-Wert des vorab fixierten Protokolls ist `caa0a56a895d55d924e7c1479f95b418c7804b79ca4a70fbb06dbb25ba8f78a6`. Die Messung der Fit-Dauer umfasst den SDK-Aufruf für die jeweilige Trainingsziehung. Die Laufzeit hängt von Maschine, JIT-Aufwärmung und Parallelbelegung ab.
