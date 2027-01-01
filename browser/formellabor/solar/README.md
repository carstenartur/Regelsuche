# Zehn Messungen für die höchste Solarleistung

Im [Formellabor](../README.md) öffnet „Solar-Duell“ die Suche. Der Direktstart erfolgt mit
`#solar`. Wähle zehn Spannungen oder öffne den Vergleich sofort. Die rosa Punkte sind deine
Messungen, die grünen gehören zum gewählten Verfahren, der orange Punkt ist das Maximum.
Die Galerie enthält die jeweils schlechtesten Simulationen für P&O und Regelsuche, vier
weitere Simulationen und die erste Kurve des ISOFOTON I-53. Sie illustriert Einzelfälle.
Die folgenden Zahlen beziehen sich auf alle auswertbaren Kurven.

## Ergebnis am 1. Januar 2027

Mittelwert der Anteile je Kennlinie in Prozent. Ein Treffer erreicht mindestens 99 %.
Die letzte Spalte zählt Simulationen unter 90 %. Alle Methoden erhielten dasselbe Raster,
zehn verschiedene Abfragen und dieselbe Obergrenze von 1.500 ms Thread-CPU je Versuch.

| Methode | Simulation | Treffer / 14.400 | OptimalPV | Aufbereitet (17) | Rohdaten (18) | Unter 90 % |
|---|---:|---:|---:|---:|---:|---:|
| ADAPTIVE | 99.8980 | 13972 | 99.7540 | 99.9631 | 99.7613 | 0 |
| HYBRID | 99.8576 | 14179 | 99.7318 | 99.9936 | 99.9890 | 0 |
| GLOBAL_SPLIT | 99.8147 | 13803 | 99.7661 | 99.9626 | 99.8687 | 7 |
| INTERVAL | 99.8036 | 14203 | 99.6442 | 99.9177 | 99.9140 | 0 |
| SECTION_SCAN | 99.2164 | 10252 | 99.7561 | 99.9904 | 99.9708 | 0 |
| BAYES | 99.1458 | 9949 | 99.7805 | 99.9756 | 99.8937 | 16 |
| GOLDEN | 98.4443 | 11679 | 99.7732 | 99.9950 | 99.9394 | 1103 |
| UNIFORM | 98.4100 | 6463 | 98.8809 | 99.1337 | 99.0528 | 0 |
| SWARM | 97.7064 | 10117 | 99.4168 | 99.5268 | 99.5934 | 1462 |
| PERTURB_OBSERVE | 95.6127 | 9172 | 99.0815 | 99.9728 | 99.9920 | 2460 |
| INCREMENTAL | 95.6098 | 9150 | 99.0816 | 99.9802 | 99.9920 | 2460 |

ADAPTIVE lag in 10.474 Simulationen vor INTERVAL und in 3.629 dahinter. Bei 297 gab es
Gleichstand. INTERVAL lieferte mehr Treffer und das bessere Minimum (97,88 gegen 96,88 %).
In der Simulation erfüllte ADAPTIVE alle drei Qualitätsziele (Mittel ≥99,5 %, Trefferquote
≥95 %, unter 0,1 % Ausfälle unter 90 %). OptimalPV erreichte 1.279/1.360 Treffer (94,04 %).
BAYES führte dort im Mittel, GOLDEN nach Trefferzahl. Die 53 nach Zusammenfassung gleicher
Spannungen identischen Wiederholungen ändern diese Rangfolge im Mittel nach Entfernung
nicht. [Bereinigter Mittelwert](optimal-unique.csv) · [Dubletten](duplicates.txt) ·
[Szenarien](scenarios.csv) · [Extrema und CPU-Zeiten](summary.csv).

## Versuchsaufbau

[PowerSearch](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design/PowerSearch.java)
sieht die einstellbaren Spannungen einschließlich der Grenzen. Der Aufrufer fragt mit
`next()` den nächsten Index ab und übergibt mit `observe(current)` nur den zugehörigen
Strom. `bestIndex()` liefert den besten bereits gemessenen Punkt. Alle Methoden wählen
den nächsten noch freien Rasterpunkt zur Zielspannung. Die Referenz ist das Maximum
von U mal I auf genau diesem Raster. Keine Interpolation der Referenz, kein Zugriff
auf Temperatur, Kennung, Einstrahlung oder verborgene Ströme durch die Strategien.

