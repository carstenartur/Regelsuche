# Regelsuche in VS Code

Die Erweiterung öffnet Suchprogramme mit der Endung `.rsearch`. In einem
vertrauenswürdigen Arbeitsbereich startet sie für die Sprachfunktionen Java 25.
VS Code verwendet `JAVA_HOME` oder den Befehl `java` im Suchpfad. Die Suche
selbst startet erst über das Kontextmenü. Die benötigten Dateien bestimmt der Compiler.

## Aus dem Checkout starten

Mit JDK 25, Maven 3.9.9 oder neuer aus der 3.x-Reihe und Node ab Version 20
im Stammverzeichnis des Checkouts ausführen.

```sh
mvn -pl regelsuche-math-algorithms -am compile
node tools/search-language/build.js
node --test tools/search-language/language.test.js
code --extensionDevelopmentPath="$PWD/tools/search-language" "$PWD/tools/search-language/inverse.rsearch"
```

Zum dauerhaften Gebrauch den Ordner `tools/search-language` einschließlich des
erzeugten `regelsuche.jar` als `carstenartur.regelsuche-search-language-0.3.0`
in das Erweiterungsverzeichnis von VS Code kopieren. Anschließend das Fenster
neu laden. Nach Änderungen des Java-Codes die Befehle erneut ausführen und
das JAR aktualisieren.

## Formel für Formel untersuchen

1. [inverse.rsearch](inverse.rsearch) öffnen. Das Programm sortiert die
   Kandidaten nach Fehler und betrachtet bis zu vier davon.
2. „Regelsuche – Suchprogramm im Terminal debuggen“ im Kontextmenü
   wählen und [sample.csv](sample.csv) öffnen.
3. Im Terminal `continue` eingeben. Die Schleife hält beim ersten Kandidaten.
   Den Pfad hinter `Plot` mit gedrückter Strg-Taste anklicken, unter macOS
   mit gedrückter Befehlstaste. Die Vorschau öffnet sich neben dem Programm.
4. `fitted` zeigt die Vorhersagen, `errors` die Restfehler und `back` die
   Ergebnisse der Umkehrung in Spalte 0 im Intervall von 0 bis 7.
   Mit `print f` die Formel ausgeben. Mit `continue` zur nächsten Formel
   gehen oder mit `finish` bis zur Rückgabe laufen.

Jedes `plot` schreibt eine lokale SVG-Datei im temporären Verzeichnis.
Die Diagramme können Messwerte enthalten. Der angezeigte Pfad bleibt nach
der Sitzung nutzbar, solange die Datei vorhanden ist. Bei vertraulichen
Messwerten die Dateien anschließend löschen.

## Das Beispiel bearbeiten

In [residual.rsearch](residual.rsearch) sucht die erste Stufe ein Polynom. Die zweite sucht ein stückweise konstantes Modell auf den Residuen. Erst nach der Addition und einer Bewertung auf den ursprünglichen Zielen kann `union` beide Wege vergleichen. Der so ermittelte Fehler gilt für die bekannten Zeilen. Unabhängige Messwerte für die Abschlussprüfung bleiben außerhalb des Programms.

- Hinter `let name := ` zeigt die Vervollständigung Befehle mit Signatur und Kurzbeschreibung an. Mit **Strg+Leertaste** lässt sie sich manuell öffnen. **Tab** springt zwischen den eingesetzten Argumenten.
- Bei Argumenten erscheinen passende, vorher gebundene Variablen. Hinter `return` stehen Formeln, Prüfberichte und Reihen zur Auswahl. Hinter `refit` stehen Archive mit adaptiver Termbasis.
- Den Mauszeiger über einen Befehl oder einen Variablennamen bewegen, um die Signatur oder den Typ zu lesen. **F12** öffnet die Definition, **Umschalt+F12** die Verwendungsliste, **F2** benennt eine Variable und ihre Verwendungen um.
- Die Gliederung führt zu den Bindungen. „Dokument formatieren“ berücksichtigt die Einrückungseinstellungen des Editors.
- Zum Ausprobieren `union base scored` in `union base extra` ändern. Der Editor meldet die verschiedenen Zielwerte. Diesen Test vor dem Ausführen rückgängig machen.
- „Regelsuche – Haltepunkt vor dieser Zeile umschalten“ fügt per Kontextmenü eine eigene Zeile `breakpoint` ein oder entfernt sie wieder. Die Java-Sitzung `SearchScript.parse(source).debug(x, y)` verarbeitet die Haltepunkte.

Die statische Prüfung berücksichtigt Bindungen, Typen, Argumentanzahl, Herkunft der Zielwerte und Zeitangaben. Ob eine Suche mit konkreten Daten gelingt, prüft die Java-Laufzeit. Ältere Programme mit `fit all`, `run` oder mathematischen Deklarationen erhalten Syntaxfarben. Die typisierten Editorfunktionen gelten für die neue Syntax.

