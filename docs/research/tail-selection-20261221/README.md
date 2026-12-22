# Regelsuche · Grenzwerte und Extremfehler auf ERBench

21. Dezember 2026 · Lokaler Folgeversuch zum [Definitionsbereichsvergleich](../domain-selection-20261221/README.md) auf Basis von [#1787](https://github.com/carstenartur/Regelsuche/commit/4835d91f35c9b6a3c4e5d92564b48c837277f5dc)

**Auf den 444 historischen Problemfällen sinkt die Zahl extremer Exportfehler von 27 auf 25 (−7,4 %).** Alle 38 bisherigen strengen numerischen Treffer bleiben erhalten. Keine zusätzliche Lösung erreicht die Treffertoleranz. Die 444 sind die Fälle ohne passenden Ranglisteneintrag im archivierten Lauf von `translated` und gehören zu den 768 Entwicklungsaufgaben.

| Öffentliche Stichprobe | Extrem vorher → nachher | Numerische Treffer vorher → nachher |
|---|---:|---:|
| 444 historische Fälle | 27 → 25 | 38 → 38 |
| 768 Entwicklungsaufgaben | 28 → 26 | 356 → 356 |
| 128 zusätzliche Aufgaben | 9 → 8 | 42 → 42 |
| Gesamt ohne Doppelzählung | 37 → 34 | 398 → 398 |

## Welche Fehler verschwinden?

| Aufgabe | Skalierter RMSE vorher | Nachher | Auslöser |
|---|---:|---:|---|
| syneq_888, historisch | 7,65 × 10¹¹¹ | 47,47 | Extremes Wachstum |
| syneq_252, historisch | nicht endlich | 0,06356 | Nichtendliche Probe |
| syneq_239, Zusatzpanel | nicht endlich | 0,66686 | Nichtendliche Probe |

Die vorangegangene Variante hatte 37 Extremfälle gegenüber ursprünglich 39. Die neue Verbesserung beträgt drei Fälle. Die Zahl der Aufgaben mit nichtendlichen Exportwerten fällt von zwölf auf zehn. Die Java-Auswertung kommt bei elf Aufgaben auf nichtendliche Werte. Die streng numerischen Treffer stimmen bei beiden Auswertungen überein.

## Was der Gewinn kostet

Von den 444 historischen Aufgaben erhalten 21 eine andere Formel. Neun Fehler sinken und zwölf steigen. Die drei symbolischen Treffer der Teilmenge bleiben erhalten. Insgesamt sinkt der Fehler zehnmal, steigt 14-mal und bleibt bei 872 Aufgaben gleich, darunter ein Wechsel zwischen zwei nichtendlichen Ergebnissen. Alle 198 symbolischen Treffer bleiben erhalten. Es kommt kein neuer Extremfall hinzu.

Bei syneq_4300 steigt der skalierte RMSE von 0,0000122 auf 1,415 und bei syneq_3491 von 0,00541 auf 44,0. Die bisherigen Formeln waren dort bereits außerhalb der strengen Treffertoleranz. Im Entwicklungspanel verbessert sich das 95. Perzentil von 6.307 auf 2.938, das 99. bleibt unendlich. Wegen dieser Verschlechterungen bleibt die Auswahl optional. Eine neue Einreichung ist aus diesem Versuch allein nicht begründet.

Die 60 gezielten Maven-Tests liefen ohne Fehler oder Auslassungen. Der Versuch prüft die Kombination der Auswahlregeln. Er isoliert den Beitrag des Komplexitätsgewichts nicht.

## Wie die vier Erweiterungen arbeiten

1. **Hebbare Singularitäten.** `ConditionedFormula.extension` weist Grenzwerte separat aus. Für x/x, sin(x)/x und (exp(x)−1)/x liefert sie an der Nullstelle eins. Für die erkannte Form exp(g(x)−a/√x) mit positivem a und dort stetigem endlichem g ist der rechtsseitige Grenzwert null. Die ursprüngliche Formel bleibt an der Lücke undefiniert. Echte Pole und mehrdeutige Grenzwerte werden nicht ergänzt.
2. **Asymptotik.** `TailSelection.characterize` misst die Änderung des Betrags entlang von Achsen bei verdoppeltem Abstand zum Rand. Das ist eine empirische Diagnose. Separat bestimmt `AsymptoticOrder` für unterstützte eindimensionale Ausdrücke die ganzzahlige Ordnung und das Vorzeichen des führenden Terms an beiden unendlichen Enden. Bei möglicher Auslöschung enthält sich das Verfahren. Diese zusätzliche analytische Diagnose wurde separat getestet und fließt nicht in den Vergleichswert ein.
3. **Äquivalente Darstellungen.** Die rekursive Suche vereinfacht unter anderem log(exp(x)), √(x·x), Quotienten von Exponentialfunktionen und deren Kehrwerte. Sie akzeptiert einen kürzeren Baum nur bei identischen binären Vorhersagen auf allen Trainingspunkten. Im Gesamtlauf wurde kein solcher Vorschlag übernommen.
4. **Gemeinsame Auswahl.** Nach der bisherigen Domänenprüfung werden aus höchstens zwölf Trainingszeilen je Achse beidseitige Probenpaare bei 12,5 und 25 sowie 50 und 100 Prozent der Breite erzeugt. Das Eingabeprädikat kann unzulässige Punkte ausschließen. Im Versuch gab es keine zusätzlichen Einschränkungen. Bei nichtendlichen Ergebnissen oder mehr als einer Million Mal der maximalen absoluten Trainingsantwort prüft der Kern bis zu 31 Alternativen. Die Wurzel des größeren Validierungs-NMSE darf höchstens das Vierfache der ursprünglichen erreichen, mit einer Untergrenze der Schwelle von 1e-10. Unter unauffälligen Kandidaten zählt die Summe aus logarithmischem Verlustverhältnis, logarithmischer Spitzenhöhe, empirischer Wachstumsordnung und logarithmischer Komplexität. Ein vollständiger Trainingstreffer oder ein vorheriger Modellwechsel schützt vor dieser Neuauswahl.

Die drei vermiedenen Extremfälle beruhen auf dem Wechsel der gesamten Formel aus der bestehenden Rangliste. Bei den endgültig gewählten Formeln griff keine Grenzwertregel. Ein separater Kontrolllauf mit der alten Formel von oeis_2436 bestätigt sechs rechtsseitige Fortsetzungen an null. Von 128 Punkten verfehlen weiterhin 122 die Toleranz. Das ist kein zusätzlicher Treffer.

## Budget und Reproduktion

Beide Auswahlen erhalten dieselbe einmal berechnete Rangliste pro Aufgabe. Die externe Matrix wird erst nach beiden Entscheidungen eingelesen. Je Suche gelten 768 Kandidaten, getrennt je 20 Millionen Arbeitseinheiten für Erzeugung und Anpassung, 30 Sekunden Suchfrist sowie höchstens 100.000 Modellprüfungen für die Auswahl einschließlich der Vorgängerauswahl. Acht Java-Prozesse mit je einem aktiven Prozessor und 420 MiB Heap. Alle 896 Suchen endeten regulär. Die tatsächlich verbrauchten Auswahlprüfungen steigen von 401.536 auf 641.976, maximal 20.054 pro Aufgabe. Summierte Auswahlzeiten steigen von 2,85 auf 4,01 Sekunden neben 1.290,41 Sekunden gemeinsamer Suche. Das entspricht rund 0,09 % Zusatzzeit im gemessenen Ablauf. Feste Ausführungsreihenfolge und JVM-Aufwärmung begrenzen die Aussagekraft der Zeitmessung.

Der RMSE wird durch den größten absoluten Abstand der Trainingsantworten vom Trainingsmedian geteilt, mindestens 1e-12. Als extrem zählt ein nichtendliches Ergebnis oder ein skalierter RMSE über einer Million. Jeder externe Punkt muss für einen Treffer die absolute Toleranz `1e-8 + 1e-6 * abs(y)` einhalten. Die Panels waren aus früheren Untersuchungen bekannt. Die Ergebnisse erlauben keine Aussage über private Wettbewerbsaufgaben.

Unter Linux mit Java 25, Maven und den [Python-Abhängigkeiten](../dynamic-residual-20261221/replay/requirements.txt) im gepatchten Checkout `bash docs/research/tail-selection-20261221/reproduce.sh` ausführen. Die Ausgabe nennt das Arbeitsverzeichnis. `paired.tsv` enthält alle gepaarten Ergebnisse. Die Rohspalten entsprechen dem Vorgängerbericht, wobei Spalte 23 die Anzahl der Fortsetzungen enthält. DOMAIN kennzeichnet eine nichtendliche Probe und kann auch eine numerische Grenze betreffen. Lokal wurden vorliegende Export- und Symbolbewertungen nur bei identischer Aufgabenkennung und identischem Ausdruck wiederverwendet. Die Reproduktion berechnet sie neu.

Implementierung und Auswertung mit OpenAI Codex.
