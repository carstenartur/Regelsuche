# Regelsuche · Was bei den 424 ungelösten Fällen fehlte

21. Dezember 2026 · Vergleich mit [PR #1782](https://github.com/carstenartur/Regelsuche/pull/1782) auf Commit `c8f5108d621a7379f526cd09943bfac85d687272`

**Ergebnis.** Die neue Suche löst 38 von 444 historischen Fällen. 18 zusätzliche Treffer verteilen sich auf 8 unterschiedliche Strukturgruppen. 0 bisherige Treffer gehen verloren. Von den ursprünglich 424 offenen Fällen bleiben 406 offen. In der Rangliste findet sich bei 39 der 444 Fälle mindestens ein Treffer.

| Prüfgruppe | Fälle | #1782 | Erster Versuch | Endstand | Gewinne / Verluste gegenüber #1782 |
|---|---:|---:|---:|---:|---:|
| Historische Fälle | 444 | 20 | 37 | 38 | 18 / 0 |
| Frühere Zusatzfälle | 276 | 197 | 194 | 194 | 0 / 3 |
| Frequenzmodulation | 60 | 38 | 38 | 38 | 0 / 0 |
| Neue Testfamilien | 96 | 74 | 76 | 76 | 2 / 0 |
| Abschlussserie | 40 | 13 | – | 18 | 5 / 0 |

Die 444 Fälle dienten der Entwicklung. Mehrere Datensätze stammen aus derselben Formel. Der Vergleich misst Vorhersagen auf zurückgehaltenen Zeilen und belegt weder symbolische Identität noch eine neue Wettbewerbsplatzierung.

## Diagnose der 424 Fälle

Die 424 Fälle gehören zu 166 Strukturgruppen nach der Normalisierung in `scripts/erbench/prepare.py`. Bei einem Fall verfehlte die Auswahl einen vorhandenen Treffer. Bei 423 Fällen enthielt die Rangliste keinen Treffer. Das lässt offen, ob eine geeignete Formel schon bei der Erzeugung, bei der Anpassung oder beim Aussortieren verloren ging.

| Ausgangslage | Fälle | Davon neu gelöst |
|---|---:|---:|
| Treffer in der Rangliste übergangen | 1 | 0 |
| Nicht endliche Vorhersage | 10 | 0 |
| Relativer Normfehler unter 0,001 % | 48 | 5 |
| Ab 0,001 % bis unter 1 % | 130 | 6 |
| Ab 1 % | 235 | 7 |

Als relativer Normfehler gilt die euklidische Norm des Vorhersagefehlers geteilt durch die Norm des Zielvektors. Der Median aller 444 Fälle verschiebt sich von 0,019807 auf 0,016592. 19 Fälle verbessern und 0 verschlechtern sich um mehr als 1 % zuzüglich einer absoluten Schwelle von 1e-8.

| Primäre Struktur nach Priorität | Offen | Neu gelöst |
|---|---:|---:|
| Verschachtelung mit Nenner | 125 | 8 |
| Funktion im Nenner | 116 | 7 |
| Sonstige Brüche | 74 | 1 |
| Übrige Verschachtelung | 51 | 0 |
| Produkt | 30 | 2 |
| Mehrdimensionales Argument | 15 | 0 |
| Folge | 13 | 0 |

Die öffentliche Referenzsyntax zeigt 315 Fälle mit Nenner und 176 mit verschachtelten Funktionen. 172 enthalten mehrere Nenner, 254 verwenden auf beiden Seiten einer Division gemeinsame Variablen. Diese Merkmale überlappen sich. In 297 ausgewählten Formeln fehlt mindestens ein Funktionsname der Vorlage. Das ist ein Hinweis auf mögliche Lücken, da äquivalente Ausdrücke andere Funktionen verwenden können. Bei 268 Fehlschlägen waren mehr als 99 % des Erzeugungsbudgets verbraucht.

## Verfahren und Grenzen

`AdaptivePortfolio.reversible` aktiviert im mathematischen Kern eine optionale Suche. Der Index enthält einzelne Koordinaten, elementare Funktionen, Potenzen und paarweise Verknüpfungen. Die Gegensuche macht äußere Funktionen und bis zu zwei arithmetische Schritte rückgängig. So kann sie zum Beispiel aus `log(sin(u))` einen möglichen Wert für `u` ableiten und einen passenden Quotienten finden. Auch zwei Teilbäume mit jeweils zwei Operanden lassen sich zusammenfügen.

Die ersten beiden Fit-Zeilen dienen als Index und Gegenprobe. Die Vorwärtsrechnung muss auf jeder Fit-Zeile bis auf `1e-11 + 1e-10 · |y|` stimmen. Erst danach erhält die gemeinsame Anpassung den Baum. Die externe Prüfung beginnt nach der Auswahl. Referenzformeln, Kennungen und externe Zielwerte werden dem Anbieter nicht übergeben. Neue Treffer umfassen unter anderem `log(sin(x1/(x0*x2)))` und `(x + log(x)/x)²` auf positiven Eingaben.

Die Auswahl der ersten Zeilen, vier geprüfte Nachbarn pro Indexabfrage, Hauptzweige der Umkehrfunktionen und das Arbeitslimit können Lösungen ausschließen. Die Methode bevorzugt Einheitskoeffizienten. Eine Übereinstimmung in engen Wertebereichen kann auch durch numerische Sättigung entstehen. Bereits erkannte Schwingungen mit reserviertem Budget und frühe Umkehrtreffer überspringen diese Suche.

## Budgetvergleich

Je Fall gelten höchstens 20 Millionen Einheiten für Erzeugung und separat 20 Millionen für Anpassung, 768 Kandidaten, 63 Knoten, Tiefe 12, 12 Parameter und 20 Iterationen. Der kooperative Abbruch steht bei 30 Sekunden. Für einen Treffer muss jeder externe Punkt die Bedingung `|Fehler| ≤ 1e-8 + 1e-6 · |y|` erfüllen. Gezählt wird die endgültige Auswahl. Alle ausgewerteten Läufe endeten regulär.

Der erste Versuch nutzte nach der Suche mit gemeinsamen Nennern bis zu einem Zwölftel der Erzeugung. Er verlor vier frühere Lösungen. Die Endfassung begrenzt die Stufe auf 2,5 % beziehungsweise 500.000 Einheiten. Sie nutzt zuerst den Rest der Signalprüfung und belastet danach die Suche mit gemeinsamen Nennern innerhalb ihrer 90-Prozent-Grenze. Das schützt das nachfolgende Budget für profilierte Nenner und Kompositionen.

| Durchschnitt in Millionen | Erzeugung vorher | Erzeugung nachher | Anpassung vorher | Anpassung nachher |
|---|---:|---:|---:|---:|
| Historische Fälle | 17,2364 | 17,3972 | 2,2996 | 2,3085 |
| Frühere Zusatzfälle | 19,539 | 19,5966 | 1,17 | 1,1499 |
| Frequenzmodulation | 11,3009 | 11,3545 | 1,2602 | 1,2602 |
| Neue Testfamilien | 19,6104 | 19,6527 | 0,8235 | 0,822 |
| Abschlussserie | 19,918 | 19,9688 | 0,9444 | 0,9455 |

Gleich sind die Obergrenzen. Der tatsächliche Verbrauch hängt vom Suchverlauf ab. Die Einheiten zählen skalare Transformationen und Baumknoten. Indexvergleiche, Sortierung und Speicherverwaltung kosten zusätzlich Zeit. Die parallelen Läufe hatten unterschiedliche Systemlast. Daraus folgt keine Aussage über einen Geschwindigkeitsgewinn.

## Unabhängige Familien

Die erste Serie umfasst zwölf synthetische Familien mit jeweils acht Datensätzen. Die Spalten sind permutiert, teilweise mit zusätzlichen irrelevanten Eingaben. Die externe Stichprobe kombiniert Interpolation und Extrapolation. Die Abschlussserie wurde erst nach Festlegung der zweiten Verteilung erzeugt. Sie umfasst acht weitere Familien mit je fünf Datensätzen. Bei verrauschten Aufgaben der beiden Serien erfolgt die Prüfung gegen saubere Zielwerte. Die reine Zufallskontrolle verwendet unabhängiges Rauschen.

| Familie | Fälle | #1782 | Endstand |
|---|---:|---:|---:|
| affine | 8 | 8 | 8 |
| interaction | 8 | 0 | 0 |
| logarithm | 8 | 8 | 8 |
| mixed | 8 | 8 | 8 |
| noise | 8 | 0 | 0 |
| oscillation | 8 | 8 | 8 |
| quotient | 8 | 8 | 8 |
| reciprocal | 8 | 8 | 8 |
| root | 8 | 8 | 8 |
| scaled | 8 | 4 | 4 |
| skew | 8 | 8 | 8 |
| square | 8 | 6 | 8 |
| Abschluss · bias | 5 | 3 | 3 |
| Abschluss · chain | 5 | 0 | 5 |
| Abschluss · difference | 5 | 5 | 5 |
| Abschluss · division | 5 | 5 | 5 |
| Abschluss · noise | 5 | 0 | 0 |
| Abschluss · nonlinear | 5 | 0 | 0 |
| Abschluss · null | 5 | 0 | 0 |
| Abschluss · phase | 5 | 0 | 0 |

**Einordnung.** 16 der 18 neuen historischen Treffer entfallen auf Brüche. Bei den älteren Zusatzfällen gehen drei Treffer mit verschachtelten logarithmischen Nennern verloren. Alle fünf zusätzlichen Treffer der Abschlussserie stammen aus der Familie `sqrt(exp(z) - cos(x) · sin(y))`. Die Gewinne auf dem historischen Material rechtfertigen die optionale Integration. Die Übertragbarkeit bleibt durch die geringe Zahl unabhängiger Strukturen begrenzt. Als nächster Schritt bietet sich die Schätzung eines freien Faktors oder Versatzes an der Verbindungsstelle an. Sie sollte bei unveränderten Grenzen gegen die aktuelle Suche geprüft werden.

## Reproduktion

Die Tabelle `summary.tsv` enthält den Endstand, `pilot.tsv` den ersten Versuch. Die Gruppierungen nach Fehler, Struktur und Dimension überlappen. Das private Archiv enthält die Einzelfälle in `cases444.tsv`, die anonymisierten Matrizen, Ergebnisse, Lernregeln und den ersten Anbieterstand. Für die Syntaxanalyse dient [train.csv im festgelegten Datenstand](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/train.csv). Die SHA-256-Prüfung steht in `audit424.py`. Die frühere Referenzmessung auf den 780 Standardfällen wurde übernommen. Beide neuen Serien wurden für die Referenz und die Endfassung ausgeführt.

Mit Python 3 und NumPy im entpackten Archiv `python3 evaluate.py` und `python3 evaluate.py --pilot` ausführen. Für einen vollständigen Lauf den genannten Checkout unter `repo/` bereitstellen, den Patch dort mit `git apply ../Regelsuche-ReversibleJoin.patch` anwenden und im Archivverzeichnis `bash replay-join.sh` mit Java 25 und Maven starten. Der Lauf schreibt nach `rerun/`. 55 gezielte Maven-Tests mit Java 25 bestanden, darunter fünf neue Tests. Die Testausgabe liegt in `join-final.log`.
