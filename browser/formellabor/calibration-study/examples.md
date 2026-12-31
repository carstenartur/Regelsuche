# Zwei zusätzliche Plausibilitätsprüfungen

Diese Beispiele gehören zu einer eigenen explorativen Auswertung. Sie gehen
weder in die Zahl der [30 Temperaturfühler](README.md) noch in deren
Fehlerstatistik ein. Geprüft wird die Abbildung von X auf Y wie in der
jeweiligen Quelle. Die gewählten Toleranzen dienen nur diesem Vergleich.

## NIST-Lastzelle Nr. 32066

Das [NIST/SEMATECH-Handbuch, Abschnitt 2.3.6.5.1](https://itl.nist.gov/div898/handbook/mpc/section3/mpc3651.htm)
nennt elf bekannte Lasten X mit je drei Messungen Y. Gesucht ist hier
die Antwort der Lastzelle bei einer ausgelassenen Last. Die Fehler sind
in Einheiten der Spalte Y angegeben.

Jede Stufe wird einmal mit allen drei Wiederholungen verdeckt. Von den zehn
verbleibenden Stufen dienen die fünfte und zehnte zur Auswahl. So entstehen
24 Zeilen für die Anpassung und sechs für die Auswahl. Die höchste verbleibende
Stufe liegt dabei stets außerhalb des Anpassungsbereichs. Die freie Suche
bewertet alle sechs Auswahlzeilen. Die Kalibrierung meldet die drei äußeren
Auswahlzeilen und bewertet nur die drei inneren. Sie verlangt einen
monoton steigenden oder konstanten Verlauf und verwendet ±0,0001 als
absolute Toleranz.

Die erste, zehnte und elfte Teststufe würden eine Extrapolation erfordern.
Alle Verfahren lassen diese Stufen aus. Damit bleiben **8 von 11 Stufen
und 24 von 33 Messungen**. Pro Stufe wird eine Prognose mit allen drei
Einzelmessungen verglichen.

| Verfahren | RMSE | Größter absoluter Fehler | Fehler > 0,0001 |
| --- | ---: | ---: | ---: |
| Freie Browser-Suche | 0,00004354 | 0,00009289 | 0/24 |
| Lineare Tabelle | 0,00005594 | 0,00014000 | 3/24 |
| Logarithmische Tabelle | 0,03154958 | 0,05372645 | 24/24 |
| Automatische Kalibrierung | 0,00004383 | 0,00014000 | 1/24 |

Die freie Suche erzielt den kleinsten RMSE und hält die Toleranz bei allen
24 Messungen ein. Die Kalibrierung wählt fünfmal eine Parabel und dreimal
eine lineare Tabelle. Aus acht geprüften Laststufen lässt sich kein
allgemeiner Vorteil ableiten.

## Pirani-Beispiel

Die [Projektbeschreibung Nr. 35137647 auf Freelancer](https://www.freelancer.com/projects/engineering/calibration-curve-formula-required-35137647)
enthält 23 Wertepaare. Herkunft, Einheiten und Messunsicherheit sind
unzureichend belegt. Die Zahlen dienen als Beispiel für eine stark
gekrümmte Kennlinie mit positivem Zielwert über mehrere Größenordnungen
im Testbereich. Sie erlauben keine Aussage zur Genauigkeit eines Geräts.

Jede der **21 inneren Stufen** dient einmal als Test. Die beiden Enden
bleiben im Fit. Von den 22 übrigen Paaren dienen 18 zur Anpassung und
vier zur Auswahl. Alle 21 Teststufen liegen im gemeinsamen Bereich.
Die Kalibrierung verlangt nichtnegative, monoton nicht fallende Werte
und verwendet ±10 % als relative Toleranz. Die Prozentangaben beziehen
sich auf den Betrag der Abweichung geteilt durch den jeweiligen positiven
Zielwert. Der RMSE bleibt in Einheiten von Y.

| Verfahren | Median des relativen Fehlers | Fehler > 10 % | Fehler ≥ 100 % | RMSE |
| --- | ---: | ---: | ---: | ---: |
| Freie Browser-Suche | 7.404,86 % | 21/21 | 17/21 | 33,5981 |
| Lineare Tabelle | 14,59 % | 12/21 | 1/21 | 47,4251 |
| Logarithmische Tabelle | 13,51 % | 14/21 | 0/21 | 9,5055 |
| Automatische Kalibrierung | 13,51 % | 14/21 | 0/21 | 9,5055 |

Die Kalibrierung wählt in allen Durchgängen die adaptive logarithmische
Tabelle. Ihr größter relativer Fehler beträgt wie bei der einfachen
logarithmischen Tabelle 40,94 %. Gegenüber der freien Suche sinkt der
typische relative Fehler erheblich. Die einfache lineare Tabelle hält
die 10-%-Toleranz an zwei weiteren Punkten ein, hat aber einen deutlich
größeren RMSE. Keines der Verfahren hält die Toleranz durchgehend ein.

## Lokal nachprüfen

1. Im Ordner `browser/formellabor/target` zwei lokale JSON-Dateien anlegen.
   Jede Datei enthält ein Array numerischer Paare `[x,y]` in der Reihenfolge
   der Quelle, ohne Überschrift. Für `nist.json` die 33 Zeilen der NIST-Tabelle
   einschließlich aller Wiederholungen verwenden. Für `pirani.json` jeweils die
   gleich positionierten Einträge der X- und Y-Listen verbinden. Bei den
   Y-Werten Tausenderpunkte entfernen und Dezimalkommas durch Punkte ersetzen.
   Das Skript prüft die SHA-256-Summen nach Einlesen und erneuter JSON-Ausgabe.
   Die Originaldaten werden weder mitgeliefert noch automatisch abgerufen.
2. Unter Linux mit Node.js 24.24 im Verzeichnis `browser/formellabor/calibration-study`
   starten. Bei Bedarf die Nummer eines verfügbaren CPU-Kerns einsetzen.

```sh
taskset -c 4 node --single-threaded check-examples.cjs ../target/nist.json ../target/pirani.json
```

[Das Skript](check-examples.cjs) verschiebt die verdeckten Zeilen ans Ende
und ruft `partition(all, test.length, false)` auf. Jede fünfte verbleibende
X-Stufe geht vollständig in die Auswahl. Die Testzielwerte werden erst
zur Fehlerrechnung verwendet. Bei den beiden festen Tabellen werden
Wiederholungen im Fit pro X gemittelt. Die Interpolation ist linear in Y
oder linear in log(Y) zwischen positiven Stützwerten, sonst linear in Y.

Nach drei synthetischen Aufwärmläufen gilt je Verfahren und Teststufe
ein Versuch mit höchstens 1.500 ms CPU-Zeit des ausführenden Threads für
Anpassung, Auswahl und Prognose zusammen. Die Reihenfolge der Verfahren
wechselt. `maxCpuUs` zeigt die höchste gemessene CPU-Zeit in Mikrosekunden.
Null kennzeichnet Laufzeiten unter der Auflösung der Uhr. `ok`, `timeout`
und `missing` zählen Stufen im Bereich. Die Fehlermaße verwenden nur
Stufen mit gültiger Prognose aller vier Verfahren. `n` zählt die zugehörigen
Einzelwerte. In diesem Lauf gab es im Bereich weder Budgetüberschreitungen
noch fehlende Prognosen.
