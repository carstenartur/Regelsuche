# Vorab festgelegter Transfer auf anonymen Messspalten

Die folgenden Familien, Stichprobengrößen, Seeds und Kriterien wurden vor der ersten Messung der Suche festgelegt. Die Entwicklungsaufgaben aus LLM-SRBench werden getrennt ausgewertet. Der hier verwendete Generator steht ausschließlich im SDK-Test. Die Implementierung der Sucher erhält weder Formel, Fachgebiet noch Familienkennung. Die Stichproben prüfen Übertragbarkeit auf diesen abgegrenzten Vorrat neu erzeugter Gesetze.

## Versuchsplan

Je Familie vier Ziehungen. Jede enthält 384 Trainingspunkte, 256 unabhängige Prüfpunkte im Trainingsbereich (ID) und 256 Punkte außerhalb (OOD). Jede Ziehung permutiert die drei Eingabespalten. Die an das SDK übergebenen Namen sind ausschließlich implizite Spaltenpositionen. Es gibt keine Serienkennungen. Sämtliche Modellentscheidungen aller Familien und Ziehungen werden vor der Auswertung auf ID und OOD festgehalten.

Die Familien stehen in der Tabellenreihenfolge, ihr Index beginnt bei null. Der Seed einer Ziehung ist 907061 + 4199 × Familienindex + Wiederholungsindex (0 bis 3). Eine eigene Java-Random-Instanz pro Ziehung bestimmt die Reihenfolge der Spalten mit Fisher-Yates sowie k aus [0,8; 1,7) und m aus [0,7; 1,4). Die Teilmengen verwenden eigene Zufallsgeneratoren mit Seeds seed + 599 × Teilmengennummer (1 Training, 2 ID, 3 OOD). Unabhängige Zielgeräusche verwenden seed + 4021 × Teilmengennummer.

| Familie | Erzeuger |
|---|---|
| Phase aus Summenquotient | 1,3 + m sin(k(a+b)/c + 0,31) |
| Glocke auf einer Differenz | 0,23 + m exp(−k(a−b)²) |
| Multiplikative Amplitude | 0,41 + m c cos(k ab) |
| Abklingen einer Schwingung | exp(−0,31 c) sin(k(a+b)) |
| Wurzel einer Quotientensumme | m sqrt(1 + (a/c + b)²) |
| Schwingung um geneigten Grund | 0,63 a + m cos(k b/c) |
| Referenzpotenz | c^(1/2) |
| Nahe abweichende Potenz | c^(1/2 + 0,0000007) |
| Unabhängiges Rauschen | U(−1, 1) |

Für Training und ID liegen a,b unabhängig in [−2; 2) und c in [0,6; 2,4). Bei OOD liegt jeweils genau eine zyklisch wechselnde Koordinate außerhalb ihres Trainingsintervalls. Bei a,b beträgt ihr Betrag 2 bis 3,2; bei c liegt sie in [0,35; 0,55) oder [2,5; 3,4). Für beide Potenzkontrollen ist c logarithmisch verteilt, mit log(c) in [−6; 6) bzw. einem Betrag von 6 bis 12, wenn c die OOD-Koordinate ist.

## Auswertung

Die Baseline verwendet das breite SDK-Profil von PR #1492. Die Vergleichssuche verwendet das neue breite SDK-Profil. Für beide werden die reguläre und die relative Wahl sowie der Kandidatenbestand gemessen. Die Auswahl des Modells für die Bestandsobergrenze darf alle Testziele kennen und wird ausschließlich diagnostisch berichtet. Primärer Erfolg ist ein maximaler relativer Fehler von höchstens 10 % auf jedem Punkt beider Prüfmengen mit derselben gewählten Formel. Nicht endliche Vorhersagen scheitern. Bei Zielwert null muss die Vorhersage null sein. Die Auswertung veröffentlicht sämtliche Gewinne und Verluste. Für beide Potenzkontrollen wird zusätzlich der maximale relative Fehler bei Präzisionsziel 10⁻⁷ berichtet. Damit wird sichtbar, wenn ein wirklich von 1/2 verschiedener Exponent auf 1/2 gesetzt wird. Das Rauschen zählt als Negativkontrolle und getrennt von den unabhängigen Gesetzesfamilien.

Beide Profile erhalten identische Beobachtungen und die gleiche interne Standardvalidierung über den normalen SDK-Weg. Die ungefähre Suchdauer und die Kandidatenzahl werden je Fit gemessen. Es gibt kein gemeinsames festes Laufzeitbudget; die Baseline ist der tatsächlich verfügbare Suchstand. Berichtet werden außerdem die gewählte Familie und der Ausdruck. Prüfdaten werden ausschließlich zum Vergleich der vorab fixierten Ergebnisse verwendet. Nach Sichtung dieser Familien erforderliche Nachentwicklungen benötigen neue Familien für einen weiteren unabhängigen Transferanspruch.
