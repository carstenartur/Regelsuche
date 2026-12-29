# Regelsuche · Automatische Verfahrenswahl, CPU-Zeit und symbolische Treffer

29. Dezember 2026 · Java 25 · Zwischenstand auf dem Commit `4a8b3475e033a68af15abb6b1e64d9dcd2efbf2d` aus PR 1813 mit dem vorherigen Architekturpatch

**Bei einer gemeinsamen Obergrenze von einer CPU-Sekunde für die Nachbearbeitung gewinnt die symbolische Regression 20 von 10.000 ERBench-Aufgaben pro Messreihe hinzu und verliert keine.** Die mittlere symbolische Trefferquote steigt von 34,713 % auf 34,913 %. Das sind 0,200 Prozentpunkte. Auf den internen Blindaufgaben ändert sich kein Ergebnis. Für eine strengere Grenze anhand der tatsächlich verbrauchten Zeit pro Einzelaufgabe gelten die gesonderten Zahlen weiter unten.

## Welche Aufgaben profitieren?

| Gespeicherte Messreihe | ERBench vorher | ERBench nachher | Gewonnen / verloren | Davon Treffer in den 1.111 historischen Fehlerfällen vorher → nachher | Blind vorher → nachher |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 3.473 | 3.493 | 20 / 0 | 16 → 34 | 529 → 529 |
| 2 | 3.472 | 3.492 | 20 / 0 | 16 → 34 | 526 → 526 |
| 3 | 3.469 | 3.489 | 20 / 0 | 16 → 34 | 526 → 526 |

Die drei Reihen enthalten dieselben 20 zusätzlichen Aufgaben. 17 stammen aus OEIS, zwei aus Eponymous und eine aus Syneq. 18 gehören zu den 602 Fällen mit langen Dezimalzahlen innerhalb der 1.111 numerisch korrekten historischen Fehlerfälle. Diese Teilmenge war bereits in den 10.000 Aufgaben enthalten. Alle bisherigen neun Gewinne der Konstantenregel und sieben Gewinne der erweiterten Nachbearbeitung bleiben erhalten. Von den früher separat markierten 20 Kandidaten waren bereits sechs erfolgreich. In dieser speziellen Liste kommt kein weiterer hinzu.

Zwei Gewinne außerhalb der 1.111 verbessern zusätzlich die numerische Wertung auf externen Punkten. `oeis_958` und `oeis_2698` erhöhen die Zahlen von 4.515 / 4.514 / 4.513 auf 4.517 / 4.516 / 4.515. Es geht kein numerischer Treffer verloren.

### Zwei konkrete Ursachen

Bei `eponymous_18` blieb die Struktur unverändert. Der Kern erkannte den Faktor `0.00555555555556` als `1/180`. Bei `eponymous_109` verschwand ein bei der Anpassung entstandener linearer Summand der Größe `7.598494977354577E-17 * x_0`. Die neue Formel lautet `1/2 + (1/2) * tanh(x_0 / 2)`. Beide Formeln stimmen auf den externen Prüfdaten weiterhin numerisch mit den Vorgaben überein.

Die rationale Rekonstruktion liefert 25 zur Ausgabe gewählte Varianten, von denen der Originalauswerter 20 zusätzlich anerkennt. Sie sucht unter anderem Kettenbruchnäherungen mit Nennern bis 1.024. Für vorhandene Polynome einer Variablen bis Grad sechs kann der Kern die Koeffizienten aus exakt darstellbaren Beobachtungen rekonstruieren. Dafür verlangt er mindestens zwei weitere, von der Anpassung verschiedene Stützstellen zur Bestätigung. Der Java-Kern erhält weder die Sollformel noch die Wertung oder den Aufgabennamen.

## Was die drei Änderungen bewirken

