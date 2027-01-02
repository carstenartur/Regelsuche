# Ein Compiler für Editor und Ausführung

Der [Editor für VS Code](../tools/search-language/README.md) startet im
vertrauenswürdigen Arbeitsbereich einen lokalen Java-Prozess. Während des
Tippens liest er ausschließlich übergebene Quelltexte. Die Suchsitzung läuft
erst nach Auswahl einer CSV-Datei in einer zweiten JVM. So verbraucht eine
Vervollständigung kein CPU-Budget der Suche.

## Weg einer Anfrage

1. [extension.js](../tools/search-language/extension.js) ordnet die Ausgabe
   der Dokumentversion zu und zeigt die Ergebnisse in VS Code an.
   [language.js](../tools/search-language/language.js) transportiert Anfragen
   und liest die deutschen Kurztexte aus dem Katalog.
2. [EditorServer.java](../tools/search-language/EditorServer.java) bearbeitet
   die Anfragen über die Standardein- und -ausgabe in Eingangsreihenfolge.
   Textfelder sind Base64-kodiertes UTF-8. Eine Leerzeile beendet die Antwort.
3. [ScriptEditor.java](../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScriptEditor.java)
   verwendet die Anweisungen und Typen aus
   [SearchScript.java](../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SearchScript.java).
   Die Fehleranzeige übernimmt die erste Compilerdiagnose. Für Vorschläge
   wertet der Compiler die vollständigen Zeilen vor dem Cursor aus.
   Deshalb verschwindet etwa die Schleifenvariable nach `end`.
4. Beim Umbenennen prüft der Compiler das gesamte geänderte Programm vor
   der Übernahme. Bei Syntaxfehlern zuerst die markierte Zeile korrigieren.

Die TextMate-Grammatik in [grammar.json](../tools/search-language/grammar.json)
färbt lexikalische Formen. Die Prüfung von Typen, Budget, Herkunft der
Zielwerte und adaptiver Termbasis liegt bei Java. Die Diagramme erstellt
die Suchsitzung als SVG. Die Vorschau im Editor zeigt das Bild mit
deaktivierter Skriptausführung.

## Eine Operation hinzufügen

Die Signatur in `SearchScript` und die Ausführung in `SearchSession` ergänzen.
Bei neuen Eingabetypen die Zulässigkeit in `SearchScript.accepts` oder die
Literalprüfung im Compiler festlegen. Gegebenenfalls ein Beispiel für den
Platzhalter in `ScriptEditor` angeben. Der Katalog
[commands.tsv](../tools/search-language/commands.tsv) dokumentiert die
Signatur und den Hilfetext. Der Modultest vergleicht jede Signatur mit
`SearchScript.commands()`. Die Ergänzung eines gewöhnlichen Befehls
benötigt keine Änderung an JavaScript.

Nach der Änderung das JAR neu bauen und [die Tests ausführen](../tools/search-language/README.md).
Die Java-Tests vergleichen die angezeigten Fehler mit den Compilerfehlern.
Die Node-Tests starten die JVM und verwenden für die Einbindung in VS Code
eine simulierte Editor-API. Für die visuelle Prüfung das Entwicklungsfenster
öffnen und das Beispiel mit der Umkehrfunktion durchlaufen.
