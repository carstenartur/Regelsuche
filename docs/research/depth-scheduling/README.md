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