1. **Verfahren automatisch auswählen.** `AUTO` berücksichtigt den Formelbaum, die verwendeten Spalten und die Abweichungen auf den Anpassungsdaten. Jede fünfte Zeile bleibt bei dieser Vorauswahl außen vor. `skipped()` nennt die Gründe je Baum. Eine explizite Aktivierung umgeht diese Vorauswahl, die fachlichen Voraussetzungen bleiben bestehen.
2. **Kosten je Verfahren messen.** `costs()` liefert Aufrufe, erzeugte und zugelassene Kandidaten, erfolgreiche Prüfungen, Beteiligung an der Auswahl und exklusive CPU-Nanosekunden des aufrufenden Threads. Gemeinsame Bewertung und interne Versuche lassen sich nicht pauschal einzelnen Vorschlägen zurechnen. Aus der Beteiligung allein ergibt sich kein isolierter Nutzen einer Stufe.
3. **Den Standard anhand der Ergebnisse einstellen.** Zu den sieben Basisfamilien kommen die automatische gemeinsame Skalierung, symbolische Konstanten und rationale Rekonstruktion. Die Filter schützen insbesondere echte Dezimalzahlen. Wer bestehende `EquationSearchOptions` importiert, übernimmt weiterhin deren bisherige Auswahl ohne stillschweigende zusätzliche Nachbearbeitung.

### Profilwahl und Definitionsbereich

| Variante | Symbolische Treffer in Reihe 1 / 2 / 3 | Gewinne / Verluste gegenüber bisheriger aktiver Variante | CPU-Sekunden aller unterstützten Aufträge |
| --- | --- | ---: | ---: |
| Bisheriges `SYMBOLIC_REGRESSION` mit Bereichszusage | 3.473 / 3.472 / 3.469 | 0 / 0 | 36,245 |
| Neues `SYMBOLIC_REGRESSION` mit derselben Zusage | 3.493 / 3.492 / 3.489 | 20 / 0 | 4,980 |
| Neues `STANDARD` ohne Bereichszusage | 3.489 / 3.488 / 3.485 | 20 / 4 | 1,641 |
| Neue symbolische Regression mit Zusage und `REAL_NORMALIZATION` | 3.502 / 3.501 / 3.498 | 29 / 0 | 5,752 |

**Gegenüber dem früheren Standard gewinnt der neue Standard 23 Aufgaben ohne Verlust** je Reihe. Er übernimmt drei Gewinne der gemeinsamen Skalierung und die 20 neuen Treffer. Gegenüber der aktiven symbolischen Regression fehlen ihm vier Logarithmusumformungen bei `syneq_533`, `syneq_1314`, `syneq_2460` und `syneq_3616`. Die dafür nötige Zusage darf nur gesetzt werden, wenn für alle betroffenen Terme im vorgesehenen Definitionsbereich sowohl z als auch 1/z endlich, positiv und reell sind. Positive Trainingswerte allein reichen nicht aus.

Der Hauptvergleich übernimmt die frühere Zusage für beide Versionen. Bei echten Daten ohne diese Garantie eignet sich der Standard. Der Aufruf für den Hauptvergleich mit einer gespeicherten `ScientificFormula original` und den Trainingsdaten `x` und `y` lautet

```java
var engine = ScientificSearch.builder()
        .profile(SearchProfile.SYMBOLIC_REGRESSION)
        .positiveRealReciprocals(true)
        .cpuBudget(java.time.Duration.ofSeconds(1))
        .build();
var result = engine.refine(original, x, y);
System.out.println(result.selected().expression());
result.costs().forEach(System.out::println);
System.out.println(result.skipped());
```

## Wofür reicht die CPU-Zeit?

Es liegen 33.456 gespeicherte Entscheidungen vor, je Reihe 10.000 ERBench-Aufgaben und 1.152 interne Blindaufgaben. Gleichartige Aufträge wurden anhand von Panel, Aufgaben-ID, Hash der Trainingsmatrix und Eingangsformel zusammengefasst. Auf 11.152 Matrizen entfielen 11.198 unterschiedliche Aufträge. Der Import unterstützt 11.115 davon. In den übrigen 83 Fällen bleibt die bisherige Ausgabe stehen. Jede Variante wurde für jeden unterstützten Auftrag einmal gemessen und anschließend den Vorkommen in den drei Reihen zugeordnet.

