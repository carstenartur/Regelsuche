# Automatisch gefundene Teilfunktionen

46 von 59 Programmen werden kürzer, 13 bleiben unverändert. Beim erneuten Einlesen ergibt sich jeweils derselbe Rechenbaum wie in [#1868](../compression59/README.md). Die 6.041 vorhergesagten Werte sind bitgleich.

| Größe über alle Reihen | Bisher | Neu | Ersparnis |
|---|---:|---:|---:|
| Symbole mit expliziten Namen | 56.265 | 37.457 | 33,4 % |
| Symbole nach Einsetzen einmal verwendeter Namen | 36.533 | 28.344 | 22,4 % |
| Quelltext in Byte | 774.526 | 508.131 | 34,4 % |
| Gzip je Programm, Summe in Byte | 168.916 | 115.572 | 31,6 % |
| Ausgeschriebene Operationen | 28.131 | 28.131 | 0 % |
| Direkt ausgeführte Operationen pro Zeile, über die Sieger summiert | 17.885 | 17.885 | 0 % |

In den 59 Programmen stehen insgesamt 238 lokale Definitionen mit 4.717 syntaktischen Aufrufen einschließlich Aufrufen innerhalb von Definitionen. Nach dem Auflösen der lokalen Funktionsnamen bleiben 29 verschiedene Strukturen. 18 treten in mindestens zwei Programmen auf. Beispielsweise kommt sign(p0 − p1) in 42 Programmen vor. Die 4.933 gespeicherten numerischen Konstanten bleiben erhalten. Bei Boston sinkt die erste Symbolzahl von 6.897 auf 4.225.

## Verwendung

```java
var flow = SearchFlow.parse("""
        search pieces : Search := by
          budget 37000
          limit 8192
          run partition 9000
          run share 3000
          run merge 3000
          run local 5000
          run abstract 6000
        """);
var trace = new SearchTrace();
var winner = trace.run(() -> flow.fit(x, y)).bestKnown().orElseThrow().formula();
String source = winner.searchSource();
var replay = SearchFlow.parse(source);
```

Der [Messplan](ParameterProbe.java) übernimmt zusätzlich die früheren Suchoperationen vor partition. Die neue, optionale Schlussstufe abstract untersucht den aktuellen Sieger und ändert ausschließlich dessen ausführbaren Quelltext für den Export. Die ursprüngliche Formel, das Ergebnisarchiv, die Auswahl und der ausführende Prädiktor behalten ihre Bedeutung. Die Suche lernt pro Aufruf. Es werden keine Definitionen aus anderen Messreihen zugespielt.

Die Sprache unterstützt auch selbst geschriebene und ineinander geschachtelte Funktionen. Eine gefundene Form lässt sich nach dem Umbenennen beispielsweise so verwenden.

```lean
search demo : Search := by
  budget 1000
  allow sign subtract multiply
  def side (v t : Real) : Real := sign(v - t)
  def scaled (v t a : Real) : Real := side(v, t) * a
  offer scaled(x0, 3, 5)
```

Parameter sind lokal. Eine Definition darf frühere Funktionen verwenden. Rekursion und das implizite Übernehmen von Variablen aus der Umgebung sind ausgeschlossen. Die zulässigen Operatoren werden an der entfalteten Formel geprüft. Die Lesart ist die einer ausführbaren Definition mit binären Gleitkommazahlen.

## Was wird gesucht?

1. Identische Teilbäume haben bereits im Ausgangsprogramm gemeinsame Speicherplätze. Die Suche gruppiert benachbarte Rechenoperationen nach äußerem Operator, Argumentposition und innerem Operator. Sie fasst nur an genau einer Stelle weiterverwendete Zwischenergebnisse zusammen. Alle übrigen Eingänge werden formale Parameter. Damit dürfen die Aufrufe unterschiedliche Eingaben und Konstanten verwenden.
2. Pro Runde gewinnt die Gruppe mit der größten positiven Ersparnis nach Entfernen einmal benutzter Namen. Die Ersetzung berücksichtigt nur überlappungsfreie Vorkommen. Neu entstandene Aufrufe können in der nächsten Runde selbst Teil einer neuen Funktion sein. Die Suche endet spätestens nach 32 Definitionen mit höchstens acht Parametern pro automatisch gefundener Funktion. Eine globale Minimalität ist nicht bewiesen.
3. Das Ergebnis muss in UTF-8 kürzer sein und nach dem Einlesen exakt denselben Ausdrucksbaum einschließlich Konstanten, Operatoren und Argumentreihenfolge ergeben. Bei fehlender Ersparnis bleibt der Ausgangstext erhalten. Der Debugger zeigt Fundstellenzahlen und die Ersparnis in beiden Zählweisen. Der [separate Prüflauf](ParameterReplay.java) wiederholt die Entdeckung auf den ursprünglichen Exporten, vergleicht den neuen Quelltext, die entfalteten Bäume und sämtliche Vorhersagen.

## Kosten und Gegenprobe

Die [erste Messung](size.csv) zählt Operatoren, Funktionsnamen, Konstanten und Operandenverweise auf den rechten Seiten. Für jede Funktion zählen außerdem Name und deklarierte Parameter. Syntax wie Klammern, Typangaben, Zuweisungszeichen und der für beide Varianten gleiche Rahmen zählen nicht. Dateigrößen enthalten den gesamten Text.

Die [strengere Messung](structure.csv) zieht pro nur einmal verwendetem Zwischennamen einen Verweis ab, als wäre der Ausdruck direkt eingesetzt. Ein Aufruf ersetzt zwei Operatoren durch einen. Bei k Parametern kostet die Definition 3 + 2k Symbole einschließlich Kopf. Bei n Vorkommen beträgt die Nettoersparnis daher 2n − (3 + 2k) mit expliziten Namen und n − (3 + 2k) nach dem Einsetzen. Beide Rechnungen werden unabhängig vom Java-Code am tatsächlich ausgegebenen Programm geprüft.

Im Vorversuch mit der ersten Zählweise allein wurden nach dem Einsetzen zwölf Programme größer. Die endgültige Auswahl verlangt bei jedem Schritt einen positiven Gewinn auch nach dem Einsetzen. Die Messreihen waren bei dieser Änderung bekannt. Es handelt sich um einen technischen Vergleich an den gegebenen Reihen, keinen unabhängigen Nachweis für neue Anwendungen.

## Grenzen

Die Funktionstexte sind kürzer. An der Zahl der Koeffizienten, der Anzahl von Berechnungen und den Vorhersagen auf unbekannten Eingaben ändert das Auslagern allein nichts. Eine gemeinsame Schreibweise kann Parameter ebenso wenig ersetzen wie fehlende Eingangsgrößen. Wiederholte arithmetische Muster sind noch kein Beleg für ein gemeinsames physikalisches Gesetz.

Die [Auswertung der vorigen Vergleiche](barriers.py) trennt den kleinsten möglichen Fehler von Vorhersagequalität. Für gleiche Eingaben minimiert der jeweilige Mittelwert die Fehlerquadratsumme. Bei 27 Reihen ist der verbleibende RMSE größer als die Berichtstoleranz von 10⁻⁸ der Zielstandardabweichung. Regelsuche liegt auf 59 Reihen an der Untergrenze und das jeweils beste der elf Vergleichsverfahren auf 53. Beim früheren [Test auf zurückgehaltenen Gruppen](../compression59/holdout.csv) verlor die isolierte komprimierte Baumstufe auf allen 25 Problemreihen gegen Extra Trees. Die neue Darstellung ändert diese Funktionswerte nicht. Dieser Teil wurde aus archivierten Messungen berechnet.

## Wiederholung

Der Java-Kontrolllauf aus #1868 und der neue Lauf verwenden dieselbe Obergrenze von 45 Prozess-CPU-Sekunden je Reihe einschließlich Start und Export, eine kooperative Suchfrist von 37 Sekunden, einen Kern, 710 MiB Heap und JDK 25. Die Maxima betragen 15,55 und 28,97 Sekunden, die Summen 303,34 und 436,73 Sekunden. Bei Boston erreichte die vorgelagerte Stufe learned ihr Teilbudget. Die abschließende Abstraktion lief überall innerhalb ihres Teilbudgets. Alle ursprünglichen Sieger wurden wiedergefunden. Diese Messungen trennen den Aufwand der neuen Stufe nicht von Laufzeitschwankungen der übrigen Suche. Der Vorversuch und die nachträgliche Prüfung dienten nur der Diagnose und lieferten keine Kandidaten für den endgültigen Lauf.

Für einen neuen Lauf die [Umgebung und Eingaben](../series59/README.md) mit OLD_CP aus Commit 2eb88124d152ba78327af582e54588ba25d89a28 und dem hiesigen reproduce.sh verwenden. Für die reine Nachrechnung im ausgepackten Messordner die Verzeichnisse architecture-flow und series59 in PYTHONPATH aufnehmen. Dann audit.py, measure.py, structure.py und barriers.py aus diesem Verzeichnis ausführen. Die letzten beiden Skripte prüfen die Zählweise und die Grenzen der vorhandenen Messungen. Der [vollständige Archivvergleich](details.csv) und der [Wiederholungstest](replayed.csv) sind mitgeliefert.
