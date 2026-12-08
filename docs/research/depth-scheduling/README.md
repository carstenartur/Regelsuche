# Tiefere Zielformen unter festem Suchbudget

Zu [#696](https://github.com/carstenartur/Regelsuche/issues/696). Das optionale Profil `DEPTH_SCHEDULED_QUOTIENT` reserviert jede vierte Entnahme aus der BestFirst-Warteschlange für die größte ausstehende Tiefe. Innerhalb dieser Tiefe und bei den übrigen Entnahmen gilt der BestFirst-Vergleich. Jeder offene Zustand ist genau einmal in einem Heap enthalten. Auch Entnahmen später verworfener Dubletten zählen zum Viertakt. Die Auswahl über die Heap-Spitzen kostet bei regulären Entnahmen eine Prüfung pro aktuell besetzter Tiefe. Das Profil kann im SDK und in der öffentlichen Such-API ausgewählt werden.

## Vergleich

| Aufgaben | Eingabe an die Suche | Öffentliches Quotientenprofil | Syntaxgleiche Referenz | Tiefenwahl |
|---|---|---:|---:|---:|
| 14 historische Wiederentdeckungsaufgaben | Ziel und ursprüngliches Fallbudget | 7/14 | 7/14 | 7/14 |
| 16 konstruierte Aufgaben mit vier bis sieben Positionen | Sichtbares Ziel, bis zu 40 Besuche | 16/16 | 16/16 | 16/16 |
| Dieselben 16 Aufgaben | Ohne Ziel, bis zu 40 Besuche | 12/16 | 12/16 | 16/16 |

Die vier zusätzlichen Treffer sind vollständige Ausmultiplizierung und Faktorisierung der Differenz zweier Quadrate an jeweils sechs und sieben Positionen. Die anderen beiden Familien sind Ausklammern und Potenz einer Potenz. Eine Aufgabe mit sechs Positionen erfordert sechs primitive Anwendungen. Keine Regel überspringt mehrere Positionen. Bei verdecktem Ziel erhält der Controller lediglich Ausdruck, erlaubte Regeln und Budget. Nach Ende der Suche wird separat geprüft, ob die vollständige Zielform unter den besuchten Ausdrücken ist. Der Referenz-Regelausführer prüft jeden primitiven Schritt aller ausgewerteten Treffer. Bei den historischen Fällen gilt die im Korpus deklarierte Syntax- oder Wertrelation.

Alle drei Arme verwenden denselben zustandslokalen Fortsetzungsquotienten, dieselben primitiven Regeln und dieselben Ressourcenlimits. Die Referenz SYNTAX_CONTROL und das neue Profil verwenden syntaktische Gleichstandsauflösung. PROFILE_CONTROL verwendet das öffentliche Profil QUOTIENT_DISCOVERY mit der ursprünglichen Gleichstandsauflösung über den kanonischen Hash. Jede konstruierte Aufgabe erhält den zu ihrer Familie passenden Regelvorrat. Die 16 Positionsaufgaben erlauben jeweils höchstens 40 besuchte Zustände, Tiefe und Expansionsschritte bis zur Anzahl der Positionen und 80 Kandidaten je Zustand. Der öffentliche Korpus ist über SHA-256 im Test festgeschrieben. Der erste Vergleich untersuchte die historischen Fälle, das Ausklammern und die Potenzen bei sichtbarem Ziel. Danach kamen die beiden weiteren Regelfamilien hinzu. Der zielverdeckte Vergleich wurde nach den sichtbaren Vergleichen mit denselben 16 Konstruktionen festgelegt. Die Fälle sind damit Kontrollen für den Mechanismus. Ein externer Blindkorpus mit unbekannten Regelfamilien bleibt offen.

## Messung und Wiederholung

[Einzelmessungen](measurements.tsv) enthalten 414 Zeilen für 46 Fälle, drei Arme und drei Wiederholungen. Jeder Arm erhält pro Fall einen Aufwärmlauf. Die Startposition der drei Verfahren rotiert zwischen den drei aufgezeichneten Durchgängen. `cpu_ns` misst die CPU-Zeit des Suchthreads bis zur Rückgabe der Ergebnisse. Das unabhängige Nachspielen und die nachträgliche Zielauswertung liegen außerhalb dieser Zeitmessung. Alle 12, 12 beziehungsweise 16 verdeckten Treffer liegen im Median der drei Wiederholungen jeweils unter 100 ms. Der primäre Vergleich basiert auf der festen Zahl erlaubter Besuche. Es wurde kein Laufzeitabbruch nach 100 ms gesetzt.

Java 25, ein für die JVM sichtbarer Prozessor und maximal 100 MiB Java-Heap für die beigelegte Messung. Aus der Repository-Wurzel lässt sich der Versuch mit Maven wiederholen.

```sh
mvn -pl regelsuche-search -am test \
  -Dtest=DepthSchedulingStudyTest,BestFirstContinuationQuotientTest \
  -DargLine='-Xms30m -Xmx100m -XX:ActiveProcessorCount=1' \
  -DdepthSchedulingOutput="$PWD/depth-scheduling.tsv"
```

Der gezielte Regressionstest über sechs Distributivschritte läuft auch ohne eine Ausgabedatei. Die optionale Untersuchung führt alle 46 Vergleiche aus. Rohzeiten hängen von JDK und Rechner ab.

## Sucharbeit und Gesamtkosten

Am 8. Dezember 2026 liefen die 46 öffentlichen Fälle mit denselben drei
Suchplänen, Startausdrücken, Zielrelationen, Regeln und Budgets erneut. Für
jede der 414 Messzeilen stimmen Treffer, größte besuchte Tiefe und Besuchszahl
mit den [ursprünglichen Messungen](measurements.tsv) überein.
Der [Arbeitsnachweis](replay-work.tsv) enthält zusätzlich die unveränderten
Zähler des BestFirst-Controllers und die unabhängige Nachprüfung jedes
erreichten Pfads mit dem Referenz-Regelausführer.

| Aufgaben und Verfahren | Treffer | Besuche | Expansionen | Erzeugte Kandidaten | In die Queue aufgenommen | Replay-Schritte | Beim Replay erzeugte Kandidaten |
|---|---:|---:|---:|---:|---:|---:|---:|
| Historisch, Syntaxreferenz | 7/14 | 144 | 129 | 638 | 314 | 17 | 84 |
| Historisch, Tiefenwahl | 7/14 | 158 | 130 | 642 | 301 | 18 | 88 |
| Sichtbares Ziel, Syntaxreferenz | 16/16 | 104 | 88 | 296 | 296 | 88 | 296 |
| Sichtbares Ziel, Tiefenwahl | 16/16 | 104 | 88 | 296 | 296 | 88 | 296 |
| Verdecktes Ziel, Syntaxreferenz | 12/16 | 512 | 500 | 1.576 | 1.216 | 62 | 198 |
| Verdecktes Ziel, Tiefenwahl | 16/16 | 512 | 496 | 1.479 | 1.002 | 88 | 296 |

Eine Expansion zählt alle Kandidaten der vom Regelausführer oder seinem
Fortsetzungscache gelieferten Liste, auch wenn später ein Budget oder
eine Dublette die Aufnahme verhindert. Die Aufnahme zählt jeden eingereihten
Nachfolger. Das Replay erzeugt für jeden Schritt des gefundenen Pfads die
gesamte Referenzliste und prüft den tatsächlich gewählten Übergang. Bei einem
verfehlten Ziel fällt kein Replay an. Die mittlere maximale Besuchstiefe
der verdeckten Aufgaben stieg von 4,625 auf 5,5. Die zusätzlichen vier
Treffer benötigen zusammen 26 primitive Replay-Schritte.

| Aufgaben und Verfahren | Kandidaten je Such-CPU-Sekunde | Suche CPU, ms | Replay CPU, ms | Gesamt CPU, ms | Gesamt Wanduhr, ms | Thread-Allokation, MB |
|---|---:|---:|---:|---:|---:|---:|
| Historisch, Syntaxreferenz | 4.729 | 134,91 | 6,94 | 142,05 | 154,04 | 73,29 |
| Historisch, Tiefenwahl | 4.552 | 141,04 | 7,65 | 149,17 | 159,97 | 72,69 |
| Sichtbares Ziel, Syntaxreferenz | 2.959 | 100,05 | 28,50 | 129,42 | 136,72 | 73,94 |
| Sichtbares Ziel, Tiefenwahl | 3.005 | 98,49 | 26,09 | 125,28 | 139,67 | 72,67 |
| Verdecktes Ziel, Syntaxreferenz | 11.473 | 137,37 | 7,95 | 145,57 | 156,08 | 129,45 |
| Verdecktes Ziel, Tiefenwahl | 10.798 | 136,97 | 11,29 | 150,24 | 156,19 | 129,63 |

Die Zeitmessung beginnt bei der Konstruktion von Engine, Problem und
Controller aus einem festgelegten Fall. Sie endet nach Suche, externer
Zielauswahl bei den verdeckten Fällen, unabhängigem Replay und Ermittlung
der größten besuchten Tiefe. Korpusladen, Konstruktion der gemeinsamen
Testfälle, Maven, JVM-Start und TSV-Ausgabe liegen außerhalb dieses Aufrufs.
Die Suchzeit enthält die Controller- und Regelausführung. Der Durchsatz
teilt die Kandidatensumme durch diese Such-CPU-Zeit. Thread-Allokation
zählt allokierte Bytes des ausführenden Threads im gesamten Aufruf,
einschließlich kurzlebiger Objekte. Ein MB entspricht einer Million Bytes.
Die drei Wiederholungen je Aufgabe/Arm liefern für jede Zeit und Allokation
einen Median. Die Tabelle summiert diese Mediane über die Aufgaben.
Die [Auswertung](summarize_replay_work.py) enthält zusätzlich den
öffentlichen Kontrollarm, Dubletten und Cachetreffer.

Bei den verdeckten Zielen stehen 97 weniger erzeugte Kandidaten und 214
weniger Queue-Aufnahmen 98 zusätzlichen Referenzkandidaten gegenüber.
Die Suche selbst brauchte in dieser JVM annähernd gleich viel CPU. Mit den
zusätzlich nachgewiesenen Treffern betrug der gemessene Gesamtaufwand
150,24 gegenüber 145,57 ms CPU. Bei sichtbarem Ziel erreichten beide
Verfahren dieselben Schritte mit derselben gezählten Arbeit. Diese lokalen
Messungen erklären den Reichweitengewinn auf dem bekannten Panel.
Separate Matcher-, Guard- und Heapvergleichszähler sowie die vollständige
Engpassanalyse für das 1.000-fache Ziel bleiben offen.

Der Lauf verwendete Azul OpenJDK 25.0.5.1, einen sichtbaren Prozessor und deaktivierte
JaCoCo-Instrumentierung. Zum Wiederholen im Repository-Stamm:

```sh
mvn -o -pl regelsuche-search -am test \
  -Dtest=DepthSchedulingStudyTest,BestFirstContinuationQuotientTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true \
  -DargLine='-Xms64m -Xmx256m -XX:ActiveProcessorCount=1' \
  -DdepthSchedulingWork=true -DdepthSchedulingOutput="$PWD/depth-scheduling-work.tsv"
python3 -I docs/research/depth-scheduling/summarize_replay_work.py "$PWD/depth-scheduling-work.tsv"
```
