# Rückwärtssuche mit freien Faktoren und Verschiebungen

21. Dezember 2026 · Folgearbeit zu [#1782](https://github.com/carstenartur/Regelsuche/pull/1782)

## Ergebnis

Alle drei Regressionen bei logarithmischen Nennerketten sind behoben. Auf dem historischen Panel erreicht die Endfassung **38 von 444** gegenüber **20** bei #1782 und **38** im ersten Versuch mit indizierten Teilausdrücken. In der neuen Serie mit 60 Fällen steigt die Trefferzahl von 46 auf 48. Davon entfallen 2 Gewinne und 0 Verluste auf den direkten Vergleich mit abgeschalteter affiner Suche.

| Gruppe | Fälle | #1782 | Erster Stand | Endfassung | Gewinne / Verluste gegenüber erstem Stand |
|---|---:|---:|---:|---:|---:|
| Historische Aufgaben | 444 | 20 | 38 | 38 | 0 / 0 |
| Frühere Zusatzaufgaben | 276 | 197 | 194 | 197 | 3 / 0 |
| Frequenzmodulation | 60 | 38 | 38 | 38 | 0 / 0 |
| Erste unabhängige Serie | 96 | 74 | 76 | 76 | 0 / 0 |
| Zweite unabhängige Serie | 40 | 13 | 18 | 23 | 5 / 0 |
| Neue Serie mit freien Parametern und Kontrollen | 60 | 46 | 46 | 48 | 2 / 0 |

Gegenüber dem ersten Stand gibt es zehn zusätzliche Treffer und keinen verlorenen Treffer unter 976 Fällen. Fünf der zehn Gewinne stammen aus der Familie `log(sin(x/(y+z+4)))` der zweiten Serie. Zwei betreffen die neue Familie `1/(z+a·sin(x)·cos(y)+b)`. Die drei weiteren sind die wiederhergestellten Nennerketten. Die 18 historischen Gewinne gegenüber #1782 waren bereits im ersten Stand enthalten. Bei den verrauschten Aufgaben der neuen Serie gelingt kein Treffer.

Der erste Stand bezeichnet den [vorherigen Versuch](../reversible-join-20261221/README.md) mit 2,5 % Höchstanteil. Die 444 historischen Aufgaben dienten der Entwicklung und enthalten wiederholte Ziehungen. Die beiden älteren unabhängigen Serien sind inzwischen bekannte Regressionstests. Die 60 zusätzlichen Aufgaben wurden nach Festlegung der affinen Suchmethode erzeugt. Die Messung belegt die Vorhersagegüte auf diesen Stichproben. Sie belegt keine allgemeine Formelidentität oder Platzierung bei ERBench.

## Warum die drei Lösungen verloren gingen

Beim ersten Stand belastete die Rückwärtssuche den später verfügbaren Betrag, wenn die Suche mit gemeinsamen Nennern ihre Obergrenze nicht ausschöpfte. Bei `chains/log-2` sank die Zahl der geprüften Kombinationen für gekoppelte Nenner von 219 auf 175. Eine vollständige Prüfung des richtigen Kandidaten blieb aus. Die Endfassung zieht die tatsächlich verbrauchten Einheiten direkt vom letzten rekursiven Suchzweig ab. Die Signalprüfung wird einmal aus ihrer eigenen Reserve bezahlt. Die Diagnose berechnet den übertragbaren Rest bereits vor der Signalprüfung.

`chains/log-2`, `chains/log-4` und `chains/log-5` erfüllen wieder alle 144 externen Punktprüfungen je Fall. Insgesamt lösen #1782 und die Endfassung vier der sechs logarithmischen Ketten. Der erste Stand löste eine. Die Fälle 0 und 3 bleiben offen.

## Affine Rückwärtssuche

Für einen gesuchten Zwischenwert `z = a · f(x) + b` gilt bei nicht verschwindenden Differenzen

```math
\frac{z_2-z_0}{z_1-z_0} = \frac{f(x_2)-f(x_0)}{f(x_1)-f(x_0)}.
```

Der Index speichert diesen Quotienten für einfache Teilausdrücke und paarweise Kombinationen. Damit kann die Suche nach einer Umkehrfunktion und einem arithmetischen Schritt auch bei unbekanntem Faktor und Versatz passende Teilbäume finden. Aus den ersten beiden Fit-Zeilen folgen Faktor und Versatz. Alle Fit-Zeilen müssen die vorwärts ausgewertete Formel mit `1e-11 + 1e-10 · |y|` bestätigen. Erst danach erhält die gemeinsame Formelanpassung den Vorschlag. Die externe Stichprobe wird nach der Auswahl geladen.

Der erste Suchdurchlauf erhält fünf Achtel des maximalen Anteils von 4 % am Erzeugungsbudget. Bei 20 Millionen Einheiten entspricht das weiterhin höchstens 500.000 Einheiten für die ursprüngliche Suche. Der affine Durchlauf darf den verbleibenden Anteil des gemeinsamen Limits von 800.000 Einheiten verwenden. Er entfällt bei einem vorherigen Treffer. Bei reservierter Phasensuche oder einer bereits erkannten frühen Umkehrlösung entfallen beide Schritte. Die Auswahl der ersten drei Zeilen, Hauptzweige der Umkehrfunktionen und die begrenzte Nachbarschaft im Index können Treffer ausschließen. Die Methode schätzt ein freies Parameterpaar an einer Stelle im Baum.

## Neue Serie und isolierter Beitrag

Sechs Datensätze je Familie, 144 Fit-Zeilen und 120 externe Zeilen, drei bis fünf permutierte Eingaben. Die externe Stichprobe kombiniert Interpolation und Extrapolation. Die ersten sechs Familien enthalten einen freien Faktor oder eine Verschiebung innerhalb einer Verkettung. Die übrigen vier prüfen getrennte Koeffizienten, Messrauschen, Polynome und reines Rauschen. Die Spalte ohne affinen Schritt verwendet die neue Budgetregel und deaktiviert nur den zweiten Durchlauf. Frei bleibende Einheiten stehen wieder der rekursiven Suche zur Verfügung.

| Familie | #1782 | Erster Stand | Ohne affinen Schritt | Endfassung |
|---|---:|---:|---:|---:|
| difference | 6 | 6 | 6 | 6 |
| free2 | 6 | 6 | 6 | 6 |
| inverse | 4 | 4 | 4 | 6 |
| log | 6 | 6 | 6 | 6 |
| noise | 0 | 0 | 0 | 0 |
| null | 0 | 0 | 0 | 0 |
| poly | 6 | 6 | 6 | 6 |
| ratio | 6 | 6 | 6 | 6 |
| root | 6 | 6 | 6 | 6 |
| sine | 6 | 6 | 6 | 6 |

Die Ergebnisse der kleinen Familien sind als Hinweise zu verstehen. Nahezu gleiche Stützwerte und Messrauschen erschweren die strenge Vorwärtsprüfung. Die Suche bleibt über `AdaptivePortfolio.reversible` wählbar. Die Standardstrategie bleibt unverändert.

## Rechenbudget

Je Aufgabe höchstens 20 Millionen Erzeugungs- und separat 20 Millionen Anpassungseinheiten, 768 Kandidaten, 63 Knoten, Tiefe 12, 12 Parameter, 20 Iterationen und ein kooperatives Zeitlimit von 30 Sekunden. Gezählt wird ausschließlich die ausgewählte Formel. Jeder externe Punkt muss `|Fehler| ≤ 1e-8 + 1e-6 · |y|` erfüllen. Der Vergleich prüft alle 976 Kennungen je Stand und zusätzlich 60 Fälle ohne affinen Schritt. Die Auswertung weist abgebrochene Läufe, abweichende Fallmengen, Dubletten oder Budgetüberschreitungen zurück.

| Mittelwert in Millionen | Erzeugung #1782 | Erzeugung neu | Anpassung #1782 | Anpassung neu |
|---|---:|---:|---:|---:|
| Historische Aufgaben | 17,2364 | 17,3218 | 2,2996 | 2,3007 |
| Frühere Zusatzaufgaben | 19,5390 | 19,5877 | 1,1700 | 1,1695 |
| Frequenzmodulation | 11,3009 | 11,3588 | 1,2602 | 1,2602 |
| Erste unabhängige Serie | 19,6104 | 19,6167 | 0,8235 | 0,8255 |
| Zweite unabhängige Serie | 19,9180 | 19,9180 | 0,9444 | 0,9461 |
| Neue Serie mit freien Parametern und Kontrollen | 19,8648 | 19,8649 | 1,0606 | 1,0540 |

Die Arbeitsgrenzen sind gleich. Die tatsächliche Nutzung variiert. Sortierung, Indexzugriffe und Speicherverwaltung sind in der Zählung der skalaren Transformationen und Baumknoten nicht vollständig abgebildet. Aus diesen Läufen unter unterschiedlicher paralleler Last lässt sich keine Beschleunigung ableiten.

## Nachvollziehbarkeit

59 gezielte Maven-Tests mit Java 25 bestanden, darunter neun Tests zur Rückwärtssuche und Budgetverteilung.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test -Dtest="*ReversibleJoinTest,*SignalAllocationTest,*InverseCompositionCandidatesTest,*AdaptivePortfolioTest,*FrequencyModulationCandidatesTest,*ModulationLawSearchTest,*RecursiveFormulaSearchTest,*LinkedDenominatorsTest,*ProfiledRatiosTest,*AdaptiveInverseCandidatesTest" -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```

- [Referenz #1782](https://github.com/carstenartur/Regelsuche/commit/c8f5108d621a7379f526cd09943bfac85d687272), [erster Stand](https://github.com/carstenartur/Regelsuche/commit/fc1fd6b22c8ea7f2afcc3db48e4f6ec918087a4f) und [Endfassung des Suchkerns](https://github.com/carstenartur/Regelsuche/commit/aaf28fcd861d4e67f8cfc5a6242724c4102d0b4c).
- `comparison.tsv` und `ablation.tsv` enthalten die gepaarten Zählungen. Untergruppen dürfen nicht erneut addiert werden. `affineWins` zählt gegenüber #1782 gewonnene Fälle mit affinem Vorschlag. Die isolierte Wirkung wird separat in `ablation.tsv` gemessen.
- `affine_panel.py` erzeugt die neue Serie. `AffineRun.java` führt die Suche aus. Die beiden älteren Stände verwenden die vorhandenen Ergebnisse der 916 früheren Fälle und wurden für die 60 zusätzlichen Aufgaben neu ausgeführt. Die Endfassung wurde für alle 976 Aufgaben neu ausgeführt.
- Das private Nachweisarchiv enthält Matrizen, Lernregeln, Einzelergebnisse und Prüfsummen. Im entpackten Archiv berechnet `python3 affine_audit.py` die Tabellen. Mit dem PR-Checkout unter `repo/`, Java 25 und Maven führt `bash replay-affine.sh` den vollständigen Vergleich unter `rerun/` aus.
