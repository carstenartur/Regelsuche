# Regelsuche · Signalabhängige Budgetverteilung

21. Dezember 2026 · [Folge-PR #1782](https://github.com/carstenartur/Regelsuche/pull/1782) auf dem Stand von [#1780](https://github.com/carstenartur/Regelsuche/pull/1780)

## Ergebnisse der ausgewählten Formeln

| Gruppe | Anzahl | Referenz | Restbudget | 9 % fest | Adaptiv | Gewinne / Verluste gegenüber Referenz |
|---|---:|---:|---:|---:|---:|---:|
| Historisch | 444 | 20 | 20 | 19 | 20 | 0 / 0 |
| Ältere Zusatzaufgaben | 276 | 197 | 197 | 189 | 197 | 0 / 0 |
| FM, Standard | 60 | 38 | 38 | 38 | 38 | 0 / 0 |
| FM, erweitert | 60 | 38 | 47 | 47 | 47 | 9 / 0 |
| Bisherige synthetische Fälle | 192 | 38 | 79 | 109 | 109 | 71 / 0 |
| Neue Fälle vor der Korrektur | 80 | 26 | 43 | 55 | 55 | 29 / 0 |
| Unabhängige Abschlussserie | 48 | 12 | 23 | 38 | 38 | 26 / 0 |

**Empfehlung.** Die adaptive Variante als Option für gemischte Aufgaben anbieten. Die pauschale Reservierung liefert in der Abschlussserie genauso viele Treffer, verdrängt jedoch bei den 444 historischen Aufgaben einen und bei den 276 früheren Zusatzaufgaben acht bisherige Treffer. Die adaptive Verteilung bewahrt diese neun Lösungen. Die historische Trefferzahl steigt gegenüber der ursprünglichen Referenz nicht.

Der Unterschied zeigt sich bei der Verteilung der Treffer. Mit dem Restbudget allein gelingen in der Abschlussserie 23 von 48 Fällen. Die adaptive Suche löst 38. Die 15 zusätzlichen Treffer verteilen sich auf zweidimensionale Phasenflächen, dreifache Umkehrungen und dreidimensionale Phasen. In dieser Serie benötigt die adaptive Variante gegenüber der Referenz rund 5,5 % mehr Erzeugungsarbeit und 1,4 % mehr Anpassungsarbeit. Gegenüber der festen Reservierung erzeugt sie mehr Aufwand bei der Generierung und weniger bei der Anpassung.

Bei den 60 FM-Aufgaben kommt der Zugewinn erst mit größeren Strukturgrenzen zustande. Die 192 bereits bekannten Entwicklungsfälle enthalten trotz höherer Trefferzahl fünf Fälle mit erhöhtem relativem Fehler. Weder bei starkem Rauschen noch bei sich kreuzenden Frequenzspuren ist ein verlässlicher Vorteil belegt. Die Untersuchung ist keine neue ERBench-Einreichung.

## Abschlussserie nach der Korrektur

| Familie | Anzahl | Referenz | Restbudget | 9 % fest | Adaptiv |
|---|---:|---:|---:|---:|---:|
| Drei Modulationsebenen | 6 | 0 | 5 | 5 | 5 |
| Zwei FM-Träger | 6 | 0 | 3 | 3 | 3 |
| Quadratische Phasenfläche | 6 | 0 | 1 | 6 | 6 |
| Dreifache Umkehrung | 6 | 0 | 2 | 6 | 6 |
| Gebrochenrationale Funktion | 6 | 6 | 6 | 6 | 6 |
| Schnelle Modulation | 6 | 6 | 6 | 6 | 6 |
| Dreidimensionale Phase | 6 | 0 | 0 | 6 | 6 |
| Starkes Rauschen | 6 | 0 | 0 | 0 | 0 |

## Tatsächlicher Verbrauch bei gleicher Obergrenze

| Gruppe | Reservierung aktiv | Früher Umkehrtreffer | Erzeugung gegenüber Referenz | Anpassung gegenüber Referenz |
|---|---:|---:|---:|---:|
| Historisch | 75 | 5 | +3,54 % | +8,20 % |
| Ältere Zusatzaufgaben | 42 | 4 | +1,43 % | +58,32 % |
| FM, Standard | 50 | 0 | +23,18 % | +14,40 % |
| FM, erweitert | 50 | 0 | +18,32 % | +91,21 % |
| Bisherige synthetische Fälle | 128 | 40 | +12,43 % | +40,05 % |
| Neue Fälle vor der Korrektur | 44 | 12 | +7,94 % | +19,89 % |
| Unabhängige Abschlussserie | 27 | 6 | +5,46 % | +1,36 % |

## Wie das Budget verteilt wird

Die bisherige Strategie bleibt unverändert. `AdaptivePortfolio.signalAware(learned, sources)` aktiviert die neue Variante im mathematischen Kern. Das Verfahren kennt nur die Daten der Anpassung. Weder Fallname, Testfamilie, erwartete Formel noch spätere Prüfpunkte fließen in die Entscheidung ein.

- Die Vorprüfung darf höchstens 0,5 % des Generatorbudgets verbrauchen. Sie nutzt den bisherigen Sicherheitsspielraum und erfasst alle Aufwände im selben Zähler. Bei 20 Millionen Einheiten entspricht das höchstens 100.000 Einheiten.
- Bei Werten auf nur einer Seite der Null versucht die Suche für bis zu drei Eingangsgrößen kurze Umkehrketten. Sie nutzt dafür zunächst höchstens 20 Anpassungszeilen. Einen Kandidaten übernimmt sie vorzeitig nur bei einem auf sämtlichen Anpassungspunkten überprüften normierten quadratischen Fehler unter 10⁻²³. Die spätere Modellauswahl bleibt unverändert.
- Für Signale mit beiden Vorzeichen werden bei mindestens 48 Beobachtungen die einzelnen Eingangsgrößen und ihre paarweisen Produkte als mögliche Zeitachsen geprüft. Die nach einer solchen Achse geordnete, robust skalierte Messreihe muss mindestens sieben und höchstens 45 % der Stichprobengröße an Vorzeichenwechseln um die geschätzte Mitte aufweisen. Doppelte Zeitpunkte und Lücken über 12 % der Zeitspanne schließen die jeweilige Achse aus.
- Die Rauheit ist die Summe der quadrierten Nachbardifferenzen geteilt durch die Summe der Quadrate beider Nachbarwerte. Die erste plausible Achse mit Rauheit unter 0,75 wird geprüft. Ab einer Rauheit von 0,5 entfällt die Reservierung, um zufällige Wechsel nicht zu bevorzugen. Unter 0,5 beträgt die Reservierung `4 % + 5 % × Rauheit / 0,75`, begrenzt auf vier Millionen Einheiten. Ohne eine passende Achse bleibt die Reservierung null. Die rekursive Suche kann dann weiterhin verfügbares Restbudget nutzen.

Die Schwellen sind heuristisch. Der erste Lauf reservierte bei einer Rauheit unter 0,75. Dadurch fiel der frühere Treffer `bonus/offgrid-4` weg. Die strengere Regel verlangt zusätzlich eine normierte Nachbarkorrelation über 0,5. Alle adaptiven Fälle wurden danach erneut berechnet. Die anschließend erzeugten 48 Fälle wurden für die Wahl dieser Schwelle nicht genutzt. Ein Gleichanteil kann eine Schwingung auf eine Seite der Null verschieben. Auch die erste geeignete Achse muss nicht die beste sein. Der Vorversuch und die variable Reservierung bilden in dieser Messung eine gemeinsame Änderung. Ihre Einzelbeiträge lassen sich daraus nicht trennen.

## Messaufbau

Ausgangspunkt ist [PR #1780](https://github.com/carstenartur/Regelsuche/pull/1780). Die drei Vergleichsstrategien und ihre Grenzen sind im [ersten Versuch](../inverse-composition-20261221/README.md) beschrieben. Die Referenz verwendet `modulated`, das Restbudget und die feste Reservierung von 9 % verwenden `recursiveModulated` ohne bzw. mit Reservierung. Die neue Variante arbeitet mit denselben Lernregeln und derselben abschließenden Auswahl.

Für den Vergleich wurden die 3.096 vollständigen Ergebniszeilen des ersten Versuchs für die drei bisherigen Strategien übernommen. Für den endgültigen Vergleich wurden alle 1.032 entsprechenden Kombinationen für die adaptive Suche und alle vier Strategien für 128 zusätzliche Fälle neu gerechnet. Das ergibt 4.640 Vergleichszeilen auf 1.100 verschiedenen Aufgaben. Vorläufe gehen nicht in die Summen ein. Die 60 bisherigen FM-Aufgaben werden mit zwei Strukturgrenzen geprüft. Die 192 synthetischen Fälle der früheren Entwicklung sind bekannte Aufgaben. Die erste neue Stichprobe umfasst 16 Familien zu je fünf Fällen und lag vor der letzten Korrektur vor. Die abschließende unabhängige Stichprobe umfasst acht Familien mit je sechs Fällen, darunter schnelle Schwingungen und stark verrauschte Daten. Die kleinen Gruppen erlauben keinen belastbaren Schluss auf eine Wettbewerbsplatzierung.

Für jedes Paar gelten 20 Millionen Generierungs- und 20 Millionen Anpassungseinheiten, 768 Kandidaten, 20 gemeinsame Anpassungsschritte und eine kooperative Frist von 30 Sekunden. Das Standardprofil erlaubt 63 Knoten, Tiefe 12 und zwölf Parameter. Das erweiterte Profil erlaubt 96 Knoten, Tiefe 24 und 18 Parameter. Es wird für die zweite FM-Messung, die 192 synthetischen Entwicklungsfälle und die 80 neuen Fälle verwendet. Eine identische verbrauchte CPU-Zeit wurde nicht erzwungen. Die Zähler erfassen die abrechenbaren Operationen des Suchverfahrens, nicht die gesamte lineare Algebra.

Ein Treffer verlangt bei jedem externen Punkt eine endliche Vorhersage und einen absoluten Fehler von höchstens `1e-8 + 1e-6 * abs(y)`. Gewertet wird nur das nach der Intervallprüfung ausgewählte Modell. Die zusätzliche Fehlerkennzahl ist die euklidische Fehlernorm geteilt durch die Zielnorm. Als deutliche Änderung zählt die Auswertung eine Differenz über 1 % des kleineren Fehlers plus 10⁻⁸. Der Vergleich mit reinem Rauschen dient als Negativkontrolle.

## Nachvollziehbarkeit

Die Tabelle `results.tsv` enthält die Paarvergleiche und Verbrauchssummen. `base` bezeichnet #1780, `spare` das Restbudget, `fixed` die feste Reservierung und `adaptive` das neue Verfahren. Die Spalten `reserved` und `early` zählen Fälle mit positiver Reservierung bzw. mit einer über alle Anpassungszeilen verifizierten vorzeitigen Umkehrlösung. Die Zeile `development` fasst `blind`, `replica` und `holdback` zusammen. Diese Zeilen dürfen nicht doppelt gezählt werden.

Die öffentlichen Generatoren `external.py` und `validation.py` erzeugen die neuen Fälle mit festem Zufallsstart. `SignalRun.java` liest die Prüfdaten erst nach der Auswahl. Die Hilfsklassen liegen in den Forschungsordnern `adaptive-portfolio-20261221` und `joint-grammar-20261221`. Die ursprünglichen Matrizen und Lernregeln verbleiben im privaten Nachweisarchiv. Dort prüft `python3 signal_audit.py` die Ergebniszeilen. Für die vollständige Neuberechnung den PR-Checkout unter `repo/` im entpackten Archiv bereitstellen und mit Java 25, Maven und Python 3 `bash replay-signal.sh` ausführen.

## Lokale Prüfung

50 gezielte Maven-Tests mit Java 25 bestanden, darunter alle sechs neuen Tests für die Budgetverteilung. Der Lauf umfasste auch die bestehenden Tests für rekursive Formeln, Umkehrungen, FM und Nenner. Die frühere breitere Prüfung des Vorgängerstands ist im ersten Bericht dokumentiert.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test '-Dtest=*SignalAllocationTest,*InverseCompositionCandidatesTest,*AdaptivePortfolioTest,*FrequencyModulationCandidatesTest,*ModulationLawSearchTest,*RecursiveFormulaSearchTest,*LinkedDenominatorsTest,*ProfiledRatiosTest,*AdaptiveInverseCandidatesTest' -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true
```
