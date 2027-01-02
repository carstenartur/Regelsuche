# Suchprogramme schrittweise untersuchen

Die [Beispieldatei](../tools/search-language/residual.rsearch) lässt sich in
[VS Code](../tools/search-language/README.md) bearbeiten oder in Java 25 im
Modul `regelsuche-math-algorithms` mit dem Paket
`de.regelsuche.math.algorithms.scientific` ausführen.

```lean
search residual : Search := by
    budget 8000
    let base := polynomial data 1500
    let f := best base
    let r := residuals data f
    watch r
    breakpoint
    let extra := partition r 1500
    let correction := best extra
    let candidate := add f correction
    let scored := offer data candidate
    let pool := union base scored
    let finalModel := best pool
    let error := rmse data finalModel
    watch error
    return finalModel
```

Der erste Fit verwendet alle übergebenen Zielwerte. Die zweite Suche lernt
auf den Residuen. Erst nach der Addition und Bewertung auf den ursprünglichen
Zeilen sind die Archivwerte vergleichbar. Die Entscheidung nach Trainingsfehler
kann überanpassen. Zur unabhängigen Auswertung die Testziele außerhalb der
Sitzung halten und die zurückgegebene Formel auf neuen Eingaben auswerten.

## In Java anhalten und verzweigen

```java
var plan = SearchScript.parse(source);
var session = plan.debug(x, y);
session.runUntil(java.util.Set.of());  // bis zum ersten breakpoint
double[] errors = (double[]) session.inspect("r");
var saved = session.checkpoint();
var next = session.step();             // eine komplette Suchoperation
var first = session.finish();
var other = SearchScript.parse(source.replace("partition r", "structure r"));
var second = saved.resume(other).finish();
```

`runUntil(Set.of(4, 9))` hält zusätzlich vor den angegebenen Quellzeilen.
Mit `step()` die aktuelle Zeile verlassen. `next()`, `names()`, `inspect(name)`,
`spentNanos()` und `remainingNanos()` zeigen den Zustand. Vektoren werden
kopiert, Archive als unveränderliche `FormulaLeaders` ausgegeben.
`finish()` läuft über alle Haltepunkte hinweg. `new SearchTrace().run(session::finish)`
aktiviert die feinere Kandidatendiagnose. Ein `watch` erzeugt dort ein Ereignis.
Der Wert eines beobachteten Vektors bleibt über die Sitzung zugänglich.

Ein Speicherpunkt im Arbeitsspeicher bindet die Eingaben, die Transferbibliothek,
die ausgeführten Anweisungen einschließlich Zeilennummern und die verbrauchte
Prozesszeit. Nur der folgende Programmteil darf sich ändern. Jede Fortsetzung
erbt das Restbudget. Bei Vergleichen mehrerer Strategien den gemeinsamen
Anfang jeder Strategie zurechnen. Die Summe mehrerer Fortsetzungen unterliegt
keiner gemeinsamen Obergrenze.

## Regeln für eigene Programme

- Eine Anweisung je Zeile, Kommentare ab `#`. Namen beginnen mit einem
  ASCII-Buchstaben, danach sind auch Ziffern und Unterstriche erlaubt.
  `data` ist reserviert. Jede Variable wird genau einmal gebunden.
- `budget` und die letzte Zahl eines Suchbefehls zählen Prozess-CPU in
  Millisekunden (1 bis 3 600 000). Das Gesamtbudget begrenzt alle Schritte.
  Die Abfrage erfolgt kooperativ, einzelne laufende Berechnungen können
  überziehen. Der nächste Schritt meldet dann die betroffene Zeile.
  Beim Warten zwischen Schritten läuft die Uhr nicht. Im laufenden Schritt
  zählt die gesamte JVM einschließlich anderer Threads.
- Alle 15 Operationen von `SearchFlow` akzeptieren eine Datenquelle oder ein
  Archiv. Ein Archiv erweitert die bisherige Suche. Ein Datensatz oder eine
  Residuenreihe eröffnet eine neue Suche. `refit` und `combine` benötigen
  die Basis eines adaptiven Archivs. Für `transfer` eine Bibliothek an
  `plan.debug(x, y, library)` übergeben.
- `union` verlangt dieselbe Zielvariable. `offer` bewertet eine portable
  Formel neu. `best` minimiert den Fehler auf den übergebenen Zeilen.
  `simplest` bevorzugt die kleinste Formel innerhalb von fünf Prozent
  des besten Fehlers. `return` erwartet eine Formel.
- Die [Befehlsliste](../tools/search-language/commands.tsv) enthält die
  Signaturen und Kurzbeschreibungen. Der Modultest vergleicht sie mit
  `SearchScript.commands()`. Die bisherigen Programme mit `run` oder
  `fit all` laufen unverändert über `SearchFlow.parse`.

In die DSL gehören austauschbare Abläufe wie die Wahl der Suchstufen, die
Restfehlerkorrektur und die Auswahl aus mehreren Archiven. Die numerische
Anpassung, die Prüfung der Definitionsbereiche, die Budgetkontrolle und die
Trennung der Auswertungsdaten bleiben im Java-Kern.

## Speichern und Weiterarbeiten

