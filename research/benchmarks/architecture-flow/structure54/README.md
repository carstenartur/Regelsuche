# Strukturtreue Auswahl auf 54 Messreihen

**Drei der 51 Niederlagen werden zu Siegen.** Beide bisherigen Siege und der Gleichstand bleiben erhalten. Gegen die jeweils beste Referenz stehen damit fünf Siege, ein Gleichstand und 48 Niederlagen. Die alte Regel auf denselben Archiven reproduziert alle 54 früheren Stufennamen und alle äußeren Fehler innerhalb der Toleranz.

[Alle 54 Ergebnisse](results.csv) · [Vorheriger Versuch](../graph54/README.md)

| Messreihe | Fehler vorher | Fehler jetzt | Beste Referenz | Übergang |
|---|---:|---:|---:|---|
| Pima.tr | 0,83052 | 0,78420 | 0,80163 | structure → structure |
| cabbages | 1,12547 | 0,88839 | 0,89484 | combine/4 → layer/1 |
| quine | 1,41844 | 1,07644 | 1,08656 | menu/7 → structure |

Im direkten Vergleich mit der bisherigen Auswahl sinkt der Fehler 15-mal, bleibt 19-mal gleich und steigt 20-mal. Der Median sinkt von 0,66909 auf 0,65126. Gegen CatBoost gewinnt Regelsuche 25-mal und verliert 29-mal, gegen Extra Trees steht es 27 zu 27. Die Messung rechtfertigt keine pauschale Umstellung aller Vorhersagewege.

## Warum die Ergebnisse auseinandergehen

- Bei Pima.tr lieferte allein die Stufe structure 317 durchgängig vorhandene Strukturen. Die frühere Vorauswahl reduzierte diese Stufe je Durchlauf auf eine Formel. Das getrennte Bewerten ermöglicht hier einen Sieg unter demselben Stufennamen.
- Bei poisons lieferte power/all5 vier verschiedene Strukturen in den drei inneren Suchen und der abschließenden Anpassung. Der neue Fehler fällt von 0,92013 auf 0,60296. LightGBM erreicht 0,25956.
- Auf 19 Tabellen bleibt aus der zuvor gewählten Stufe keine durchgängige Struktur übrig. Der Wechsel hilft siebenmal und schadet zwölfmal. Auf den übrigen 35 Tabellen sind es acht Verbesserungen, acht Verschlechterungen und 19 Gleichstände.
- In zwölf Fällen sinkt die innere Fehlerquadratsumme um mehr als 1e-8 und der äußere Fehler steigt dennoch. Bei oats sinkt sie von 46.811 auf 31.277, der äußere Fehler steigt von 0,85555 auf 1,14792. Ein stabiler Aufbau allein verhindert keine Überanpassung bei der Auswahl unter vielen Formeln.

Über alle Aufgaben sind 12.541 Kombinationen aus Stufe und Struktur wählbar. Bei 34.551 fehlt mindestens eine innere Falte. Weitere 657 sind innen vollständig und fehlen erst im abschließenden Fit. Ein Kandidat bei Cushings scheitert an nicht endlichen Werten. Undurchsichtige Ausdrücke traten nicht auf. Die Zählung umfasst auch Strukturen, die erstmals beim abschließenden Fit vorkamen.

## Was genau bleibt erhalten?

