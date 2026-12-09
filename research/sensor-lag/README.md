# Zeitversatz aus einer unabhängigen Kalibrierung

Zwei Sensoren können dasselbe Ereignis zeitversetzt sehen. Der
[SDK-Aufruf](../../java-discovery-sdk.md#zeitversatz-zwischen-zwei-messkanälen-bestimmen)
schätzt einen konstanten Versatz aus einem getrennten Zeitfenster. Erst danach
werden kurze Ereignisse verglichen. Eine Schätzung aus dem zu bestätigenden
Impuls selbst würde die Prüfung entwerten.

## Messungen an zwölf Aufnahmen

Die [MIT-BIH-Datenbank](https://physionet.org/content/mitdb/1.0.0/) enthält
zwei gleichzeitig aufgezeichnete Messkanäle pro Aufnahme. Ihre Signalformen und
ihr ursprünglicher Versatz sind nicht identisch. Wir prüfen, wie genau sich
eine **zusätzlich eingebrachte Verschiebung** wiederfinden lässt. Eine Aussage
über den absoluten Laufzeitunterschied oder medizinische Eigenschaften ist damit
nicht möglich. Datenquelle, Lizenz und Prüfsummen stehen im [Protokoll](real/protocol.md).

Jede Gruppe umfasst sechs Aufnahmen mit je zwölf getrennten Fenstern à fünf
Sekunden. Ein Treffer hat höchstens einen Abtastschritt Fehler (etwa 2,78 ms).
Jede Tabellenzelle zeigt Treffer von 72 möglichen, einschließlich der Fenster,
in denen das Verfahren keine Schätzung liefert. Die Vergleichsmethode maximiert
die absolute Pearson-Korrelation auf den jeweils überlappenden Messwerten.

| Eingaben | Erste Gruppe, Pearson | Erste Gruppe, Regelsuche | Weitere Gruppe, Pearson | Weitere Gruppe, Regelsuche |
| --- | ---: | ---: | ---: | ---: |
| Verschobene Kopie | 72 | 72 | 72 | 72 |
| Kopie mit zusätzlichen Störspitzen | 60 | 71 | 46 | 69 |
| Verschiedene Kanäle | 65 | 48 | 68 | 45 |
| Verschiedene Kanäle mit zusätzlichen Störspitzen | 40 | 34 | 25 | 23 |

Bei verschiedenen Kanälen wird der geschätzte ursprüngliche Versatz desselben
Fensters abgezogen. Dafür müssen beide Schätzungen vorliegen. In der zweiten
Gruppe lieferte Regelsuche ohne Zusatzstörung 50 Werte für die verschobenen
Paare. 45 davon hatten auch einen Ausgangswert. Alle 45 waren innerhalb der
Toleranz. Bei unabhängigen Aufnahmen gab Regelsuche in beiden Gruppen zusammen
keinen von 144 möglichen Werten aus. Pearson liefert konstruktionsbedingt immer
einen Wert. Der Vergleich zeigt den Preis der vorsichtigen Entscheidung.
Er belegt keinen generellen Vorsprung vor Verfahren mit eigener Ablehnungsregel.

Nach der [ersten Gruppe](real/summary.tsv) wurde die Regel für mäßige Korrelation
ergänzt. Auf [sechs weiteren Aufnahmen](real/replication/protocol.md) stieg
dadurch die Trefferzahl bei unterschiedlichen Kanälen von 36 auf 45, mit
Störspitzen von 14 auf 23, jeweils von 72. Die [vollständige Tabelle](real/replication/comparison.tsv)
enthält beide Varianten und den einfachen Vergleich. Die Fenster stammen aus
denselben wenigen Aufnahmen und sind keine unabhängigen Versuche an 72 Geräten.

## Wirkung auf die Formelanpassung

Das [synthetische Experiment](synthetic/protocol.md) trennt Kalibrierung und
Ereignisdaten. In 72 von 72 auswertbaren Kalibrierungen lag der Fehler unter
0,001 Zeiteinheiten (vorgegebene Toleranz 0,01). In 48 Kontrollen mit flachen,
periodischen, unabhängigen oder zu weit verschobenen Signalen blieb die
Schätzung leer. Diese Auswahl garantiert keine fehlerfreie Ablehnung anderer Signale.

Auf 120 getrennten Aufgaben mit echtem verzögertem Impuls sank der mediane
Vorhersagefehler (RMSE auf 512 neuen Zeitpunkten je Aufgabe) von 0,12143
auf 0,002835. In allen 60 Fällen, in denen beide Sensoren denselben Fehler
enthielten, wurde er ebenfalls bestätigt. Dadurch stieg der Fehler gegenüber
der Prüfung ohne Versatz. Diese Gegenprobe verwendet bewusst dieselben
Beobachtungen mit anderer Ursache. Über alle 288 Aufgaben der 72 gültigen
Kalibrierungen ergaben sich 120 Verbesserungen, 108 Gleichstände und 60
Verschlechterungen. Kalibrierungen werden für mehrere Aufgaben wiederverwendet.

## Verfahren und Grenzen

1. Messwerte nach Zeit sortieren, Amplituden mit einer Zweierpotenz skalieren
   und zentrieren. Die gröbere der beiden typischen Schrittweiten bestimmt das
   gemeinsame Raster. Lücken von mehr als vier typischen Schritten des jeweiligen
   Kanals bleiben offen. Maximal 131 072 Rasterpunkte pro Kanal.
2. Spitzen robust begrenzen und lineare Trends entfernen. Die FFT berechnet
   mit Nullauffüllung die Summen für eine lineare Kreuzkorrelation. Masken
   schließen Lücken bei Paarzahl, Mittelwert und Varianz aus.
3. Je Versatz mindestens 32 gültige Paare und 60 Prozent der kürzeren
   Rasterlänge verlangen. Das lokale Maximum des Korrelationsbetrags braucht
   gültige Nachbarn auf beiden Seiten und mindestens 0,04 Abstand zum nächsten
   konkurrierenden Maximum. Unter 0,30 entfällt die Schätzung. Unter 0,55 müssen
   beide Hälften dasselbe Vorzeichen und einen Versatz innerhalb zweier
   Rasterschritte ergeben. Eine Parabel verfeinert den Versatz zwischen Rasterpunkten.
4. Eine Schätzung außerhalb der vorgegebenen Grenze entfällt. Sehr kurze
   Fenster und Spitzen genau an der Grenze können deshalb ohne Ergebnis
   bleiben. Die Schwellen sind Heuristiken. Auch zufällige Übereinstimmungen
   sind möglich. Eine Kalibrierung gilt nur bei stabilem Zeitversatz.

## Reproduktion

Vom Repository-Stamm mit Java 25, Maven, Bash, Python 3.10+, curl und GNU
coreutils ausführen. Die beiden letzten Aufrufe laden die Quelldateien von
PhysioNet und prüfen die SHA-256-Werte. Im Repository liegen keine Rohaufnahmen.

```bash
mvn -pl regelsuche-discovery-sdk -am -DskipTests compile
study=docs/research/sensor-lag
out=$(mktemp -d)
bash "$study/synthetic/reproduce.sh" "$PWD" "$out/synthetic"
bash "$study/real/reproduce.sh" "$PWD" "$out/real"
bash "$study/real/replication/reproduce.sh" "$PWD" "$out/replication"
```

Die Skripte prüfen die festgelegten Versuchsdateien und vergleichen die
Ergebnisse mit den hinterlegten Tabellen bzw. dem [synthetischen Einzelnachweis](synthetic/evidence.zip).
Die ZIP-Datei enthält nur generierte Daten. Ein bitgenauer Vergleich kann auf
anderen Plattformen bereits bei Rundungsunterschieden fehlschlagen.
