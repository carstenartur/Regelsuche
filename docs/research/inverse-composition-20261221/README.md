# Regelsuche · Rekursion und Umkehrfunktionen

Stand 21. Dezember 2026 · Lokaler Folgepatch für PR #1780 · Java 25

**Empfehlung.** Die bisherige Standardstrategie beibehalten. Für modulierte Signale lohnt sich der optionale Versuch mit größeren Formelbäumen. Bei gemischten Aufgaben ist das Restbudget die vorsichtigere Variante. Die feste Reservierung hilft beim Auffinden zusätzlicher Strukturen, kostet aber bei den 444 historischen und 276 früheren Zusatzaufgaben zusammen neun bisherige Treffer.

## Ausgewählte Formeln auf externen Daten

| Datensatz | Aufgaben | Referenz | Restbudget | 9 % reserviert | Gewinne / Verluste bei 9 % |
|---|---:|---:|---:|---:|---:|
| Historisch | 444 | 20 | 20 | 19 | +0 / −1 |
| Frühere Zusatzaufgaben | 276 | 197 | 197 | 189 | +0 / −8 |
| FM, Standard | 60 | 38 | 38 | 38 | +0 / −0 |
| FM, erweitert | 60 | 38 | 47 | 47 | +9 / −0 |
| Entwicklung | 72 | 15 | 27 | 39 | +24 / −0 |
| Wiederholung | 60 | 11 | 26 | 35 | +24 / −0 |
| Neue Parameter | 60 | 12 | 26 | 35 | +23 / −0 |

Im erweiterten FM-Vergleich erklären vier zusätzliche Treffer bei zwei unabhängigen FM-Trägern, drei bei tiefer Schachtelung und zwei mit stationärem Zusatzträger den gesamten Zuwachs. Bei den historischen Aufgaben waren mit Reservierung fünf Fehler um mehr als die festgelegte Schwelle kleiner und drei größer. Die strenge Trefferquote sank trotzdem. Der verlorene historische Fall hat die ID `0010a09a6f889c36120f7634`.

Mit dem Restbudget änderte sich bei den 444 historischen Aufgaben genau eine ausgewählte Formel. Im Fall `be690ee6ad7c82e4abc647ca` sank der relative externe Fehler von 10,8538 % auf 0,1436 %. Das ist rund ein Faktor 76, verfehlt aber weiterhin die punktweise Toleranz. Bei den 276 früheren Zusatzaufgaben änderte sich ebenfalls eine Formel, ohne dass ein Treffer gewonnen oder verloren wurde.

## Letzte Stichprobe mit neuen Parametern

| Familie | Referenz | Restbudget | 9 % reserviert |
|---|---:|---:|---:|
| Drei innere Sinusebenen | 0/5 | 5/5 | 5/5 |
| Zwei FM-Träger | 2/5 | 5/5 | 5/5 |
| Produkt als Zeitkoordinate | 0/5 | 5/5 | 5/5 |
| Quadratische Phasenfläche | 0/5 | 0/5 | 5/5 |
| Zwei Umkehrungen | 5/5 | 5/5 | 5/5 |
| Drei Umkehrungen | 0/5 | 1/5 | 5/5 |
| Abklingende Modulation | 0/5 | 0/5 | 0/5 |
| Ausreißer | 0/5 | 0/5 | 0/5 |
| Gaußrauschen | 0/5 | 0/5 | 0/5 |
| Kreuzende Frequenzspuren | 0/5 | 0/5 | 0/5 |
| Quadratische Kontrolle | 5/5 | 5/5 | 5/5 |
| Reines Rauschen | 0/5 | 0/5 | 0/5 |

Aufgabe `holdback/inverse3-0` ergab beispielsweise folgende rekonstruierte Funktion mit einem relativen Fehler von rund 8,66 · 10⁻¹⁷ auf den externen Punkten.

$$y=\arctan\bigl(\tanh(\exp(-0.0054094021+0.24x_1+0.14x_0x_1))\bigr)$$

Die Konstante ist hier gerundet. Bei Phasenflächen liefert `holdback/surface-0` bis auf Rundung die Phase `37.088738 x₀ − 5.289916 + 0.17 x₀ x₁ + 0.4 x₁²`. Bei der dreifachen Sinusschachtelung `holdback/triple-0` beträgt der relative Fehler rund 4,89 · 10⁻¹⁴. Die Gewinne sind Ergebnisse der gesamten Suchstrategie. Die allgemeine rekursive Grammatik, der kurze Umkehrtest, die Phasenanpassung und die Trägertrennung wurden nicht einzeln gegeneinander isoliert.

**Grenzen.** Bei Gaußrauschen stieg der mediane relative Fehler von 0,01725 auf 0,01809 und bei kreuzenden Spuren von 0,87168 auf 0,94171. Bei Ausreißern blieb er bei 0,10104. Beide erweiterten Varianten zeigten in diesen drei Gruppen dieselben Mediane. Die robuste Gewichtung ist daher experimentell. Eine allgemeine Verbesserung im ERBench-Wettbewerb lässt sich aus dieser Untersuchung nicht ableiten.