`flow.validateStructures(x, y, library)` ist die Vorhersagevariante zum beschreibenden `flow.fit`. Der [Versuch](StableProbe.java) ruft dieselbe Auswahl mit einem zusätzlichen Beobachter für die alte Vergleichsregel auf. Die bisherige Stufenwahl aus [#1874](../graph54/ValidationProbe.java) war ein Versuch. Der separate Schnellweg `library.predictModel` bleibt beim kleinen Menü.

1. Identische Eingabevektoren bleiben zusammen. Jede der inneren Suchen erhält nur ihre Trainingszeilen. Die abschließende Suche passt auf allen 4.524 Trainingszeilen über die 54 Aufgaben hinweg an. Pro Aufgabe gilt dasselbe [Suchprogramm](../graph54/ArchiveProbe.java) wie zuvor.
2. Zu jedem Stufennamen gehören jetzt beliebig viele Strukturen. Der Schlüssel enthält den geordneten Operatorbaum, die Eingabespalten und die Bitmuster direkt eingesetzter Exponenten. Alle übrigen Zahlenblätter gelten als anpassbare Parameter, auch Schwellen und Skalierungswerte. Die Sprache unterscheidet dort nicht durchgängig zwischen festen und geschätzten Zahlen. Geteilte Teilausdrücke werden ohne Ausrollen verglichen. Lokale Nummern gelten nur innerhalb einer Aufgabe.
3. Das Menü behält Multiplikationen mit Gewichten null und eins bei. Bei mehreren Formeln derselben Stufe und Struktur entscheidet zuerst der Trainingsfehler, dann die exakte Größe, dann die Reihenfolge. Die inneren Validierungswerte entscheiden erst zwischen den verbleibenden Kandidaten.
4. Eine Struktur muss in allen inneren Durchläufen und im abschließenden Fit vorliegen. Die Auswahl erzwingt diese Übereinstimmung durch Filtern. Sie kann eine fehlende Struktur noch nicht in einer anderen Falte nachbauen. Bei endlichen Fehlern gewinnt die niedrigste Summe der Fehlerquadratsummen. Bei Gleichstand bleibt die erste Option erhalten. Die Einzelwerte und der Ausschlussgrund sind für jeden Schlüssel abrufbar.
5. Die alte Regel erhält dieselben Sucharchive. Sie wählt pro Stufe nur den besten Trainingsfit und kann dadurch über die Durchläufe verschiedene Strukturen zusammenfassen. Ihre Menüauswahl läuft unverändert. Erst nach beiden Entscheidungen liest Java die äußeren Eingaben. Ausschließlich [score.py](score.py) liest die 1.216 äußeren Zielwerte.

## Rechenbudget und Vergleich

Je Aufgabe ein Kern, 710 MiB Java-Heap, Serial GC und 34 Prozess-CPU-Sekunden für die Suche. Bei 53 Tabellen sind das drei innere Läufe und eine abschließende Suche mit je 8,5 Sekunden. PlantGrowth hat nur zwei Trainingsgruppen. Hier ergeben sich drei Fristen zu je 11,333 Sekunden. Der gesamte Prozess verbrauchte 3,435 Sekunden und blieb damit bereits unter einer einzigen alten Suchfrist. Die höchste gemessene Prozesszeit aller Tabellen betrug 32,529 Sekunden. Die gemeinsame Obergrenze von 45 Prozess-CPU-Sekunden umfasst hier beide Auswahlregeln, alle Suchläufe, JVM-Start und Export. Das Auswertungsskript prüft die tatsächliche CPU-Zeit aus wait4. Die Suchfristen allein begrenzen den Aufwand für die Auswertung nicht. Zeitabhängige Suchen können bei Wiederholung andere Kandidaten erzeugen.

Die Spalten `previous`, `paired` und `stable` bezeichnen den [eingefrorenen Vergleich](../graph54/validation.csv), die alte Regel auf den neuen Archiven und die neue Auswahl. Die [Referenzergebnisse](../transfer54/forecast.csv) bleiben unverändert. Die jeweils beste von neun Methoden und dem Mittelwert wird nachträglich je Tabelle bestimmt. Das ist eine anspruchsvollere Referenz als ein einzelnes vorab gewähltes Verfahren. Fehlermaß ist der RMSE geteilt durch die Standardabweichung der Trainingszielwerte, Gleichstand bis 1e-8. Die [Aufteilung](../transfer54/README.md) ist bekannt. Dieser Versuch liefert keine unabhängige Bestätigung auf neuen Aufgaben.

## Wiederholung

Für eine erneute Auswertung im entpackten Nachweisverzeichnis `python3 /absoluter/Pfad/zu/structure54/score.py` ausführen. Für eine neue Suche in einem leeren Verzeichnis `EVIDENCE` auf das entpackte Verzeichnis und `CP` auf den absoluten Java-Klassenpfad dieses Standes samt Abhängigkeiten setzen. Dann mit JDK 25, Python, NumPy und Linux `bash /absoluter/Pfad/zu/structure54/reproduce.sh` aufrufen. Bei Bedarf mit `FIRST_CPU` einen zugelassenen logischen Kern wählen. Der ursprüngliche Lauf verteilte unabhängige Aufgaben auf drei Kerne mit je einem Prozess pro Kern.
