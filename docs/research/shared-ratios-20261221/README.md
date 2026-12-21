# Regelsuche · Gemeinsame Teilbäume in Zähler und Nenner

21. Dezember 2026 · Lokaler Folgeversuch zum Portfolio- und Stabilitätsstand auf Basis von [PR #1774](https://github.com/carstenartur/Regelsuche/pull/1774)

**Entscheidung** Die vier Ergänzungen bleiben optional. Vier historische Aufgaben aus zwei bekannten Familien kommen hinzu. Sämtliche bisherigen Treffer bleiben erhalten. Die 120 früheren Kontrollaufgaben zeigen keinen weiteren Gewinn. Die 48 neu erzeugten Aufgaben zeigen einen deutlichen Vorteil für genau die Strukturen, die der neue Suchraum abdeckt.

| Gruppe | Bisher | Erweitert | Neu | Verloren |
|---|---:|---:|---:|---:|
| Historische Problemfälle | 14/444 | 18/444 | 4 | 0 |
| Davon zuvor knapp gescheitert | 0/52 | 2/52 | 2 | 0 |
| Frühere Testfamilien | 64/80 | 64/80 | 0 | 0 |
| Frühere Kontrollgruppe | 21/40 | 21/40 | 0 | 0 |
| Neu erzeugte Aufgaben | 6/48 | 30/48 | 24 | 0 |

## Historische Gewinne

Drei Gewinne stammen aus der Familie syneq_1097. Die Suche fand bei drei unabhängigen Ziehungen die Struktur (x + cos(x)) · √(a + bx), jeweils mit a nahe 6,33658 und b nahe 1. Bei der früheren Problemaufgabe 51139771f9724f1b55a5f4dd verschwinden alle 16 ungültigen Vorhersagen. Der relative Normfehler liegt nun bei 8,83 × 10⁻¹⁷. Dafür wurde eine einzelne Formel verwendet.

Der vierte Gewinn betrifft die Ganzzahlfolge oeis_378. Die Interpolation in Newton-Form trifft hier sämtliche externen Werte exakt. Der vorherige relative Normfehler von nur 5,33 × 10⁻¹⁵ verdeckte lokal relevante Abweichungen. Zwei der vier Gewinne gehören zu den 52 knappen Fehlschlägen. Die Präzisionsstufe hat in dieser Teilmenge bei 34 Aufgaben mindestens ein Dezimalsystem bearbeitet. Bei weiteren Aufgaben konnte der Gitterpfad unabhängig davon greifen.

Die Ansatzformen wurden nach Kenntnis der früheren Strukturdiagnose gewählt. Insbesondere war die Wurzelfamilie bekannt. Es gibt keine Fallkennungen oder vorgegebenen Zielkoeffizienten in der Suche. Drei Ziehungen derselben Familie liefern keine drei unabhängigen Belege für eine allgemeine Verbesserung.

## Was die Quotientensuche leistet

Die gemeinsame Quotientensuche brachte historisch noch keinen zusätzlichen ausgewählten Treffer. In syneq_4620 erreichten jedoch zwei neue Formeln auf den Plätzen 10 und 15 die externe Schwelle. Der gewählte Ausdruck auf Platz 8 verfehlt sie an zwei Punkten. Die gewählte Formel ist mit 23 Komplexitätseinheiten einfacher als die beiden Quotienten mit 24 und 26. Auch ihr normalisierter quadratischer Randfehler liegt mit 7,51 × 10⁻²³ unter den rund 4,30 × 10⁻²² beider Alternativen. Eine nachträgliche Auswahl anhand der externen Zielwerte wäre unzulässig.

Damit enthalten 19 historische Ranglisten mindestens eine passende Formel. 18 Aufgaben sind gelöst. In 425 fehlt weiterhin ein passender Ranglisteneintrag. Das nächste sinnvolle Auswahlexperiment ist eine zusätzliche Validierung auf zurückgehaltenen Randintervallen für nahezu gleich gute Kandidaten. Der Fall syneq_4620 eignet sich als Diagnose, für die Bestätigung braucht es neue Fälle.

## Neue Testfamilien

| Struktur | Bisher | Erweitert |
|---|---:|---:|
| Quotient mit gemeinsamen Sinus- und Wurzeltermen | 0/6 | 6/6 |
| Gemeinsamer Kosinusterm mit Skala 2 | 0/6 | 6/6 |
| Verschachtelter Sinus eines Logarithmus im Quotienten | 0/6 | 6/6 |
| Verschobene Wurzel als Faktor | 0/6 | 6/6 |
| Produkt mit dritter Variablen | 6/6 | 6/6 |
| Frequenz außerhalb des Suchrasters | 0/6 | 0/6 |
| Verkettung mit Tangens hyperbolicus | 0/6 | 0/6 |
| Verrauschte Trainingsdaten | 0/6 | 0/6 |

Die vier zur Grammatik passenden Gruppen erklären alle 24 Gewinne. Die strenge Punktschwelle ist bei Rauschen kein aussagekräftiges Maß für Entrauschung. Eine erneute Wettbewerbseinreichung ist aus diesen Daten nicht begründbar.

## Aufwand und Kontrolle

Bei den 444 historischen Aufgaben stieg der Generierungsaufwand von 5.139.803.004 auf 6.109.716.931 Einheiten (+18,87 %), die Anpassung von 666.511.673 auf 670.616.441 (+0,62 %). Neun ausgewählte Ausdrücke änderten sich. In allen neun Fällen sank der relative Normfehler. Das 95. Perzentil sank von 10,75 auf 10,16. Die Zahl der nicht endlichen Einzelvorhersagen sank von 878 auf 862 bei 79.616 Prüfpunkten. Die zusätzliche numerische Absicherung bleibt separat verfügbar.

Die vier gewonnenen Aufgaben und die eine neue Rangliste mit verfehlter Auswahl wurden nochmals gerechnet. Alle protokollierten Felder außer der Laufzeit stimmen überein. Alle 564 aktualisierten Hauptläufe und alle 96 abschließenden Läufe der zusätzlichen Vergleichsgruppe endeten ohne Fristüberschreitung oder gemeldeten Anbieterfehler. Ein früher abgebrochener Start der Referenzgruppe ist nicht enthalten. Die Häufigkeit von Gewinnen in einzelnen Gruppen erlaubt keine getrennte Kausalaussage für jedes der vier gleichzeitig zugeschalteten Verfahren.

## Umsetzung

Die optionale Erweiterung wird durch den fünften Konstruktorparameter von AdaptivePortfolio aktiviert. Der Aufruf im Beispiel RatioRun.java verwendet die bereits gelernten Regeln, die Weitergabe freier Budgets und den Erhalt der Originale. Die bisherigen Konstruktoren ändern ihr Verhalten nicht.

1. Gemeinsame Rekonstruktion. Die Suche prüft für zwei transformierte Koordinaten u und v den Ansatz (a + bu + cv + duv) / (1 + eu + fv). Die Spalten 1, u, v, uv, −yu und −yv bilden ein einziges lineares System. Eine Lösung des umgestellten Systems muss anschließend in der ursprünglichen Quotientenform bestehen.
2. Gemeinsame Teilbäume. Zähler und Nenner verwenden dieselben Transformationen. Der Suchmodus prüft zusätzlich gemeinsame Skalen 0,5, 2, 1,5 und 3 für Sinus, Kosinus und Exponentialfunktion. Die Skala ist während der gemeinsamen Parameterschätzung fest. Für eine verschobene Wurzel wird das Quadrat von y / (u ± v) gegen 1 und u regressiert. Das Vorzeichen wird in Vorwärtsrichtung nachgeprüft. Der allgemeine nachfolgende Fitter kann getrennte Koeffizienten erzeugen. Das ursprüngliche Modell bleibt als eigener Kandidat erhalten.
3. Präzision. Nach dem QR-Vortest auf maximal 20 Anpassungspunkten werden höchstens acht passende Systeme pro Aufgabe mit 64 signifikanten Dezimalstellen über alle Anpassungszeilen nachgerechnet. Die Normalgleichungen verwenden Pivotisierung. Hohe Präzision behebt weder Rangverlust noch Informationsverlust in den Messwerten. Auf ganzzahligen Achsen prüft die Suche zusätzlich Newton-Interpolation mit dezimalen dividierten Differenzen. Der endgültige Ausdruck arbeitet mit binary64 und muss die ursprünglichen Baum- und Parametergrenzen einhalten.
4. Fehlende Eingänge und Operatoren. Die Suche betrachtet sämtliche Eingabespalten unabhängig vom bisherigen Gewinner. Sie bildet unter anderem Logarithmus, Wurzel, Kehrwert, Sinus, Kosinus und verschachtelte Aufrufe. Zusätzlich prüft sie drei Eingänge in transformierten Quotienten. Die Erzeugung ist begrenzt und reihenfolgeabhängig. Kein Fall wird aufgrund seiner Kennung oder einer Referenzformel an ein Verfahren geleitet.

## Vergleich

Verglichen wird die symbolische Auswahl aus FamilyShortlist vor einer eventuellen Absicherung einzelner Prognosen. Ersatzwerte und Trainingsmediane zählen nicht als gelöste Formeln. Die externen Werte werden erst nach der Auswahl gelesen. An jedem externen Punkt muss die Vorhersage endlich sein und der Fehler höchstens 1e-8 + 1e-6 mal dem Betrag des Zielwerts entsprechen. Das ist eine numerische Prüfung.

Der neue Anbieter nutzt bisher ungenutzte Generierungseinheiten bis zur gemeinsamen 90-Prozent-Grenze. Das Limit beträgt 20 Millionen Generierungseinheiten einschließlich der zehnprozentigen Reserve und 20 Millionen Knotenbesuche für die Anpassung. Es gelten weiterhin höchstens 768 Kandidaten, 63 Knoten, zwölf Parameter und eine kooperative Suchfrist von 30 Sekunden. Die ältere Suche läuft vollständig vor dem Zusatzverfahren. Die Zähler enthalten keine vollständige Abrechnung der Dezimalarithmetik oder der CPU-Zeit.

Die Referenzwerte der 564 bisherigen Fälle stammen aus dem archivierten Portfoliovergleich. Die Nachrechnung der Stabilitätsuntersuchung hatte für jede dieser Aufgaben den ausgewählten Ausdruck, den externen Fehler und beide Arbeitszähler bestätigt. Der Auswerter prüft fallweise, dass die vorherigen Generierungskosten nach Abzug der neuen Stufe exakt gleich blieben. Die 52 knappen Fälle sind eine Teilmenge der historischen Gruppe mit relativem Normfehler unter 0,00001. Sie sind keine weiteren unabhängigen Tests.

48 weitere Aufgaben wurden nach Festlegung der Suchroutine erzeugt. Pro Familie gibt es sechs Kombinationen mit zufälligen Parametern und vertauschten Spalten. Je Aufgabe liegen 108 Trainings- und 144 externe Punkte vor. Für die erste relevante Koordinate liegt der Prüfbereich außerhalb des Trainingsintervalls. Vier Familien entsprechen bewusst der neuen Grammatik. Die anderen prüfen freie Frequenzen, Produkte mit dritter Variable, andere Verkettungen und Messrauschen. Beide Verfahren wurden auf diesen Daten neu gerechnet. Die Stichproben sind eigenständig, aber gezielt konstruiert und kein verblindeter Wettbewerb.

## Reproduktion

Nach Anwendung des Patches die Maven-Module mit Java 25 kompilieren. Aus einem separaten entpackten Nachweisverzeichnis das Skript reproduce.sh im Forschungsordner mit dessen absolutem Verzeichnispfad als erstem Argument starten. Ein neuer Lauf überschreibt die Messdateien in diesem Arbeitsverzeichnis. Für die reine Nachrechnung genügt python3 evaluate.py. Die Auswertung schreibt pairs.tsv und summary.tsv. Die Spalten 11 und 12 der neuen Rohprotokolle geben die Zahl fehlerhafter externer Punkte und den relativen Normfehler an. Spalte 27 enthält den gewählten Ausdruck, Spalten 29 bis 36 die neue Arbeit und den Verbleib der Kandidaten.
