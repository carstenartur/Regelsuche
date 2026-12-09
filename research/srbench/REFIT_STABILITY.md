# Wie stabil ist die Formel nach dem letzten Fit?

**9. Dezember 2026.** Die optionale Auswahl `robust/cv_stable` fängt den
Vineyard-Ausreißer bei Seed 8 ab. Der Median ändert sich nicht. Bei Seed 10
wird die Vorhersage schlechter. Auf 26 weiteren Zeilen derselben Messreihe
erreichen beide CV-Varianten das Ergebnis der linearen Regression und liegen
knapp hinter PySR. Deshalb bleibt `joint/parsimonious` der Standard.

## Warum die erneute Anpassung wichtig ist

Die [wiederholte Kreuzvalidierung](CROSS_VALIDATION.md) bewertet eine
Auswahlregel. Die anschließende Suche auf allen Trainingsdaten kann eine
andere Formel liefern als die sechs inneren Suchen. Bei Seed 8 gewann
`bounded` mit einem internen MSE von 5,4984 gegen 6,2885 für die lineare
Regression. Erst die endgültige Formel enthielt einen großen exponentiellen
Term. Dieser sagte bei (1, 5) einen Wert von −31,895 statt 9,5 voraus.

Das neue Verfahren behält die Teilmodelle jeder Regel. Pro Regel prüft es
den vollständigen Fit auf allen Trainingszeilen und auf künstlichen
Randpunkten. Für jede Spalte verschiebt es jedes beobachtete Minimum und
Maximum um eine halbe Spannweite nach außen. Alle anderen Werte der Zeile
bleiben gleich. Konstante Spalten werden übersprungen. Auf einer Seite von
null liegende Daten werden höchstens bis zur halben Entfernung von null
verschoben, wenn die Verschiebung in Richtung null führt.

An jedem Prüfpunkt muss die endgültige Vorhersage endlich sein. Mindestens
vier der sechs Teilmodelle derselben Regel müssen innerhalb einer
Trainingszielspannweite liegen. Die numerische Untergrenze ist 32 ULP des
größten absoluten Trainingszielwerts. Die Regel mit dem kleinsten internen
Fehler unter den verbliebenen Regeln gewinnt. Auch OLS muss bestehen. Bei
leerer Auswahl enthält sich das Verfahren. Die ursprünglichen MSE bleiben
erhalten. Keine Prüfung verwendet Testeingaben, Testziele oder Datensatznamen.

Die Prüfung beschreibt eine Heuristik für kontinuierliche Merkmale. Ein
beobachtetes Vorzeichen beweist keine physikalische Grenze. Bei diskreten
Merkmalen können künstliche Punkte unzulässig sein. Gemeinsam falsche
Teilmodelle und Polstellen zwischen den Prüfstellen bleiben möglich.

## Vineyard

| Seed | CV vorher | CV mit Prüfung | Beobachtung |
| ---: | ---: | ---: | --- |
| 42 | 0,8084 | 0,8084 | Robuste Wechselwirkung statt der ursprünglichen Polstelle |
| 137 | −2,1772 | −2,1772 | OLS bleibt schwach |
| 2026 | 0,5946 | 0,5946 | Keine Änderung |
| 8 | −24,7846 | −0,1235 | Alle vier symbolischen Regeln scheiden aus, OLS gewinnt |
| 10 | −0,4022 | −1,3308 | Die nächste zulässige Regel `relative` verschlechtert das Ergebnis |
| 11 | 0,0452 | 0,0677 | OLS verbessert das Ergebnis leicht |
| 19 | −21,8833 | −21,8833 | Beide Verfahren wählen OLS |

Im getrennten 45-Sekunden-Lauf über 20 Aufteilungen erzielt die neue
Auswahl gegenüber `robust/cv` zwei Siege, 17 Gleichstände und eine
Niederlage. Gegen den bisherigen Standard beträgt die Bilanz 13/2/5,
gegen OLS 1/17/2. Als Gleichstand gilt |ΔR²| ≤ 10⁻⁹.

