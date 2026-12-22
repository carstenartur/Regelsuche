# Regelsuche · Extrapolation und die 430 ungelösten Aufgaben

21. Dezember 2026 · Aufbauend auf dem lokalen Portfoliovergleich zu [PR #1774](https://github.com/carstenartur/Regelsuche/pull/1774)

**Empfehlung** Die symbolische Auswahl unverändert lassen. Für numerische Vorhersagen steht eine optionale punktweise Absicherung zur Verfügung. Bei strenger fachlicher Auslegung ist eine ausdrücklich gemeldete Enthaltung einer unbelegten Ersatzschätzung vorzuziehen. Die neue Absicherung fand keine zusätzliche korrekte Formel.

## Stabilität

Die 444 historischen Aufgaben umfassen 79.616 externe Punkte. Unter allen vier Prüfvarianten bleiben dieselben 14 historischen Treffer und dieselben 85 von 120 Treffern in den zusätzlichen Familien erhalten. Auch die vier jüngsten historischen Gewinne sind darunter.

| Strategie | Ungültige oder fehlende Punkte | Median | 95. Perzentil | Besser / schlechter |
|---|---:|---:|---:|---:|
| Bisherige Wahl | 878 | 0,02510 | 10,75 | – |
| Fester Formelwechsel nach Randprüfung | 624 | 0,03845 | 4,36 | 24 / 37 |
| Feste Wahl mit Enthaltung | 831 | 0,04201 | 9,85 | 26 / 45 |
| Punktweise bei Definitionsbereich und Wachstum | 0 | 0,02864 | 2,00 | 16 / 5 |
| Punktweise nur bei nicht endlichem Wert | 0 | 0,02413 | 3,67 | 11 / 0 |

Gemessen wurde der relative Normfehler je Aufgabe, also die euklidische Norm des Vorhersagefehlers geteilt durch die Norm der Zielwerte. Nicht endliche Ergebnisse zählen als unendlich. Die letzte Spalte zählt Änderungen um mehr als ungefähr ein Prozent nach der Regel kleinerer Fehler < 0,99 × größerer Fehler. Bei der Variante mit Enthaltung fehlen 831 Werte. Der Vergleich der beiden punktweisen Verfahren enthält dagegen auch die Ersatzwerte.

**Zielkonflikt.** Bei ausschließlicher Korrektur nicht endlicher Vorhersagen liefern alternative Modelle 510 Werte, der Trainingsmedian weitere 368. Extrem große endliche Werte bleiben erhalten, darunter ein relativer Normfehler von rund 4,35 × 10³⁰⁵. Beim zusätzlichen Wachstumsschutz kommen 835 Werte aus anderen Modellen und 831 aus dem Trainingsmedian. Gegenüber der Ausgangswahl fällt die Zahl der Aufgaben mit nicht endlichem Fehler oder einem relativen Fehler ab 1.000 von 17 auf 2. Der größte Fehler beträgt noch rund 32.709. Fünf Verschlechterungen sprechen gegen eine pauschale Aktivierung. Die beiden punktweisen Verfahren ändern keine der 17.280 Vorhersagen auf den 120 zusätzlichen Aufgaben. Diese Daten belegen somit keine allgemeine Verbesserung.

Die bisherige Problemaufgabe `51139771f9724f1b55a5f4dd` erhält an 16 Punkten eine alternative Prognose. Der relative Fehler bleibt bei 0,0708. Die Aufgabe bleibt ungelöst. Ein vollständiger Formelwechsel auf Verdacht verschlechterte 37 historische Aufgaben und ist deshalb nicht zu empfehlen.

## Was in den 430 Fällen steckt

Die 430 Fälle gehören zu 168 verschiedenen archivierten Formelfamilien. 121 Familien sind mit drei ungelösten Ziehungen vertreten, 20 mit zwei und 27 mit einer. Die folgende Tabelle ordnet jede Aufgabe genau einer Gruppe zu.

| Vorrangige Struktur | Fälle | Familien |
|---|---:|---:|
| Verschachtelte Funktionen mit variablem Nenner | 126 | 46 |
| Sonstige Nenner mit Funktionsaufruf | 116 | 45 |
| Übrige variable Nenner | 75 | 32 |
| Verschachtelte Funktionen ohne variablen Nenner | 51 | 21 |
| Sonstige Produkte mit Funktionsaufruf | 33 | 12 |
| Sonstige Funktionen mit mehrdimensionalem Argument | 15 | 5 |
| Ganzzahlfolgen | 14 | 7 |
| **Gesamt** | **430** | **168** |

Insgesamt enthalten 317 Fälle variable Nenner. Bei 195 davon enthält der Nenner selbst eine Funktion. In 269 Fällen kommen identische Teilausdrücke mehrfach vor. 177 enthalten verschachtelte Funktionsaufrufe und 309 mehr als eine aktive Variable. Diese Merkmale überlappen sich. In allen 430 Fällen gibt es externe Werte außerhalb mindestens eines aktiven Trainingsintervalls.

In 285 Fällen fehlt in der gewählten Formel mindestens ein Funktionsname der Referenz, darunter 146 mit fehlender Wurzel und 124 mit fehlendem Logarithmus. Bei 40 Fällen fehlt mindestens eine aktive Variable. Insgesamt sind 295 Fälle von mindestens einem dieser beiden Unterschiede betroffen. 52 Aufgaben haben bereits einen relativen Fehler unter 0,00001 und verfehlen trotzdem die punktweise Prüfung.

**Prioritäten für die weitere Suche**

1. Zähler und Nenner gemeinsam rekonstruieren, insbesondere bei Wurzeln, Logarithmen und zusammengesetzten Argumenten. Kandidaten vor der Auswahl auf Polstellen und ungültige Argumente prüfen.
2. Wiederkehrende Teilausdrücke als gemeinsamen Teilbaum mit gekoppelten Parametern anpassen. Die 269 Fälle sind eine Zielgruppe, keine Prognose für die Zahl möglicher Treffer.
3. Die 52 knappen Fehlschläge separat auf schlecht konditionierte Koeffizienten und lokale Fehler untersuchen. Für Fälle mit fehlenden Variablen zunächst prüfen, ob der betreffende Eingang bereits bei der Erzeugung verloren geht.
4. Eine neue, unberührte Vergleichsgruppe für Extremwerte anlegen, bevor Schwellenwerte oder Standardverhalten geändert werden. Die historischen Fälle sind Entwicklungsdaten.

## Vorgehen

Die optionale Java-Klasse `ExtrapolationGuard` arbeitet nach der bisherigen Auswahl. Sie verändert weder die Generatoren noch die Anpassung. Das Ergebnis erhält man durch `ExtrapolationGuard.select(result, trainX, trainY)`. Die unveränderten Trainingszeilen müssen in ursprünglicher Reihenfolge übergeben werden. Für die Orientierung dienen die beobachteten Extrema jeder Achse. Die Prüfung erweitert deren Abstand nach außen um 5, 20, 50, 100 und 200 Prozent der Spannweite. Bei ganzzahligen Achsen bleiben die Proben ganzzahlig. Konstante Achsen werden ausgelassen.

Geprüft werden höchstens 32 unterschiedliche Ausdrücke. Alternativen dürfen bei der schlechteren der beiden internen Validierungen höchstens den zehnfachen normierten Wurzelfehler des Gewinners oder 0,000001 erreichen, je nachdem, was größer ist. Bis zu acht unauffällige Modelle stehen zur Verfügung. Ein nicht endlicher Wert ist ein Definitionsbereichswarnsignal. Beträge über dem Millionenfachen des maximalen absoluten Trainingszielwerts mit Untergrenze 1e-30 lösen eine Wachstumswarnung aus. Diese Heuristik kann echtes exponentielles Wachstum treffen. Die endlichen Proben belegen keine allgemeine Sicherheit des Definitionsbereichs.

| Aufruf | Verhalten |
|---|---|
| `selected()` | Ein fester Ausdruck für die ganze Aufgabe. Bei Warnung wird nach Möglichkeit vollständig gewechselt. |
| `predict(row)` | Die feste Wahl mit weiteren Ausweichmodellen. Bleibt kein akzeptabler Wert, liefert der Aufruf ein leeres Ergebnis. |
| `forecast(row)` | Zuerst der bisherige Gewinner. Bei einem nicht endlichen Wert oder einer Wachstumswarnung folgen andere Modelle und zuletzt der Trainingsmedian. |
| `finiteForecast(row)` | Wie forecast, aber jeder endliche Originalwert bleibt erhalten. Wachstum wird nur gemeldet. |

Die beiden letzten Methoden geben den verwendeten Wert, seine Herkunft und den Auslöser zurück. Ein Median ist eine Ersatzschätzung. Er darf weder als Formellösung noch als Hinweis auf kleine Prognosefehler gelten. Leere Ergebnisse werden in der strengen Variante als Fehlschläge gezählt. Der externe Erfolg verlangt an jedem Prüfpunkt einen endlichen Wert mit absolutem Fehler höchstens 1e-8 + 1e-6 mal dem Betrag des Zielwerts.

## Strukturdiagnose

Die Auswahl der 430 Aufgaben beruht auf dem gespeicherten vollständigen Ranking der letzten Variante. Keine darin enthaltene Formel bestand alle externen Punkte. Für jede Aufgabe wurden die SHA-256-Prüfsummen beider Matrizen gegen das Referenzmanifest verglichen. Die Analyse liest die Referenzformeln ausschließlich nach der Modellauswahl als Syntaxbäume. Die Suche erhält keine Referenzformel. Die Familien-ID stammt aus dem Archiv. Wiederholungen mit anderem Seed oder vertauschten Spalten sind keine unabhängigen neuen Familien.

Für die disjunkte Tabelle haben Folgen Vorrang. Danach folgen verschachtelte Aufrufe mit und ohne variablen Nenner, sonstige Funktionsnenner, übrige variable Nenner, Funktionen mit mehreren Eingangsgrößen im Argument und Produkte. Zusätzliche Merkmale können gemeinsam auftreten. Ein Nenner ist variabel, wenn der Divisor von einer Eingabe abhängt oder eine eingabeabhängige Basis einen syntaktisch negativen Exponenten trägt. Wiederverwendung bedeutet identische variable Teilausdrücke im selben Syntaxbaum. Es findet keine algebraische Normalisierung statt. Ein fehlender Operator bezieht sich nur auf die ausgewählte Formel. Beispielsweise kann eine Wurzel auch als Potenz geschrieben sein.

## Reproduktion

Der Folgepatch baut auf dem Portfolio-Patch vom 21. Dezember 2026 für PR #1774 auf. Nach dem Kompilieren mit Java 25 und Maven kann das Skript reproduce.sh im Forschungsordner mit dessen absolutem Pfad als Argument aus dem entpackten Nachweisverzeichnis gestartet werden. Ein erneuter Lauf schreibt rerun.tsv und recheck.tsv. Für die reine Nachrechnung der archivierten Ergebnisse genügen Python 3, `python3 classify.py` und `python3 audit.py`.

Der erste Lauf prüft den bisherigen Gewinner, den festen Wechsel und die Variante mit Enthaltung. Die punktweise Prüfung wird bei einem Modellwechsel, einer Ausweichprognose oder einer Enthaltung erneut gerechnet. In allen übrigen Fällen ist der erste Wert bereits der unveränderte und akzeptierte Gewinner. Die Prüfung nur nicht endlicher Werte wird bei jeder betroffenen Aufgabe erneut ausgeführt. Die Auswertung vergleicht bei Wiederholungen die Ausdrücke, Zähler und gemeinsamen Ergebnisse. Auch die ursprüngliche Auswahl und beide Arbeitszähler müssen mit dem vorherigen Portfoliovergleich übereinstimmen. Das Budget umfasst maximal je 20 Millionen Generierungs- und Anpassungseinheiten und 30 Sekunden kooperative Suchfrist. Die nachgeschaltete Prüfung verursacht zusätzliche Vorhersagen. Eine Laufzeitverbesserung wird nicht behauptet.
