# Automatische Wahl eines Suchprogramms

Stand 2. Januar 2027

## Entscheidung

Die Wahl anhand einer inneren Prüfmenge verbessert den Median gegenüber
dem festen Polynom um **4,2 %**. Tatsächlich verbraucht sie in diesem
Versuch rund **9,7-mal so viel Prozess-CPU**. Den größten Teil der Siege
liefern Sprungfunktionen. Die Wahl bleibt eine ausdrückliche Option.

Eine zweite Versuchsreihe trennt den Einfluss der Rangfolge vom zusätzlichen
Rechenaufwand. Bei identischen Berechnungen sinkt der Median gegenüber der
Wahl nach kleinstem Anpassungsfehler um **45,8 %**. Dieser Vergleich hat eine
Schwäche. Das Programm `partition` trifft alle Anpassungspunkte exakt und
gewinnt dadurch die Rangfolge nach Anpassungsfehler in allen 100 Fällen.

## Verwendung

```java
var plans = List.of(SearchScript.parse(poly), SearchScript.parse(parts));
var chosen = ScriptSelection.fit(plans, xTrain, yTrain, 16, 4000);
var prediction = chosen.formula().applyAsDouble(newRow);
```

Der Aufrufer übergibt nur Trainingsdaten und eine geordnete Liste von
Programmen, die jeweils eine Formel liefern. Hier sind die letzten 16 Zeilen
die innere Prüfmenge. Bei zeitlich oder räumlich abhängigen Messungen muss
der Aufrufer eine geeignete Grenze zwischen den Gruppen wählen.
`validationRmse()` enthält die inneren Fehler in Zielgrößeneinheiten.
`selected()` zählt ab null. Der kleinste endliche Fehler gewinnt. Bei
Gleichstand gilt die Reihenfolge der Programme. Eine fehlgeschlagene
Ausführung, fehlende endliche Fehler oder ein ausgeschöpftes gemeinsames
Budget brechen die Wahl ab. Der Suchverlauf enthält die Ereignisse
`VALIDATION` und `REFIT`.

Der Aufruf verwendet den bestehenden Interpreter mit `SearchSession` und
demselben Suchkern wie `SearchFlow`. Die gemeinsame Prozess-CPU-Grenze
umfasst Aufteilung, Anpassungen, Bewertung, Auswahl und Neuanpassung. Sie
wird bis in die einzelnen Suchschritte weitergereicht. Die Prüfung erfolgt
kooperativ. Ein bereits laufender Arbeitsschritt kann die Grenze überschreiten.
Nach einer solchen Überschreitung wird kein Ergebnis zurückgegeben.

## Versuchsaufbau

Das Portfolio enthält fünf vorab festgelegte Programme in dieser Reihenfolge.

1. [Polynom](polynomial.rsearch)
2. [Partition](partition.rsearch)
3. [Struktursuche](structure.rsearch)
4. [Struktursuche und erneute Struktursuche auf Residuen](res_structure.rsearch)
5. [Struktursuche und Partition auf Residuen](res_partition.rsearch)

Die feste Referenz ist das Polynom. Im
[vorigen Vergleich](../typed-search/README.md) erzielte es auf synthetischen
Aufgaben einen Median von 0,1276 und schlug die zweifache Struktursuche
68-mal.

Pro Vergleich gibt es 100 neue synthetische Aufgaben. Der
[Generator](trial.py) verwendet getrennte Zufallsströme für Parameter,
Trainingsdaten und Prüfzeilen. Die beiden Stichproben verwenden die Nummern
0–99 und 200–299. Pro Stichprobe sind es je 20 Aufgaben für fünf bekannte
Funktionsfamilien und je 25 Aufgaben für vier additive Rauschstärken mit
Standardabweichungen 0, 0,02, 0,1 und 0,3. Jede Aufgabe hat zwei Eingänge,
64 Trainingspunkte und 32 unabhängige Prüfpunkte.

Der [Java-Treiber](SelectionTrial.java) bekommt die Trainingsdaten und
ausschließlich die Eingabespalten der äußeren Prüfung. Der Generator erzeugt
die äußeren Zielwerte erst bei der Auswertung nach allen drei Durchgängen.
Die Kennzahl je Aufgabe ist der RMSE auf den 32 Prüfzeilen geteilt durch
die Standardabweichung der 64 Trainingszielwerte. Eine absolute Differenz
bis einschließlich $10^{-8}$ gilt als Gleichstand. Die Mehrfachmessungen
prüfen die Wiederholbarkeit. Sie zählen als ein Fall pro Aufgabe.

### Fester Plan und automatische Wahl mit gleicher Obergrenze

Das feste Polynom passt sich einmal an alle 64 Zeilen an. Die automatische
Wahl passt jeden Plan an die ersten 48 Zeilen an, wertet ihn auf den letzten
16 aus und führt genau den gewählten Plan erneut auf allen 64 Zeilen aus.
In 59 Fällen gewinnt das Polynom, 14-mal die Partition, 13-mal die erneute
Struktursuche und 14-mal die Partition auf Residuen.