* ADAPTIVE prüft zunächst 22, 40, 58, 76 und 94 % der Spannungsspanne. Für zwei weitere
  Schritte kombiniert es die Schranke aus linkem Strom und rechter Spannung mit der
  besten Leistung beider Ränder. Es verfeinert lokal mit einer Parabel durch drei
  Nachbarn oder einem Schritt des goldenen Schnitts. Die Schranke setzt monoton
  fallenden oder konstanten Strom voraus. Bei Rauschen dient sie nur als Heuristik.
* INTERVAL halbiert jeweils den Bereich mit dem höchsten möglichen Produkt unter
  dieser Annahme. UNIFORM verwendet zehn Intervallmitten.
* SECTION_SCAN prüft sechs Vielfache von 0,8/6 der Spanne, GLOBAL_SPLIT fünf
  gleichmäßig verteilte Intervallmitten. Beide verfeinern danach wie ADAPTIVE.
  Diese beiden globalen MPPT-Vergleiche sind eigene Varianten für Teilverschattung.
* PERTURB_OBSERVE und INCREMENTAL starten bei 78 % mit 5 % Schritt und halbieren
  bei Umkehr. GOLDEN verwendet den goldenen Schnitt auf dem Gesamtintervall.
* SWARM verwendet vier Partikel und Startwert 907. BAYES nutzt einen Gaußprozess
  mit RBF-Kern und UCB auf 257 Kandidaten. Alle Einstellungen stehen im Quellcode.

[Replay](Replay.java) wärmt die JVM auf synthetischen Werten auf, rotiert die Reihenfolge
und prüft pro Lauf die Zeit einschließlich Konstruktion und zehn Antworten, ohne
Dateizugriff und Referenzauswertung. Ein Vorlauf mit 20 ms brach nach einer Überschreitung
ab. Der vollständige Lauf nutzt das bisherige Laborlimit von 1.500 ms für alle. Kein
Versuch überschritt es. Die tatsächlich verbrauchte Zeit ist je nach Methode verschieden.
Keine nachträgliche Auswahl des besten Laufs. Alle 173.745 Ergebnisse enthalten die zehn
nullbasierten Indizes. Die CPU-Zeiten gelten nur für diese JVM und diesen Rechner.

Explorative Untersuchung. Die ersten fünf Simulationskurven wurden vorab zur Wahl der
Spannungsbereiche betrachtet. Es gab kein Training und keinen vorregistrierten Blindtest.
Das Endraster der Messreihen ist als gegeben angenommen. Seine Ermittlung an einem
Gerät könnte Messungen kosten. Die 2.071 Rasterpunkte definieren die Referenz und
sind kein üblicher Messaufwand eines Reglers. Kein Nachweis über Jahresertrag,
Schaltverluste, wechselnde Einstrahlung oder Mikrocontrollerlaufzeit.

## Eingaben und Nachbau