Die Messung verwendet `ThreadMXBean` auf dem Java-Plattformthread, eine eigene JVM je Variante, 256 Aufwärmeinträge und dieselbe Obergrenze von einer Sekunde. Alle vier Varianten blieben im regulären Vergleich darunter. 9.145 Aufträge liefen mit der neuen symbolischen Regression schneller und 1.970 langsamer. Elf der 20 Gewinne benötigten höchstens die zuvor gemessene Einzelzeit, neun benötigten mehr. Die 1.111 Fehlerfälle ergaben 1.113 verschiedene Aufträge. Für die 1.109 unterstützten Aufträge in dieser Teilmenge sank der Verbrauch von 2,658 auf 0,961 CPU-Sekunden.

Erfasst wird die erneute Nachbearbeitung. Die frühere Formelsuche, das Laden, der Formelexport und die externe Wertung sind ausgeklammert. Der Vergleich belegt keine Beschleunigung der vollständigen Suche. Auch die Zeit einer einzelnen JVM-Ausführung kann durch Aufwärmung und Laufzeitoptimierungen schwanken.

### Strengere Probe mit der gemessenen Zeit je Aufgabe

Hier bekommt die neue Nachbearbeitung für jeden Auftrag nur die CPU-Nanosekunden, die die alte Version bei diesem Auftrag tatsächlich verbraucht hatte. Bei Abbruch oder einer auch nur um eine Nanosekunde verspäteten Ausgabe zählt die unveränderte Eingangsformel. Die frühere Nachbearbeitung steht dann nicht kostenlos als Rückfall zur Verfügung. Dem Java-Aufruf werden nur die Zeitvorgaben zugeordnet. Die Auswertung verifiziert, dass jede rechtzeitige Ersetzung einer bereits bewerteten Formel des Hauptvergleichs entspricht.

| Zeitmessung des neuen Kerns | ERBench gewonnen / verloren | Davon in den 1.111 gewonnen / verloren | In mindestens einer Zeile verlorene Aufgaben |
| --- | ---: | ---: | --- |
| 1 | 5 / 3 | 4 / 3 | `densities_9`, `syneq_533`, `syneq_2460` |
| 2 | 11 / 1 | 9 / 1 | `syneq_1314` |
| 3 | 8 / 2 | 7 / 2 | `syneq_2460`, `syneq_3616` |

Jede Zeitmessung wurde auf alle drei gespeicherten Reihen angewendet. Innerhalb einer Zeitmessung sind die Änderungen in allen drei Reihen gleich. Auf den Blindaufgaben gab es auch hier keine Gewinne oder Verluste. Die vier Aufgaben `eponymous_109`, `oeis_2149`, `oeis_2698` und `oeis_2885` wurden in allen drei Zeitmessungen zusätzlich getroffen. Bei fünf verschiedenen früheren Treffern war mindestens einmal das Zeitfenster zu klein. **Unter der individuellen Zeitgrenze ist das Ziel ohne Verluste nicht erreicht.**

Java prüft die Zeit kooperativ. Auch nachdem verspätete Ergebnisse bei der Wertung ausgeschlossen wurden, war der tatsächliche Aufruf für 2.164 / 1.680 / 2.027 der 11.115 unterstützten Eingaben länger als der jeweilige Referenzwert. Davon zeigten 1.435 / 1.157 / 1.338 eine abgelaufene Frist im Kern. Die äußere Messung enthält zusätzlich den Aufrufrahmen. Die strenge Probe ist damit ein Test auf rechtzeitig verfügbare Ausgaben. Sie garantiert keine harte Unterbrechung auf die Nanosekunde. Ein bloßes nachträgliches Verwerfen teurerer Ausgaben des regulären Vergleichs ergäbe 11 Gewinne und zwei Verluste je Reihe.