## Tatsächlicher Mehr- oder Minderverbrauch gegenüber der Referenz

| Datensatz | Restbudget, Erzeugung | Restbudget, Anpassung | Reservierung, Erzeugung | Reservierung, Anpassung |
|---|---:|---:|---:|---:|
| Historisch | +3,3 % | +8,5 % | +2,0 % | +13,4 % |
| Frühere Zusatzaufgaben | +1,1 % | +61,8 % | -2,9 % | +100,7 % |
| FM, Standard | +23,1 % | +14,4 % | +23,1 % | +14,4 % |
| FM, erweitert | +18,2 % | +91,2 % | +18,2 % | +91,2 % |
| Entwicklung | +13,5 % | +48,6 % | +10,2 % | +45,2 % |
| Wiederholung | +13,1 % | +43,4 % | +9,7 % | +41,1 % |
| Neue Parameter | +12,6 % | +31,0 % | +9,3 % | +30,3 % |

Die Obergrenzen sind pro Vergleichspaar gleich. Eine identische verbrauchte Rechenzeit oder Energie wurde nicht erzwungen. Die detaillierte Tabelle `results.tsv` weist absolute Zahlen aus. Dort steht `spare` für das Restbudget und `next` für die Reservierung.

## Was die Suche macht

Der Aufruf `AdaptivePortfolio.recursiveModulated(learned, sources)` lässt dem bisherigen Portfolio Vorrang. Mit dem dritten Argument `true` werden vor den letzten Nenner- und FM-Schritten 9 % der Generatorgrenze für die neue Stufe zurückgehalten. Das bestehende `AdaptivePortfolio.modulated(...)` bleibt die Referenz. Alle drei Varianten verwenden die gleiche abschließende Auswahl. Die neue Stufe ist auch als `InverseCompositionCandidates` im Modul `regelsuche-math-algorithms` einzeln verwendbar.

1. Die äußere Phase wird geschätzt. Auf der verbleibenden Modulation kann die bestehende `RecursiveFormulaSearch` mit einem Teil des verbliebenen Budgets arbeiten. Ein zweiter Suchweg prüft direkt Umkehrungen des beobachteten Zielwerts. Der Rückweg setzt die ursprünglichen Operatoren in einen portablen Formelbaum ein.
2. Die Schachtelung der Sinusphasen wächst, solange Fehlerabnahme, Parametervorrat, Baumgrenzen und Arbeit dies zulassen. Der kurze Vortest für Umkehrungen prüft bis zu drei Schritte auf höchstens 32 Trainingszeilen. Die anschließende Suche hält mehrere Zweige bis zur individuellen Tiefengrenze offen. Sie kann dennoch eine richtige Struktur verwerfen.
3. Für neue Sinusebenen werden Frequenz und Amplitude aus dem Restfehler und der Ableitung nach der innersten Phase geschätzt. Eine gemeinsame gedämpfte Gauss-Newton-Anpassung mit analytischen Ableitungen korrigiert die Parameter auf den ursprünglichen Zeitpunkten. Die allgemeine Pipeline passt die zusammengesetzten Formeln nochmals an.
4. Eine Aufteilung im Fourier-Spektrum erzeugt zwei Startsignale. Die beiden FM-Träger werden danach zusammen auf den Originaldaten angepasst. Die Methode setzt hinreichend getrennte Frequenzanteile voraus. Sie ist auf zwei Träger begrenzt.
5. Quantile begrenzen die Wirkung einzelner Spitzen. Die Anpassung gewichtet große Residuen schwächer. Die lokale Phasenunsicherheit wird über die mediane absolute Residuenhöhe und die lokale Steigung geschätzt. Der Zähler `invphaseMadMicrorad` beschreibt die letzte solche Schätzung beim Versuch einer Sinuskette. Null kann eine fehlende Schätzung bedeuten. Das ist kein kalibriertes Konfidenzintervall des gewählten Modells.
6. Als innere Koordinaten dienen auch Produkte, Quadrate, nichtlineare Transformationen und übergebene Formelbäume. Zusätzlich passt die Suche quadratische Phasenflächen mit Wechselwirkungen an. Eine beliebige mehrdimensionale Funktion ist dadurch nicht garantiert rekonstruierbar.

## Rekursion und Umkehrfunktionen

Für eine äußere Abbildung wie `atan(tanh(exp(g)))` lässt sich mit `tan`, `atanh` und `log` schrittweise nach `g` suchen. Jeder Schritt muss im reellen Definitionsbereich bleiben. Am Ende zählt der Vorwärtsfehler auf allen Anpassungspunkten. Ein Treffer im kurzen Vortest allein genügt nicht.

Bei einem normierten Kosinussignal kommen die Winkel `±acos(y) + 2πk` infrage. Die Suche nimmt den zur geschätzten kontinuierlichen Phase nächstgelegenen Zweig und gewichtet die Umkehrung nahe den Extrema schwächer. Bei einem Sinus gilt dasselbe nach einer Phasenverschiebung. Bei zu großen Abtastlücken oder sich kreuzenden Frequenzspuren kann die Zuordnung mehrdeutig bleiben. Eine korrekt extrapolierte Wellenform beweist weder einen eindeutigen Formelbaum noch die physikalische Identifikation aller Komponenten.

