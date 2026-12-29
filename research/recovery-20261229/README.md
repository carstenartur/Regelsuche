# Symbolische Nachbearbeitung auf drei gespeicherten Messreihen

Am 29. Dezember 2026 lieferte eine eingeschränkte Auswahl **6 zusätzliche Treffer aus den 20 Kandidaten**. Mit einer weiteren Aufgabe waren es sieben neue Treffer je Lauf. In den gespeicherten Messreihen ging kein symbolischer oder numerischer Treffer verloren. Die Regel entstand nach Sichtung der Ergebnisse. Der Befund ist explorativ.

## Vergleich

Grundlage war [der Stand von PR 1813](https://github.com/carstenartur/Regelsuche/commit/4a8b3475e033a68af15abb6b1e64d9dcd2efbf2d) mit den [neun früheren Verbesserungen](../constant-refinement-20261228/README.md). Die Auswahl verwendet ausschließlich die gespeicherte Ausgabe und Trainingswerte. Aufgabenname, Referenz, Altwertung und externe Stichprobe stehen dem Java-Verfahren nicht zur Auswahl zur Verfügung.

| Lauf | ERBench vorher | Nur Skalierung | Skalierung und eingeschränkte Logarithmen | Symbolisch verloren | Numerisch vorher und nachher | Blind vorher und nachher |
|---|---:|---:|---:|---:|---:|---:|
| 1 | 3.466 | 3.469 | 3.473 | 0 | 4.515 | 529 |
| 2 | 3.465 | 3.468 | 3.472 | 0 | 4.514 | 526 |
| 3 | 3.462 | 3.465 | 3.469 | 0 | 4.513 | 526 |

Die drei gespeicherten Läufe umfassen je 10.000 ERBench-Aufgaben und 1.152 interne Blindaufgaben. Die Wiederholungen gewinnen dieselben sieben Aufgaben. Die mittlere lokale Recovery steigt von 34,643 % auf 34,713 %. Alle neun früheren Verbesserungen bleiben erhalten. Im Blindpanel bleibt jede Ausgabe unverändert. Dort ergeben sich numerisch 654, 651 und 651 Treffer.

## Auswahlregeln im Java-Kern

1. Die vorab festgelegte breite Regel `selectedForReplay()` priorisiert gemeinsame Skalierungen und dreht andernfalls alle erreichbaren äußeren Logarithmen um. Sie gewinnt 17 der 20 Kandidaten und insgesamt 29 je ERBench-Lauf, verliert aber je 578 bisherige Treffer und zusätzlich 22, 20 und 18 im jeweiligen Blindlauf. Sie dient nur dem Vergleich. Die Aufgaben `syneq_1372`, `syneq_3526` und `syneq_3926` bleiben auch mit dieser Regel ungelöst.
2. `selectedConservatively()` übernimmt nur validierte gemeinsame Skalierungen. Die Koeffizienten von `densities_3` entsprechen nach Normierung 1, 6, 12, 8, also dem Binom (1 + 2x)³. Bei `densities_9` und `densities_27` ergibt sich der Faktor 2/π beziehungsweise 1/π vor 1/(1+x²). Alle drei gewinnen.
3. `selectedForPositiveRealLogs()` erlaubt zusätzlich die Ersetzung von log(1/z) durch −log(z), wenn jede umzuschreibende äußere Logarithmusfunktion bereits diesen Kehrwert hat. Innere Terme bleiben erhalten. Es werden keine neuen Kehrwerte eingeführt. Für diese Methode muss der Aufrufer den positiven endlichen reellen Bereich für z und 1/z sicherstellen. Bei komplexen Hauptwerten kann die Gleichung scheitern, etwa bei z = −1.

Unter den 20 gewinnen so zusätzlich `syneq_533`, `syneq_1314` und `syneq_2460`. Bei der weiteren Aufgabe `syneq_3616` wird log(1/log(x)) durch −log(log(x)) ersetzt. Von elf logarithmischen Änderungen gewinnen vier. Zwei bereits erfolgreiche Formeln bleiben Treffer, fünf bleiben Fehlschläge. In 480 Prüfungen je Trainings- und externer Stichprobe waren Argument und Kehrwert positiv und endlich. Das belegt die Bedingung nur für die vorliegenden Werte.

Der Einstieg `ScientificFormula.recoveryAlternatives(...)` liefert Original, Vorschläge und Diagnosen getrennt. Der Standardprädiktor bleibt unverändert. Neben gemeinsamer Normierung quadratischer und kubischer Ausdrücke und den Logarithmusvarianten enthält der Kern eine Residuenprüfung für fehlende Variablen, die Extraktion gemeinsamer Wurzelfaktoren, eine beschränkte Suche nach ganzzahligen Relationen und eine hochpräzise Prüfung übergebener Exponentialterme. Diese vier Diagnosewege ersetzen die Ausgabe in den geprüften Regeln nicht. Für die archivierten Formeln waren keine gesonderten hochpräzisen Exponentialterme übergeben worden. Die Funktion ist durch gezielte Tests abgedeckt.

## Messverfahren und Grenzen

Die 33.456 gespeicherten Zeilen wurden aus den Ausgangsarchiven rekonstruiert. Identische Eingaben und Formeln wurden zusammengefasst. Von 11.198 unterschiedlichen Aufträgen behielt der Adapter 83 nicht unterstützte Ausgaben unverändert bei. Die Schutzgrenze pro Nachbearbeitung betrug eine Sekunde Thread-CPU-Zeit. Keine lief ab. Die breite Auswahl war mit den archivierten Java-Vorschlägen identisch.

Für die Vereinigung der 20 Kandidaten mit allen 14 von der eingeschränkten Regel geänderten Formeln wurden 28 verschiedene Aufgaben geprüft. Der originale ERBench-Auswerter prüfte jede alte und neue Formel zweimal. Alle 112 Einzelentscheidungen bestätigten die archivierten Werte. Sonstige Wertungen der breiten Auswahl stammen aus dem überprüften Archiv. Für unveränderte Ausgaben wurden die gespeicherten Wertungen beibehalten. Die numerische Prüfung verwendet die externe Stichprobe mit der Toleranz 1e-8 + 1e-6 mal Betrag des Zielwerts. Bei `syneq_3517` bleibt ein vorheriger numerischer Fehler bestehen.

Die eingesetzten Operatoren, Ausgabeschreibweisen und Testdaten sind für die Auswertung relevant. Dieser Vergleich misst allein die Nachbearbeitung gespeicherter Ausgaben. Über bisher unbekannte Aufgaben oder den Gesamterfolg einer neuen Suche mit festem CPU-Budget erlaubt er keine Aussage.

Der [aktuelle Vergleich](../inverse-refinement-20261229/README.md) prüft die nächste Ausbaustufe mit individuellen CPU-Grenzen.
