# Fünf Suchwege über Zwischenergebnisse

## Vergleich mit der bisherigen Strukturrekonstruktion

Die Basis ist der [Quellstand des ersten Versuchs](https://github.com/carstenartur/Regelsuche/tree/5ec7ab1fae2b2ddba75c3794050e32d6ecd89397) mit dem Anbieter `structure-reconstruction`. Zu dieser Basis kommt jeweils ein Verfahren oder der gesamte Anbieter `recursive-structure` hinzu. Die erste Quelle läuft weiterhin zuerst. Die Vergleichszahlen des früheren Versuchs ohne Zusatzquelle sind daher eine andere Bezugsgröße.

**Kein zusätzlicher ERBench-Treffer.** Im synthetischen Test steigen die ausgewählten Treffer um acht. Die Gewinne betreffen nur drei Funktionsfamilien. Die Quelle bleibt optional. Eine neue Wettbewerbseinreichung ist aus diesen Daten nicht begründbar.

| Panel | Basis aus PR #1767 | Alle fünf zusätzlich | Gewonnen | Verloren |
| --- | ---: | ---: | ---: | ---: |
| Bekanntes Entwicklungspanel | 315/768 | 315/768 | 0 | 0 |
| Davon frühere Problemfälle | 5/444 | 5/444 | 0 | 0 |
| Weitere öffentliche ERBench-Familien | 53/159 | 53/159 | 0 | 0 |
| Synthetisch, rauschfrei | 25/45 | 33/45 | 8 | 0 |
| Synthetisch, verrauschtes Training | 0/15 | 0/15 | 0 | 0 |

Die Referenz reproduziert alle 768 früheren Entscheidungen. Auf dem bekannten Panel enthalten dieselben 329 Ranglisten einen passenden Kandidaten. Auf dem zusätzlichen Panel sind es dieselben 58. Lässt man alle Fälle weg, die bereits eine konstante Null bestehen würde, bleiben jeweils 288/741 und 46/152. Sechs erweiterte Suchen erreichen das Auswertungslimit. Beschränkt man den Vergleich auf die 762 beidseitig abgeschlossenen Paare, lösen beide 311. Bei den 444 Fällen lösen beide fünf der 442 beidseitig abgeschlossenen Paare.

## Einzelbeiträge

Die ersten Spalten zählen Fälle mit mindestens einem Vorschlag und mit einem passenden Vorschlag nach isolierter Validierung. Die letzte Spalte zählt zusätzliche Treffer der vollständigen Suche gegenüber der Basis auf dem rauschfreien synthetischen Panel. Auf den beiden ERBench-Gruppen hat auch jedes Verfahren einzeln dieselben Trefferentscheidungen wie die Basis.

| Verfahren | Vorschläge bei den 444 | Treffer unter den 444 | Treffer unter den 159 | Treffer unter den 45 | Zusätzliche Endauswahl unter den 45 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Mehrere Zentren | 77 | 0 | 7 | 11 | +1 |
| Koeffizientensuche | 63 | 0 | 7 | 6 | 0 |
| Differentialgleichungen | 41 | 0 | 5 | 9 | +2 |
| Symbolische Zerlegung | 69 | 0 | 7 | 6 | +3 |
| Rekursion | 70 | 1 | 9 | 12 | +3 |
| Gemeinsam | 107 | 1 | 9 | 33 | +8 |

Bei 337 der 444 Fälle liefert die neue Quelle nach dem Vorfilter keine Formel. Bei 106 liefert sie nur unpassende Formeln. Einen Fall löst auch die Basis. Hier entsteht der Engpass bereits vor dem gemeinsamen Fit. Im synthetischen Test gewinnt die kombinierte Suche bei zwei logistischen Kurven und bei je drei Fällen mit äußerem Logarithmus und doppelter Exponentialfunktion. Ein logistischer Gewinn überlappt zwischen mehreren Zentren und Differentialgleichungen. Auf den 15 verrauschten Fällen lässt der Vorfilter keine Formel durch. Aus der strengen Trefferschwelle folgt keine allgemeine Aussage über die Güte einer Näherung bei Messrauschen.

## Nachträgliche numerische Sicherung

Bei einem bereits ungelösten Fall stieg der relative Fehler durch eine exponentielle Extrapolation von rund 1 auf 5,72 Millionen. Der maximale Betrag im Fit-Anteil lag unter 1e-171. Bei so kleinen Größen können Quadrate in doppelter Genauigkeit ihre normale Präzision verlieren. Die neue Quelle enthält sich jetzt, wenn alle absoluten Fit-Zielwerte unter der Quadratwurzel von `Double.MIN_NORMAL` liegen. Das betrifft einschließlich Nullantworten 13 bekannte und einen weiteren Fall. Die Prüfung verwendet ausschließlich Fit-Werte.

Der erste Vergleich lief ohne diese Sicherung. Anschließend wurden die sechs Stufenprüfungen je unterstütztem Fall wiederholt. Außerhalb der 14 betroffenen Fälle blieben sie identisch. Für die Endauswahl wurden alle 14 betroffenen Fälle erneut gerechnet, die unveränderten übrigen Ergebnisse übernommen. Die Wiederholungen entsprechen jeweils der Basis. Die Trefferzahlen blieben unverändert. Diese gezielte Korrektur ist kein unabhängiger Nachweis für Robustheit.

## Was der Bestand kann und was neu ist

1. **Mehrere Entwicklungszentren.** `LocalPowerSeries` in der bisherigen Quelle approximiert jede Achse um eine Intervallmitte. Der neue Anbieter sortiert die Fit-Beobachtungen je Achse, passt in bis zu neun überlappenden Fenstern lokale Chebyshev-Polynome an und schätzt Wert und Steigung. Er löst gemeinsam die Hermite-Bedingungen `P = y Q` und `P' = y' Q + y Q'` für eine rationale Funktion mit `Q(0)=1` und Graden bis drei. Es gibt keine Zertifizierung der Polfreiheit außerhalb der Stichprobe.
2. **Koeffizientensuche.** Die frühere Quelle enthält eine feste Differentialrekursion. Die exakten Sequenzverfahren im Projekt setzen andere Eingaben voraus als numerisch geschätzte Reihen. Der neue Baustein passt an sechs aufeinanderfolgenden Koeffizientenpaaren die Rekursion `(k+1)c[k+1] = (a+b k)c[k]` und eine zweite mit Schrittweite zwei an. Daraus entstehen Potenz-, Logarithmus-, Exponential- und Schwingungskandidaten. Ein frei gewählter konstanter Term bleibt möglich. Es gibt keine unbeschränkte Suche nach beliebigen Folgengesetzen.
3. **Differentialgleichungen.** `ScientificDerivatives` differenziert bereits bekannte Formeln. `LogIntegralEquationCandidates` integriert vorgeschlagene logarithmische Ableitungen. Hier werden Ableitungen aus Messwerten geschätzt. Die drei Gleichungstypen sind `y'=a+b y²`, `y'=a y+b y²` und `y'=(a+b x+c x²)y`. Die Lösungsvorschläge beschränken sich auf reelle, explizit rekonstruierbare Zweige. Die nachgelagerte Parameterschätzung kann die Differentialgleichung verändern.
4. **Symbolische Zerlegung.** `ComposedCoordinateSearch`, `NestedSeparableFits` und die erste Strukturrekonstruktion behandeln bereits Kompositionen, separierbare Modelle und quadrierte Antworten. Die neue Suche entfernt eine mögliche äußere Logarithmus- oder Wurzeloperation, bestimmt eine innere Fläche mit Kreuztermen und optionalem Sinus und Kosinus und stellt die äußere Funktion als portablen Formelbaum wieder her. Die quadratische Wurzelvariante überlappt mit dem Bestand.
5. **Rekursive Suche.** `RecursiveFormulaSearch` variiert vorhandene Formelbäume. Die neue Quelle führt stattdessen eine begrenzte Suche auf transformierten Messwerten aus. Sie löst Teilprobleme für Quotienten, Produkte, Kehrwerte und vorzeichenbewusste Logarithmen bis Tiefe zwei und setzt die Umkehrungen in umgekehrter Reihenfolge zusammen. Eine weitere Suche passt lokale Ableitungen an `a+b/(1+x²)` an und integriert den Ausdruck. Die Blattmodelle sind affin oder quadratisch. Eine separate lokale Vorarbeit zu adaptiver Inversion und affinen Blättern wurde beim Bestandsvergleich berücksichtigt. Sie ist im Vergleichscommit nicht enthalten.

Alle Verfahren verwenden nur den Fit-Anteil. Eine univariate Steigung bei mehreren Eingängen ist eine Hypothese über eine Projektion. Sie ist keine bedingte partielle Ableitung. Die Funktion muss nach Rücktransformation auf allen Fit-Zeilen den Vorfilter `2e-5 * (1+abs(y))` bestehen. Der Anbieter liefert höchstens 16 portable Formeln an den gemeinsamen Fitter und die beiden internen Validierungsgruppen zurück.

## Versuchsaufbau und Einschränkungen

- Das bekannte Panel umfasst 256 Familien mit jeweils drei Ziehungen. Die Teilmenge von 444 Fällen aus 171 Familien stammt aus der früheren Diagnose ohne passenden Ranglisteneintrag. Fünf davon löst inzwischen die Basis aus PR #1767.
- Für die unabhängige Prüfung wurden aus 1.065 syntaktischen Gruppen die beiden früheren Panels mit je 256 Familien sowie die zuletzt verwendeten 64 Familien entfernt. Von 489 verbleibenden Gruppen wurden vor der Auswertung 80 per gesalzener Hashsortierung ausgewählt. Pro Familie gibt es zwei neue Seeds. Alle Prüfziele stimmen mit den regenerierten Referenzen innerhalb der Toleranz überein. Eine Ziehung hat neun Eingänge und überschreitet die Schnittstellengrenze von acht. Sie bleibt im Protokoll als `UNSUPPORTED_WIDTH`. Algebraisch äquivalente Ausdrücke können verschiedene Gruppenschlüssel besitzen.
- Die 15 neuen synthetischen Familien sind gezielte Funktionsprüfungen. Pro Familie gibt es drei saubere und eine im Training mit Gaußrauschen der Standardabweichung 0,0001 gestörte Ziehung. Je 128 Trainings- und 192 externe Beobachtungen. Die erste Achse liegt extern außerhalb des Trainingsintervalls. Die Testfunktionen sind auf die Mechanismen abgestimmt.
- Hauptvergleich und Einzelversuche verwenden das breite Profil aus `Compare.java`. Die Provider teilen sich das unveränderte Standardbudget mit je 20 Millionen Einheiten für Erzeugung und Fit. Jeder Suchaufruf hat eine kooperative Frist von 30 Sekunden. Für jede Variante arbeiten mehrere JVMs mit je einem aktiven Prozessor und 768 MiB Heap nacheinander mehrere Aufgaben ab. Deshalb sind Laufzeiten nicht direkt mit den früheren Kaltstarts vergleichbar.
- Die Endauswahl verwendet `parsimonious()`, sonst `best()`. Ein Treffer verlangt eine endliche Java-Vorhersage mit Fehler höchstens `1e-8 + 1e-6 * abs(y)` an jedem externen Punkt. Diese Prüfung belegt keine symbolische Gleichheit. Eine zurückgegebene Auswahl bei erschöpftem Budget bleibt in der Hauptwertung.
- Für die Einzelversuche wird zunächst mit identischer interner Aufteilung geprüft, welche Methode überhaupt Kandidaten liefert. Für diese Fälle startet die vollständige Suche mit Basis und Einzelmethode. Bei leerem Vorschlag wird die Basisentscheidung übernommen. Das setzt voraus, dass eine leere letzte Quelle keinen Beitrag zur Auswahl leistet. Im gemeinsamen Vergleich werden beide Varianten auf allen unterstützten Fällen tatsächlich ausgeführt. Die Einzeleffekte lassen sich wegen Überschneidungen und gemeinsamer Budgets nicht addieren.

## Reproduktion

Vom Repository-Stamm mit Java 25, Maven und Python 3.12 ausführen. Die [fixierte öffentliche Quelle und Python-Abhängigkeiten](../structure-reconstruction-20261220/README.md#reproduktion) entsprechen dem vorigen Versuch. Der Ausgabeordner muss neu sein.

```bash
bash docs/research/recursive-structure-20261220/reproduce.sh "$ERBENCH" /tmp/recursive-run
```

Der optionale dritte Parameter ist die lokale historische Datei `cases.tsv` mit der Spalte `id` für die 444 Fälle. Ohne sie entfallen deren gesonderte Auswertung und die Einzelversuche auf dieser Teilmenge. Der Gesamtvergleich über alle 768 Fälle ist davon unabhängig. Die Einzelmessungen bleiben im Ausgabeordner. `aggregate.tsv` enthält die Zusammenfassung, `pairs.tsv` die verbundenen Ergebnisse und `methods.tsv` die isolierten Stufenmessungen.

Für die Anwendung ist `--provider structure-reconstruction,recursive-structure` die gemessene Kombination. In Java lässt sich über `new RecursiveStructureCandidates(RecursiveStructureCandidates.Method.COEFFICIENTS)` auch ein einzelner Suchweg auswählen. Die Standardprofile bleiben unverändert.