| Familie | Median Polynom | Median Wahl | Besser / gleich / schlechter |
| --- | ---: | ---: | ---: |
| Kubisches Polynom | 0,05013 | 0,05013 | 0 / 18 / 2 |
| Welle | 0,05153 | 0,05153 | 2 / 16 / 2 |
| Sprünge | 0,36135 | 0,31069 | 13 / 4 / 3 |
| Gedämpfter Sinus | 0,29760 | 0,30696 | 3 / 11 / 6 |
| Knick | 0,16291 | 0,18859 | 4 / 10 / 6 |
| **Alle** | **0,17009** | **0,16291** | **22 / 59 / 19** |

Im Mittel sinkt der normierte Fehler von 0,26129 auf 0,23637.
Die Prozess-CPU in den drei JVMs beträgt 0,16 / 0,17 / 0,25 Sekunden
für den festen Plan und 1,80 / 2,00 / 1,83 Sekunden für die Auswahl.
Insgesamt sind das 0,58 und 5,63 Sekunden. Die höchsten Einzelwerte
betragen 10 und 150 Millisekunden. [Alle Aufgaben](measurements.csv)

### Zwei Rangfolgen mit identischer Arbeit

Der Kontrollversuch verwendet eine neue Stichprobe. Für jeden der fünf
Pläne werden dieselben auf 48 Zeilen angepassten Formeln sowohl auf diesen
48 Zeilen als auch auf den 16 inneren Prüfzeilen bewertet. Beide
Entscheidungen stehen fest, bevor die fünf Pläne erneut mit allen 64
Trainingszeilen ausgeführt werden. Danach entstehen die Prognosen aller
fünf Pläne. Beide Vergleichsseiten verwenden diesen gemeinsam berechneten
Bestand und tragen die vollen Kosten aller Schritte. Nur das Kriterium
für die Auswahl unterscheidet sich.

| Familie | Median Wahl nach Anpassung | Median Wahl nach innerer Prüfung | Besser / gleich / schlechter |
| --- | ---: | ---: | ---: |
| Kubisches Polynom | 0,41307 | 0,02759 | 20 / 0 / 0 |
| Welle | 0,36507 | 0,06582 | 18 / 0 / 2 |
| Sprünge | 0,28954 | 0,28035 | 3 / 10 / 7 |
| Gedämpfter Sinus | 0,53460 | 0,38909 | 15 / 2 / 3 |
| Knick | 0,33308 | 0,20079 | 16 / 3 / 1 |
| **Alle** | **0,38161** | **0,20689** | **72 / 15 / 13** |

Der mittlere normierte Fehler sinkt von 0,42282 auf 0,26359. Bei Aufgabe
288 steigt er von 0,85616 auf 1,57758. Die gemeinsame Prozess-CPU beträgt
2,86 / 2,79 / 2,92 Sekunden, insgesamt 8,57 Sekunden mit höchstens
100 Millisekunden pro Aufgabe. Die beiden Zeitspalten in den
[Einzelmessungen](matched.csv) enthalten denselben Messwert. Die Zeit
wird nur einmal verbraucht. Der Vergleich zeigt das Risiko der Auswahl
nach Anpassungsfehler. Ein Vorteil bei gleichem Verbrauch gegenüber einer
gut abgestimmten festen Strategie oder auf realen Messdaten bleibt offen.

## Reproduktion

Der lokale Lauf verwendete Linux, Temurin 25.0.5, Python 3.12 und NumPy 2.3.5.
Beide Varianten haben je Aufgabe eine Obergrenze von 4.000 ms Prozess-CPU
einschließlich der abschließenden Prognosen und 1.500 ms pro Suchoperation.
Die Messung verwendet einen CPU-Kern und 710 MiB Java-Heap. Sie umfasst
vorkompilierte Programme ohne Dateizugriff innerhalb der Zeitmessung.
Der Prozesstimer hatte hier eine Auflösung von 10 ms. Einzelne gemessene
Nullen können daher kurze Berechnungen enthalten.

Je Versuch laufen drei getrennte JVMs in verschiedener Aufgabenreihenfolge,
jeweils nach fünf separaten Aufwärmaufgaben. Beim ersten Vergleich wechselt
die Startposition der Varianten. Die Auswertung prüft vollständige Paarung,
endliche Werte, Budgetgrenzen und die exakte Wiederholbarkeit von Prognosen
und inneren Fehlern. Sie vergleicht auch die gewählten Indizes mit den
gespeicherten Fehlerminima.

`CP` enthält den absoluten Klassenpfad des gebauten mathematischen Moduls
und seiner Abhängigkeiten. `FIRST_CPU` wählt bei Bedarf einen anderen
freigegebenen Kern als 0. Aus dem Wurzelverzeichnis des Projekts werden
zwei leere Arbeitsverzeichnisse verwendet.

```bash
script="$PWD/research/benchmarks/script-selection/reproduce.sh"
mkdir fixed-run matched-run
(cd fixed-run && bash "$script")
(cd matched-run && bash "$script" matched)
```

[Prüfsummen](protocol.sha256) binden den gemeinsamen Treiber, die fünf
Pläne und die Hilfsfunktionen. Nach der ersten Messung wurde der Treiber
um die Kontrolle mit identischer Arbeit erweitert. Die erneute Auswertung
der ursprünglichen Prognosen mit diesem Treiber ergab eine bytegleiche
`measurements.csv`. Die vollständige ursprüngliche Messreihe bleibt erhalten.
