# Wann die Umkehrung eines Restfehlers hilft

**Unter den Zeitgrenzen der jeweils vorigen Einzelmessung kommen je Reihe zwei symbolische Treffer hinzu. In Reihe 1 und 2 geht je ein anderer Treffer verloren.** Die Daten belegen damit einen Nettozuwachs. Verlustfreiheit unter den individuellen Grenzen ist offen.

## Vergleich der gespeicherten Ausgaben

Die Referenz ist der [vorige Ausbau der automatischen Auswahl](../adaptive-refinement-20261229/README.md). Je Reihe wurden dieselben 10.000 ERBench-Ausgaben und 1.152 internen Blindaufgaben gepaart. Die 1.111 historischen Fehler sind eine feste Teilmenge von ERBench, in der die Referenz schon 34 Aufgaben löst. Wiederkehrende Aufgaben in verschiedenen Reihen sind keine unabhängigen neuen Treffer.

| Reihe | ERBench vorher | Gewonnen | Verloren | ERBench nachher | Von den 1.111 nachher | Interne Blindaufgaben vorher und nachher |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 3.493 | 2 | 1 | 3.494 | 35 | 529 |
| 2 | 3.492 | 2 | 1 | 3.493 | 35 | 526 |
| 3 | 3.489 | 2 | 0 | 3.491 | 36 | 526 |

Gemessen wurde die Nachbearbeitung der gespeicherten Eingangsformel durch `ScientificSearch.refine` im Profil `SYMBOLIC_REGRESSION`. Beide Stände erhielten dieselbe Zusicherung für reelle Kehrwerte. Der Java-Kern kennt nur die Formel, die Trainingsmatrix und das Zeitbudget. Jede fünfte Zeile bleibt für die Bestätigung zurück. Die externe Bewertung erfolgte nach der Auswahl. Die vollständige Ausgangssuche wurde nicht wiederholt.

Für jeden Aufruf diente die gemessene CPU-Zeit des früheren Aufrufs als Grenze. Ein JVM-Aufwärmprogramm mit synthetischen Beispielen lief vorab. Das Einlesen der Daten, die Konstruktion des Suchobjekts und die externe Auswertung liegen außerhalb der Messung. Die Reihenfolge der Aufgaben wurde je Reihe mit festem Startwert variiert. Der Java-Kern prüft die Zeit kooperativ. Auch der äußere Aufrufer prüfte die Thread-CPU-Zeit. Bei Überschreitung oder internem Zeitablauf zählte ausschließlich die ursprüngliche Eingangsformel. Eine Einsparung bei einer Aufgabe kann keine andere Aufgabe finanzieren.

Die äußere Grenze wurde in 409, 278 und 278 der je 11.152 Fälle überschritten. Der Treffer für `densities_9` kam in Reihe 1 nicht zustande (376 statt 240 µs). In Reihe 2 war `oeis_2149` betroffen (2,70 statt 1,36 ms). Bei gemeinsamer Grenze von einer CPU-Sekunde je Nachbearbeitung ergaben sich 3.495, 3.494 und 3.491 symbolische Treffer ohne Verlust. Für diese Gegenprobe wurde jede identische Eingabe einmal verarbeitet und den Reihen zugeordnet.

Die numerischen Treffer blieben in allen drei Reihen unverändert. Von den 1.111 historischen Fehlerfällen ließen sich 1.108, 1.108 und 1.107 als Formelbaum nachbearbeiten. Bei den übrigen zählte unverändert die gespeicherte Ausgabe. Die 100 zu überprüfenden Paare aus Aufgabe und Formel wurden im Originalauswerter zweimal seriell geprüft. Die Ergebnisse stimmten überein. Bei einem vorangehenden parallelen Versuch hatten zwei bereits zuvor gelöste Polynome abweichende Wiederholungen. Die beiden neuen Treffer waren in beiden Versuchen stabil.

Bei erneuter Zeitbegrenzung **beider** Implementierungen auf dieselben Einzelbudgets ergaben sich gegenüber dem erneut ausgeführten Vorgänger 5/0, 6/1 und 5/0 Gewinne/Verluste. Auch der Vorgänger verfehlte teils die eigenen früheren Zeiten. Diese Differenzen enthalten daher zurückgewonnene alte Treffer. Für die Frage nach dem Erhalt aller bisherigen Lösungen ist die gespeicherte Referenz maßgeblich.

## Sechs Änderungen im Java-Kern