Die ersten Versuche zeigten, dass einfache Logarithmusumformungen schon bei wenigen hundert Mikrosekunden scheitern können. Die finale Fassung fragt deshalb in der Vorauswahl, bei der Prüfung der Kehrwerte und beim gemeinsamen Kandidatenvergleich die Uhr in Blöcken von acht Zeilen ab. Sie prüft weiterhin jede Beobachtung. Vor der Annahme folgt eine abschließende Zeitprüfung. Die Messungen rechtfertigen keine Garantie für sehr kurze Fristen.

## Gegenproben und Grenzen

- **Echte Dezimalzahlen.** Die erste Näherungsregel gewann 29 der 58 Entwicklungsfälle, ersetzte aber sieben korrekte Dezimalwerte. Deshalb muss die neue Darstellung auf jeder Zeile innerhalb von 64 Abständen benachbarter Gleitkommazahlen des Zielwerts liegen. Die Summe dieser Abstände darf sich weder auf den Anpassungszeilen noch auf den Bestätigungszeilen verschlechtern. Von der Summenregel ausgenommen sind Polynome, deren exakte rationale Übereinstimmung mit den gespeicherten binären Beobachtungen bereits geprüft wurde.
- **Unabhängig konstruierte Beispiele.** Die korrigierte Fassung gewann 29 Fälle bei 29 unveränderten Gegenbeispielen. Nach Festlegung der Regel kamen acht neue Brüche und acht neue Dezimalfälle mit Wurzel und Logarithmus hinzu. Alle acht Brüche wurden erkannt, alle acht Dezimalfälle blieben unverändert. Damit ergeben sich 37 Gewinne und kein Verlust in 74 Fällen, darunter fünf Polynomfälle mit ihren Kontrollen. Alle 9.472 zusätzlichen numerischen Prüfpunkte pro Version bestanden. Das sind gezielt konstruierte Fälle und keine verblindete Stichprobe aus einer neuen Aufgabenverteilung.
- **Formelschreibweise.** Die optionale reelle Normalisierung gewinnt weitere neun Treffer in den bekannten Daten. Eine ausgewogene Kontrolle verwendete bei zwölf verschiedenen Formeln jede der beiden Schreibweisen einmal als Referenz. Elf Gewinne stehen elf Verlusten gegenüber. Beide Darstellungen erzielen 13 von 24 Treffern. Bei 18.000 numerischen Vergleichen einschließlich der Negativkontrollen betrug der größte Unterschied zwei Gleitkommaschritte. Die Option bleibt bei `STANDARD` und `SYMBOLIC_REGRESSION` aus.
- **Kleine vollständige Suchen.** Bei 750 ms CPU-Limit je Aufruf trafen beide Profile vor und nach der Änderung fünf von acht unabhängig konstruierten Familien auf je 96 zusätzlichen Punkten numerisch. Gaußfunktion, verschobener Logarithmus und gedämpfte Schwingung verfehlten die Toleranz. Die acht Fälle prüfen den vollständigen Suchpfad. Sie ersetzen keinen Nachweis symbolischer Gewinne auf neuen Daten.
- **Wertung.** Alle 120 betroffenen Kombinationen aus Auftrag und Formel wurden je zweimal mit dem ursprünglichen `metrics.recovery` bewertet. Beide Entscheidungen stimmten jeweils überein. Unveränderte Ausgaben behalten ihre archivierte Wertung. Der externe numerische Vergleich verlangt endliche reelle Werte und pro Zeile einen Fehler von höchstens `1e-8 + 1e-6 * abs(y)`. Die symbolische Kennzahl kann auch konstante Differenzen oder Faktoren anerkennen. Sie beweist keine mathematische Identität.
- **Übertragbarkeit.** Die 1.111 Fälle waren Entwicklungsdaten, die bisherigen Blindfamilien inzwischen bekannt. Ein positiver Effekt auf neuen verblindeten Familien ist offen. Die drei gespeicherten Messreihen wurden ausgewertet, ohne die ursprüngliche Suche über alle Aufgaben erneut zu starten.

Der [aktuelle Vergleich](../inverse-refinement-20261229/README.md) prüft die nächste Ausbaustufe mit individuellen CPU-Grenzen.