`session.save()` liefert ein Byte-Array. `SearchSession.restore(plan, bytes)`
setzt in einer neuen JVM am nächsten Befehl fort. Position, bisherige Befehle,
Verbrauch, Messwerte, Transferbibliothek, Formelgraphen, aktive Basen und Archive
bleiben erhalten. Die Konsole zeigt [ein vollständiges Beispiel](../tools/search-language/README.md#debugger-im-terminal).
Die Spur der Kandidatenentscheidungen beginnt nach dem Laden neu.

Das lokale Format RSC 1 speichert Zielwerte und Eingaben im Klartext als
Binärdaten. Nur eigene vertrauenswürdige Speicherstände laden. Die Prüfsumme
erkennt Übertragungsfehler. Sie authentifiziert die Datei nicht. Das Format
begrenzt die Datei auf 32 MiB, die Zahl der Formelreferenzen und Rechenschritte
zusammen auf 500 000 und die Tiefe der gespeicherten Gebietsteilungen auf 256.
Einzelne Texte sind durch das UTF-Format von DataOutput auf 65 535 Bytes begrenzt.
Native Auswerter ohne portablen Formelbaum benötigen einen Speicherpunkt im
Arbeitsspeicher. Schreibfehler lassen die laufende Sitzung bestehen.

## Direkte Ausführung einfacher Pläne

`plan.asFlow()` liefert für eine unverzweigte Kette unterschiedlicher Suchschritte
mit abschließendem `best` und `return` den dazugehörigen Java-Plan. Dieser Weg
eignet sich für Stapelläufe ohne Haltepunkte. Es gelten die Abschlussregeln von
`SearchFlow.fit` für Zeitlimits. Für eine Verzweigung, wiederholte Befehle oder
Beobachtungspunkte ist das Optional leer. `plan.fit` und `plan.debug` führen
immer das interpretierte Programm aus.

Die [Vergleichsstudie](../research/benchmarks/typed-search/README.md) misst
den Interpreter, die direkte Ausführung und das Teilen von Zwischenergebnissen
getrennt.

## Kandidaten untersuchen und umkehren

Das [ausführbare Beispiel](../tools/search-language/inverse.rsearch) hält bei
jedem der vier besten Kandidaten an. Mit `continue` zum nächsten Kandidaten
gehen. Das angezeigte SVG lässt sich im Debugger neben dem Programm öffnen.

```lean
search inspect : Search := by
    budget 30000
    let formulas := polynomial data 5000
    let ranked := sort formulas error
    let close := filter ranked 1
    let selected := top close 4
    for f in selected
        let fitted := apply data f
        let errors := residuals data f
        let back := inverse data f 0 0 7
        plot fitted
        plot errors
        plot back
        breakpoint
    end
    let winner := best ranked
    return winner
```

`sort` ordnet aufsteigend nach Trainings-RMSE (`error`) oder Formelgröße
(`complexity`). Bei Gleichstand entscheidet das jeweils andere Kriterium,
danach die Eingangsreihenfolge. `filter` verwendet eine inklusive absolute
RMSE-Grenze in Zieleinheiten, `top` übernimmt höchstens die angegebene Zahl
in der aktuellen Reihenfolge. Die drei Ansichten enthalten die ausgewählten
Formeln und ihre Bewertungen. Für `refit` und `combine` das ursprüngliche
Archiv mit seiner Termbasis behalten. Eine leere Auswahl überspringt die
Schleife. `best`, `simplest` und weitere Suchschritte verlangen Einträge.

`for` bearbeitet jeden Archiveintrag einmal, einschließlich gleicher Formeln
aus unterschiedlichen Suchstufen. Die Reihenfolge ist eingefroren. Der
Schleifenrumpf hat einen lokalen Namensraum. Nach `end` verschwinden seine
Werte. Alle Iterationen teilen das CPU-Budget. Verschachtelte Schleifen und
eine vorzeitige Rückgabe im Rumpf lehnt der Compiler ab. Ein Speicherstand
enthält den aktuellen Kandidaten. Ab der zweiten Iteration ist der gesamte
Rumpf vor Änderungen geschützt. Das bisherige RSC-Format bleibt lesbar.

`apply` wertet wie `predict` den vorhandenen Java-Auswerter aus und bindet
die Vorhersage als neue Zielspalte. Die übrigen Eingaben bleiben unverändert.
`inverse data f 0 0 7` ersetzt je Messzeile die Zielgröße durch denjenigen
Wert der Eingabespalte 0, für den die Formel den gemessenen Zielwert annimmt.
Die übrigen Eingabespalten sind dabei fest. Die letzten zwei Zahlen wählen
das Intervall. Bei einer quadratischen Funktion mit Scheitel bei null lassen
sich der negative und der positive Ast getrennt untersuchen.

Die Bisektion setzt einen stetigen, streng monotonen Ast voraus. Die Auswahl
dieses Astes liegt beim Anwender. Stichproben können Monotonie und Eindeutigkeit
nicht beweisen. Bei fehlender Einklammerung, erkannten Definitionslücken oder
fehlgeschlagener Vorwärtskontrolle steht `NaN` an dieser Stelle. Die Grafik
kennzeichnet solche Zeilen rot. Eine weitere Anpassung mit unvollständigen
Zielwerten wird abgewiesen. Die zurückgerechnete Größe als Ziel mit derselben
Eingabespalte zu lernen wäre Datenleckage. Diese Darstellung dient der Diagnose.

`session.plot("back")` liefert die Grafik als SVG ohne Skripte und ohne
Netzwerkzugriff. Beobachtungen erscheinen einzeln, die Referenz ist grau.
Die horizontale Achse zeigt die gewählte Eingabespalte, sonst die erste
Spalte. Bei mehr als 4 000 Beobachtungen wird die Darstellung ausgedünnt.
Die Lückenzahl zählt alle Zeilen. Grafiken können Messdaten enthalten.