## Befehlsvorrat pflegen

[commands.tsv](commands.tsv) dokumentiert je Zeile den Namen, die
Eingabetypen, den Ausgabetyp und einen deutschen Hilfetext. Die Signaturen
kommen aus `SearchScript.commands()`. Die [Architektur und Pflegeanleitung](../../docs/search-editor.md)
beschreibt, wie neue Befehle automatisch in der Vervollständigung erscheinen.

## Debugger im Terminal

Nach dem Build startet die Konsole auch ohne VS Code. Für den direkten Start
aus dem Quelltext mit einem Klassenpfad `CP` einschließlich der Abhängigkeiten
ist der zweite Aufruf gleichwertig.

```sh
d=tools/search-language
java -cp "$d/regelsuche.jar" SearchConsole "$d/residual.rsearch" "$d/sample.csv"

java -cp "$CP" "$d/SearchConsole.java" "$d/residual.rsearch" "$d/sample.csv"
```

Die CSV-Datei enthält pro Zeile eine Beobachtung ohne Kopfzeile. Rechts steht
die Zielgröße, davor stehen durch Komma getrennte Eingaben mit Dezimalpunkt.
`continue` führt bis zum nächsten Haltepunkt aus. `print r` zeigt die Residuen,
`step` führt einen Befehl aus, `vars` zeigt alle Werte, `trace` die bisherigen
Kandidatenentscheidungen der laufenden Sitzung. `break 9` schaltet den Halt
vor Zeile 9 um. `plot r` zeigt den Pfad zum Diagramm der Residuen.
`plot r fehler.svg` schreibt das Diagramm in eine neue Datei mit dem
angegebenen Namen. `finish` führt bis zur Rückgabe aus.

Am ersten Haltepunkt mit `save fit.rsc` eine neue Datei erstellen und mit
`quit` beenden. Im noch offenen Teil der Quelldatei beispielsweise `partition r`
durch `structure r` ersetzen. Die folgende Sitzung setzt nach dem Haltepunkt fort.

```sh
java -cp "$d/regelsuche.jar" SearchConsole "$d/residual.rsearch" --resume fit.rsc
```

Lokale Speicherstände enthalten die Trainingsdaten. Nur vertrauenswürdige eigene
Dateien laden. Das Format ist auf portable Formeln beschränkt. Weitere Details
stehen in der [Sprachbeschreibung](../../docs/search-script.md).

[archive.rsearch](../../regelsuche-math-algorithms/src/main/resources/de/regelsuche/math/algorithms/scientific/archive.rsearch)
ist die gemeinsame Quelle für die 15 Stufen der Archivversuche. Die
Java-Adapter laden das Programm über `SearchScript.archive().asFlow()`.
Das Modul nimmt die Quelldatei als Ressource in sein JAR auf. Beim direkten
Kompilieren mit javac zusätzlich `regelsuche-math-algorithms/src/main/resources`
in den Klassenpfad aufnehmen. Für den Transfer die Bibliothek als drittes
Argument nach Programm und CSV-Datei angeben. Ohne Bibliothek hat diese
Stufe keine Familien. Die letzte Zeile liefert den beschreibenden Sieger.
Die Versuche exportieren zusätzlich alle Einträge und werten neue Eingaben
separat aus.

## Messunsicherheit, Bilanz und Zählfolgen

| Programm | Dateien in der Reihenfolge des Öffnens | Ergebnis |
| --- | --- | --- |
| [validate.rsearch](validate.rsearch) | [measured.csv](measured.csv), [probes.csv](probes.csv) | Prüfbericht mit möglicher Enthaltung |
| [reservoir.rsearch](reservoir.rsearch) | [reservoir.csv](reservoir.csv) | Bestand des zweiten Wasserspeichers nach einem Zeitschritt |
| [thermal.rsearch](thermal.rsearch) | [thermal.csv](thermal.csv) | Zweiter Wärmespeicher bei umkehrbarem Austausch |
| [series.rsearch](series.rsearch) | Keine | Exakte Koeffizienten von A381961 und Diagramme beider Folgen |

Die CSV-Beispiele enthalten synthetische Werte. Die
[Sprachbeschreibung](../../docs/search-script.md#forschungsprogramme)
erläutert die Spalten und die Grenzen der Aussagekraft.

```sh
cd tools/search-language
java -cp regelsuche.jar SearchConsole validate.rsearch --validate measured.csv probes.csv
java -cp regelsuche.jar SearchConsole reservoir.rsearch reservoir.csv
java -cp regelsuche.jar SearchConsole thermal.rsearch thermal.csv
java -cp regelsuche.jar SearchConsole series.rsearch
```