1. B. J. Cruz Jiménez, L. J. Ricalde Castellanos, B. Ali und R. I. Rico-Camacho,
   [Simulation](https://doi.org/10.17632/r259wjxhhx.1). PV_Database.xlsx mit geprüfter
   SHA-256. Alle 14.400 Maxima stimmen bis auf weniger als 0,000001 W mit dem
   Übersichtsblatt überein.
2. B. Restrepo-Cuestas et al., [Fehlzustände](https://doi.org/10.17632/xjs42j8dtf.2),
   vollständiges ZIP. 17 aufbereitete Kurven sowie 18 Aufzeichnungen, letztere in
   300 gleich breite Spannungsintervalle gemittelt, leere entfernt. Die Gruppen
   überlappen und dürfen nicht als 35 unabhängige Versuche addiert werden.
3. K. Lappalainen, H. Kalliojärvi, M. Talvi und M. Piliougine,
   [OptimalPV](https://doi.org/10.5281/zenodo.20472706), MD5 943c775ae7cc0d3d825d3bc393ed5458.
   [Tampere](https://doi.org/10.1155/2013/837310) und [Málaga](https://doi.org/10.1002/pip.1073).
   Negative Spannungen entfernt, Strom bei gleichen Spannungen gemittelt.
   NAPS_NP190GK_2023-08-23_100curves_147Ohm.mat liefert 100 Einzelpaare, daher
   keine zehn Abfragen möglich. Alle übrigen 1.360 Einträge wurden ausgewertet.

Daten unter [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
Die Galerie speichert Auszüge in JSON, der Bericht berechnet Leistungen und Anteile.

Aus dem Repository mit Java 25 und Python 3.12 (NumPy, SciPy, pandas, Playwright).
Die drei Dateipfade als absolute Pfade in XLSX, FAULTS und OPTIMAL setzen.

```sh
lab="$PWD/browser/formellabor"
study="$lab/solar"
core="$PWD/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/design"
mkdir -p "$lab/target/replay"
(
  cd "$lab/target/replay" || exit 1
  python "$study/prepare.py" "$XLSX" "$FAULTS" "$OPTIMAL"
  javac -Xlint:all -Werror -d . "$core/PowerSearch.java" "$study/Replay.java"
  java -Xmx384m Replay
  python "$study/examples.py"
  python "$study/report.py"
)
mvn -B -ntp -f "$lab/pom.xml" verify
python "$study/ui_test.py"
python "$lab/browser_test.py"
```

## Hybrid und unabhängige Messungen

HYBRID beginnt wie INTERVAL. Ab der vierten Messung verwendet die Suche die
lokale Parabel und den Ersatzschritt von ADAPTIVE, sobald der bisher beste Punkt
beidseitig eingerahmt ist und die Ströme der zweiten und dritten Messung mindestens
92 und 80 % des positiven Startstroms betragen. Andernfalls bleibt sie für neun
Messungen bei der Intervallsuche. Ein Plateau ist ein Indiz, keine Garantie für
ein einzelnes Maximum. Auf den alten Kurven wurden zwei lokale Schritte,
eine zusätzliche Distanzbedingung und schließlich ein reservierter Schritt bei
fehlendem Plateau verglichen. Die letzte Variante lieferte das beste Minimum
der drei Varianten in der Simulation. Der Java-Kern wurde vor der Auswertung
der beiden folgenden Archive festgelegt. SHA-256 von PowerSearch.java ist
`e1105beebe688664d31e2cf965a46ae14b4b7029b0c49d17b3dd7e84b5f89aa4`.

* [PERC und TOPCon](https://doi.org/10.17632/zyspwr34d7.1) liefern 66 gemessene
  Kennlinien dreier Module bei je 22 Laborbedingungen.
* [Mono und Poly](https://doi.org/10.17632/vn55rxxw8y.2) liefern zwei weitere
  Kennlinien von 70-W-Modulen. Die zugrunde liegenden Archive sind über SHA-256
  in independent.py fixiert. Nur Spannung und Strom gehen in die Auswertung ein.

Im [Einzelprotokoll](independent.csv) finden HYBRID und BAYES in 68 von 68 Fällen
den besten Rasterpunkt. ADAPTIVE findet ihn 63-mal, INTERVAL 25-mal.
Der mittlere CPU-Verbrauch ist nicht das Budget. Die gemessenen Mediane
liegen bei 54,9 µs für HYBRID und 280,1 µs für BAYES. Die Spalten wins, losses
und ties im [Vergleich](paired.csv) zählen aus Sicht von HYBRID gegen die
jeweilige Zeile. Jede Messreihe zählt einmal. Dasselbe Modul liefert mehrere
Kurven. Diese sind keine unabhängigen Wiederholungen mit neuen Modulen.

Die Abstände der gemessenen Spannungen schwanken stark. Bei [linearer
Interpolation des Stroms auf 1.001 gleichmäßig verteilte Spannungen](regular.csv)
erreicht HYBRID 99,9930 % und ADAPTIVE 99,9910 %. Dabei gewinnt HYBRID 27-mal,
verliert 26-mal und liegt 15-mal gleichauf. Das ist eine Sensitivitätsprüfung
derselben Kurven. Die Daten belegen keinen generellen Vorsprung unter
Teilverschattung oder im dynamischen Betrieb. Auf den alten OptimalPV-Daten
bleibt HYBRID hinter ADAPTIVE. Daher bleibt die Auswahl im Labor erhalten.

Nach dem obigen javac-Schritt im Verzeichnis target/replay ausführen.
LAB und MONO sind die absoluten Pfade der beiden vollständigen Mendeley-ZIPs.

```sh
mkdir -p independent regular
(cd independent && python "$study/independent.py" "$LAB" "$MONO" &&
 java -cp .. -Xmx384m Replay && python "$study/paired.py")
(cd regular && python "$study/regular.py" ../independent/curves.bin &&
 java -cp .. -Xmx384m Replay && python "$study/paired.py")
```