Bei Seed 8 sinkt der MAE von 12,6230 auf 3,6910. Über die Seeds 0 bis 19
bleiben Median-R² 0,5942 und medianer MAE 2,1652 gleich. Die neue Regel
wählt 17-mal OLS. Das niedrigste R² steigt von −24,7846 auf −21,8833.
Auf den übrigen 30 Aufteilungen der zehn Tabellen bleibt das R² gleich.
Die [50 korrespondierenden Modellvergleiche](refit-replay.csv) stammen
aus einer vollständigen Nachrechnung ohne Zeitgrenze. Dabei wurden alle
100 Fits neu berechnet. Die 93 im ersten zeitbegrenzten Versuch vorhandenen
CV-Ergebnisse stimmen mit der Nachrechnung bis auf 1,1 × 10⁻¹⁴ im R² überein.

### 26 weitere Vineyard-Beobachtungen

Die vollständige [PMLB-Tabelle](https://github.com/EpistasisLab/pmlb/tree/7c1f4bdc00136dc2e55c87fa6b8ba6e8af6d1a68/datasets/192_vineyard)
enthält 52 Zeilen. Alle 20 Zeilen des CAVA-Beispiels wurden mit identischen
Eingaben und Zielwerten in ihrer bisherigen Reihenfolge zum Lernen verwendet.
Sechs weitere Zeilen haben ein bereits beobachtetes Eingabepaar. Der Test
schließt sie unabhängig vom Zielwert aus. Die übrigen 26 Zeilen stammen aus
demselben Weinberg. Die Eingabepaare sind gegenüber dem Training neu.

| Verfahren | Test-R² | MAE |
| --- | ---: | ---: |
| joint/parsimonious | 0,4304 | 2,8867 |
| robust/cv | 0,5031 | 2,7130 |
| robust/cv_stable | 0,5031 | 2,7130 |
| Lineare Regression | 0,5031 | 2,7130 |
| PySR | 0,5202 | 2,6462 |

Die Verbesserung gegenüber dem Standard geht hier vollständig auf die
lineare Alternative zurück. Alle Verfahren hatten 90 Sekunden und einen Kern.

## Gegenprobe und Übertragbarkeit

Die [erste Fassung](https://github.com/carstenartur/Regelsuche/commit/eebdb7a49fba1fbbe0f0a55b6bbb321722515eab)
verschob die Extremwerte unabhängig vom Vorzeichen. Sie verwarf bei Schechter
drei brauchbare Modelle. Negative künstliche Leuchtkräfte führten etwa bei
`log(L)` zu undefinierten Werten. Die Begrenzung auf die beobachtete Seite
von null erhält die drei R²-Werte 0,9926, 0,9617 und 0,9974. Diese Korrektur
entstand nach Sichtung der Ergebnisse. Der erste Versuch mit Schechter ist
damit Teil der Entwicklung.

Zum Zehnerpanel gehören die sechs bisherigen Tabellen sowie vier weitere
[PMLB-Datensätze](https://github.com/EpistasisLab/pmlb/tree/7c1f4bdc00136dc2e55c87fa6b8ba6e8af6d1a68/datasets).
Geyser enthält 222 Zeilen. Die Tabellen Hubble, Leavitt und Schechter
stammen laut PMLB-Metadaten aus der PySR-Veröffentlichung. Schechter ist
synthetisch. Die drei Tabellen sind deshalb keine von PySR unabhängige
Stichprobe.

Nach Festlegung der Prüfung wurden `690_visualizing_galaxy` und
`nikuradse_2` zusätzlich mit den Seeds 42, 137 und 2026 getestet.
Beide CV-Varianten erzielen auf allen sechs Aufteilungen dieselben R²-Werte.
Gegenüber dem Standard ergeben sich zwei Siege, zwei Gleichstände und
zwei Niederlagen. OLS wird sechsmal übertroffen. PySR war für diese
zusätzlichen sechs Bestätigungsfälle nicht eingeplant.

## PySR und Laufzeitgrenzen

Im direkten 90-Sekunden-Vergleich auf dem Zehnerpanel hat Regelsuche bei
15 der 24 beidseitig abgeschlossenen Paare das höhere R², PySR bei neun.
Die sechs Zeitüberschreitungen von PySR entfallen auf Shear Flow und
Elusage. Ein separater Lauf beider Verfahren auf allen sechs betroffenen
Aufteilungen ergab vier Siege für Regelsuche und zwei für PySR. Die
Wiederholung ersetzt keine Zeitüberschreitung. Überlappende Aufteilungen
und wiederholte Datensätze erlauben keine Aussage über eine allgemeine
Rangfolge oder einen offiziellen Wettbewerb. Von den zwölf Paaren auf den
vier zusätzlich aufgenommenen PMLB-Tabellen gewinnt Regelsuche sieben
und PySR fünf. Alle zwölf wurden innerhalb der Frist gemessen.

| Reihe | Versuche | Gewertet | Zeitüberschreitungen |
| --- | ---: | ---: | ---: |
| Erste Fassung, drei Reihen | 302 | 278 | 24 |
| Vorzeichenerhaltend, Vineyard und Zehnerpanel, 45 s | 170 | 163 | 7 |
| Getrennte vollständige Wiederholung von Vineyard und Zehnerpanel, 45 s | 170 | 170 | 0 |
| Direktvergleich mit PySR, 90 s | 60 | 54 | 6 |
| Getrennte Wiederholung der beiden unvollständigen Tabellen, 90 s | 12 | 12 | 0 |
| Bestätigung mit Galaxy und Nikuradse, 45 s | 24 | 24 | 0 |
| Zusätzliche Vineyard-Eingaben, 90 s | 5 | 5 | 0 |

Mehrere Reihen liefen gleichzeitig auf getrennten logischen CPUs und teilten
sich den Arbeitsspeicher. In den ersten 45-Sekunden-Reihen betrafen alle 24
Zeitüberschreitungen PySR. Bei der überarbeiteten Auswahl fehlten drei
CV-Kontrollen für Environmental und vier geprüfte Fits für Cloud und Vineyard.
In der vollständigen Wiederholung liefen die beiden 45-Sekunden-Reihen
nacheinander mit jeweils vier Workern ohne gleichzeitige PySR-Reihe.
Alle 170 Versuche blieben innerhalb der Frist. Die 100 CV-Fits dieser
Wiederholung stimmen mit der Nachrechnung ohne Zeitgrenze überein.
Die Zeitüberschreitungen bleiben in den ursprünglichen Reihen erhalten.

Insgesamt wurden 743 zeitbegrenzte Versuche einschließlich der Vorstudie
und der getrennten Wiederholungen gestartet. Davon ergaben 706 Messwerte.
Die zehn separaten CAVA-Auswertungen sind in diesen Summen nicht enthalten.

## Reproduktion

Die [Maven-Anleitung](README.md#stabilität-der-neu-angepassten-formel) nennt
Befehle, Bibliotheken, feste Seeds und Ausgabepfade. Das allgemeine Protokoll
verwendet 75/25-Aufteilungen, originale Einheiten und einen CPU-Kern pro
Versuch einschließlich Prozessstart, Fit und Vorhersage. Die zusätzliche
Vineyard-Prüfung verwendet den abweichenden festen Split von 20 zu 26.
Jede Messreihe speichert Prüfsummen, Zeilenindizes und Vorhersagen. Die
[erste überarbeitete Messung](https://github.com/carstenartur/Regelsuche/commit/d08ad8e2559f259d36e3abc129375581864485cc)
und die [zusätzlichen Datensätze](https://github.com/carstenartur/Regelsuche/commit/671c69ccd38a62e89470cbe7e35b0adf10fdf45d)
sind über eigene Commits reproduzierbar.

Ausgeführt wurden die lokalen Vergleiche, die zehn CAVA-Auswertungen bei
Seed 42 sowie die verknüpften Adapter- und Modultests. Die vollständige
CAVA-Wettbewerbskonfiguration, Hyperparametersuche, alle Kombinationen
der neun Profile und die gesamte projektweite Testsuite wurden lokal
nicht ausgeführt. Die Prüfschritte verändern den Standard des Adapters nicht.