1. Die Nachbearbeitung behält eine bereits validierte Auswahl, wenn spätere optionale Prüfungen das Zeitlimit erreichen. Expliziter Abbruch verwirft die Auswahl. Die laufende Suche behält ihre eigene Abschlussprüfung.
2. `INVERSE_RESIDUALS` sucht in einer begrenzten Familie von Produkten und Quotienten nach einem Einfluss fehlender Eingaben. Sie prüft durch Multiplikation umgestellte Gleichungen und bestätigt die Vorschläge auf der ursprünglichen Zielskala.
3. `COMPOSITE_CONSTANTS` prüft kurze Ausdrücke für gerundete Konstanten sowie einfache Exponentialbasen.
4. `FormulaRefinement.Result.families()` gruppiert Identitäten auf dem gemeinsamen reellen Definitionsbereich. Ein ausschließlich numerisch passender Kandidat bildet eine eigene Hypothese.
5. Die exakte Interpolation nutzt bei ganzzahligen Beobachtungen geprüfte Ganzzahlarithmetik. Der allgemeine exakte Weg bleibt verfügbar. Die Automatik kann nach einem bestätigten Treffer früh enden.
6. `AUTO` berücksichtigt die Restzeit und vermeidet redundante Diagnosen. Die Schätzwerte von 160 und 300 µs beruhen auf einem separaten Kalibrierteil mit 64 Fällen. Explizit angeforderte Verfahren bleiben der allgemeinen Zeitgrenze unterworfen.

Die beiden zusätzlichen Suchstufen sind im Profil `SYMBOLIC_REGRESSION` automatisch verfügbar. `STANDARD` lässt sie ausgeschaltet. Der [Leitfaden](../../search-clients.md) erklärt die Steuerung über das SDK, die Kommandozeile und die Workbench.

## Zwei Erfolge und eine Grenze des Verfahrens

Bei `densities_26` rekonstruiert der Kern `0.9^x / (x · ln(10))` aus gerundeten Faktoren. Bei `syneq_1833` ergänzt er `sqrt(x_2) · (1 + 2/x_3) / (x_0 · x_3 + x_2)`. Beide bisherigen Formeln erreichten bereits die numerische Toleranz der externen Prüfung. Der maximale absolute Fehler der zweiten sinkt auf den 40 externen Punkten von 0,0000612075 auf null.

Bei `syneq_1108` fehlt der gefundenen Formel `B = sin(x_1) + log(x_2)` die Variable `x_0`. Mit unverrauschten Antworten y gilt `(B − y) · x_0² · log(x_2) = 1`. Die Abweichung der 60 Trainingswerte von der vollständigen Formel ist im quadratischen Mittel rund 31.451-mal so groß wie die Korrektur. Bei 26 Zeilen hat der beobachtete Rest das falsche Vorzeichen. Eine Kontrollrechnung mit den gleichen Eingaben und synthetisch unverrauschten Antworten findet den Term auf allen 60 Zeilen exakt. Diese Rechnung ist von der Trefferzählung ausgeschlossen.

## Unabhängige Kontrolle

Auf 128 zurückgehaltenen synthetischen Aufgaben aus acht Gruppen stieg die symbolische Trefferzahl bei individueller Zeitgrenze von 81 auf 104 und die numerische von 112 auf 125. Es gab keine Verluste. Von den 23 zusätzlichen symbolischen Treffern entfielen 15 auf fehlende Eingaben und acht auf Konstanten. 16 Aufrufe waren verspätet. Die Familien entsprechen den getesteten Verfahren. Die Übertragbarkeit auf beliebige unbekannte Aufgaben bleibt offen. Bei 96 gestörten Varianten aus der Kalibrierung gab es keine Ersetzung.

## Zeitkontrolle nach der Aufteilung der Methode für inverse Residuen

Die Messungen oben beziehen sich auf den [ersten Stand des PR](https://github.com/carstenartur/Regelsuche/commit/f46783096ff8decdbc961d41c77208502d0d9ed2). Nach der Aufteilung der verschachtelten Suche blieben unter der gemeinsamen Zeitgrenze alle 11.198 Entscheidungen einschließlich der Formeln identisch. Bei 471 simulierten Abbruchpunkten auf den zwölf untersuchten Aufgaben stimmten Kandidaten, Abbruchstatus und Anzahl der Zeitabfragen überein.

Die erneute Messung mit den ursprünglichen individuellen CPU-Grenzen ergab 3.494, 3.494 und 3.491 symbolische ERBench-Treffer. In jeder Reihe kamen dieselben zwei Treffer hinzu. In Reihe 1 ging erneut `densities_9` verloren. Diesmal blieb `oeis_2149` in allen drei Reihen erhalten. Unter den 1.111 historischen Fehlern waren damit 35, 36 und 36 Treffer. Die numerische Wertung und alle 1.152 internen Blindaufgaben je Reihe blieben unverändert. Von den je 11.152 Aufrufen waren 486, 762 und 128 verspätet.

Die Wiederholung auf den bereits ausgewerteten 128 synthetischen Fällen ergab unter denselben individuellen Grenzen 106 symbolische und 125 numerische Treffer ohne Verlust. Sechs Aufrufe waren verspätet. Die schwankenden Zahlen bei unveränderter Auswahl unter der gemeinsamen Grenze zeigen die Empfindlichkeit gegenüber den kurzen Fristen. Die Wiederholung liefert keine unabhängige Bestätigung eines zusätzlichen Verfahrensgewinns.