## Versuchsaufbau

Ausgangspunkt ist [PR #1780, Stand 56fee933](https://github.com/carstenartur/Regelsuche/tree/56fee9332a4d2971805dff2505c1c79b1fd14ea6). Für die 444 historischen Aufgaben, 276 älteren Zusatzaufgaben und 60 FM-Aufgaben wurden die ursprünglichen Messmatrizen und eingefrorenen Lernregeln wiederverwendet. Die Referenz wurde neu ausgeführt. Die 60 FM-Aufgaben werden unter zwei Strukturgrenzen gemessen. Sie zählen nur einmal zu den 972 unterschiedlichen Aufgaben. Die drei Suchvarianten ergeben bei 1.032 Aufgaben-Profil-Kombinationen zusammen 3.096 Suchläufe.

Die 72 neuen Entwicklungsfälle und die 60 Wiederholungen dienten auch zur Diagnose. Erst nach der Korrektur der Zweigauswahl wurde die letzte Serie mit 60 weiteren Fällen erzeugt. Alle drei nutzen dieselben zwölf synthetischen Familien mit jeweils neu gezogenen Parametern. Sie enthalten 252 ungeordnet vorgelegte, unregelmäßig verteilte Trainingspunkte im Zeitraum um 0 bis 4 und 128 spätere Prüfpunkte ab 4. Die erste Serie heißt in den Rohdaten aus historischen Gründen `blind`. Sie ist kein Blindtest. Die letzte Serie prüft den Transfer auf neue Parameter, keine unbekannten Funktionsklassen. Die Generierung und die Auswahl verwenden keine externen Zielwerte. Alle 972 Trainingsmatrizen haben verschiedene SHA-256-Prüfsummen.

Pro Aufgabe und Variante gelten 20 Millionen Generator- und 20 Millionen Anpassungseinheiten, 768 Kandidaten und 20 Schritte der gemeinsamen Formelanpassung. Die Frist von 30 Sekunden ist kooperativ. Die Grenzen des Standardprofils sind 63 Knoten, Tiefe 12 und zwölf Parameter. Der erweiterte Vergleich erlaubt 96 Knoten, Tiefe 24 und 18 Parameter in allen Varianten. Er ändert drei Grenzen zugleich. Deshalb lässt sich der Gewinn keiner einzelnen Grenze zuschreiben. Die Stufe darf höchstens vier Millionen Generatoreinheiten verbrauchen. Ihre internen Such- und Anpassungsschritte werden dem Generator zugerechnet. Die Zähler erfassen keine vollständigen CPU-Kosten, insbesondere keine vollständige Abrechnung linearer Algebra.

Erfolg verlangt auf jedem externen Prüfpunkt eine endliche Vorhersage und einen absoluten Fehler von höchstens `1e-8 + 1e-6 * abs(y)`. Gewertet wird nur das nach der Intervallprüfung ausgewählte Modell. Die zusätzliche Fehlerkennzahl ist die euklidische Norm des Fehlervektors geteilt durch die Norm des Zielvektors. Für Rauschen und Ausreißer ist sie aussagekräftiger als die strenge Trefferquote. In der Tabelle der Einzelgruppen zählen Fehleränderungen über 1 % plus 1e-8 als Verbesserung oder Verschlechterung. Eine Änderung der Modellzeichenkette allein zählt nicht als Gewinn.

## Reproduktion

Das private Nachweisarchiv enthält die Messmatrizen, die eingefrorenen Lernregeln, Treiber, Generatoren, Ergebniszeilen und das Prüfskript. `python3 summary.py` kontrolliert Vollständigkeit, Fallidentitäten, Status und beide Arbeitsgrenzen. `python3 verify-matrix.py` prüft die Binärdateien. In einem Checkout des genannten Commits lässt sich der Patch mit `git apply --check` prüfen und mit `git apply` anwenden. Für einen neuen Lauf den gepatchten Checkout im entpackten Archiv unter `repo/` bereitstellen und mit Java 25, Maven und Python 3 `bash replay.sh` ausführen. Die Laufzeit hängt von Hardware und Parallelität ab. Das Skript arbeitet seriell. Der ursprüngliche Lauf verteilte unabhängige Aufgaben auf mehrere Prozesse. Der erste Wiederholungsversuch wurde wegen eines parallelen Neubaus der Java-Klassen verworfen und vollständig mit eingefrorenem Klassenpfad wiederholt.

## Prüfung des Patches

Im Paket `scientific` erfasste Maven 790 Tests in 148 Testklassen. 776 bestanden, 14 wurden übersprungen. Es gab keine Fehler und keine fehlgeschlagenen Tests. Alle neun neuen Regressionstests bestanden. Der zusätzliche gezielte Lauf mit 44 Tests überschneidet sich mit diesem Ergebnis. Ein vollständiger Build aller Repository-Module und die GitHub-CI sind nicht Bestandteil dieses lokalen Vergleichs.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test '-Dtest=**/scientific/*Test' -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```
