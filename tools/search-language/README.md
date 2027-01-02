# Regelsuche in VS Code

Die Erweiterung öffnet Suchprogramme mit der Endung `.rsearch`. Sie benötigt weder einen Build noch eine laufende JVM. Im Stammverzeichnis des Checkouts startet dieser Aufruf ein VS-Code-Entwicklungsfenster mit dem Beispielprogramm.

```sh
code --extensionDevelopmentPath="$PWD/tools/search-language" "$PWD/tools/search-language/residual.rsearch"
```

Zum dauerhaften Gebrauch lässt sich der Ordner `tools/search-language` als `carstenartur.regelsuche-search-language-0.1.0` in das lokale Erweiterungsverzeichnis von VS Code kopieren. Anschließend das Fenster neu laden.

## Das Beispiel bearbeiten

In [residual.rsearch](residual.rsearch) sucht die erste Stufe ein Polynom. Die zweite sucht ein stückweise konstantes Modell auf den Residuen. Erst nach der Addition und einer Bewertung auf den ursprünglichen Zielen kann `union` beide Wege vergleichen. Der so ermittelte Fehler gilt für die bekannten Zeilen. Unabhängige Messwerte für die Abschlussprüfung bleiben außerhalb des Programms.

- Hinter `let name := ` zeigt die Vervollständigung Befehle mit Signatur und Kurzbeschreibung an. Mit **Strg+Leertaste** lässt sie sich manuell öffnen. **Tab** springt zwischen den eingesetzten Argumenten.
- Bei Argumenten erscheinen passende, vorher gebundene Variablen. Hinter `return` stehen Formeln zur Auswahl. Hinter `refit` stehen Archive mit adaptiver Termbasis.
- Den Mauszeiger über einen Befehl oder einen Variablennamen bewegen, um die Signatur oder den Typ zu lesen. **F12** öffnet die Definition, **Umschalt+F12** die Verwendungsliste, **F2** benennt eine Variable und ihre Verwendungen um.
- Die Gliederung führt zu den Bindungen. „Dokument formatieren“ berücksichtigt die Einrückungseinstellungen des Editors.
- Zum Ausprobieren `union base scored` in `union base extra` ändern. Der Editor meldet die verschiedenen Zielwerte. Diesen Test vor dem Ausführen rückgängig machen.
- „Regelsuche – Haltepunkt vor dieser Zeile umschalten“ fügt per Kontextmenü eine eigene Zeile `breakpoint` ein oder entfernt sie wieder. Die Java-Sitzung `SearchScript.parse(source).debug(x, y)` verarbeitet die Haltepunkte. Die Erweiterung selbst startet keinen Prozess und greift auf keine Messdaten zu.

Die statische Prüfung berücksichtigt Bindungen, Typen, Argumentanzahl, Herkunft der Zielwerte und Zeitangaben. Ob eine Suche mit konkreten Daten gelingt, prüft die Java-Laufzeit. Ältere Programme mit `fit all`, `run` oder mathematischen Deklarationen erhalten Syntaxfarben. Die typisierten Editorfunktionen gelten für die neue Syntax.

## Befehlsvorrat pflegen

[commands.tsv](commands.tsv) enthält je Zeile den Namen, die mit Leerzeichen getrennten Eingabetypen, den Ausgabetyp und einen deutschen Hilfetext. Die vier Felder sind mit Tabulatoren getrennt. Die Signaturen entsprechen `SearchScript.commands()`.

| Typ im Katalog | Akzeptierte Eingabe |
| --- | --- |
| `Source` | Datensatz, Residuen oder Archiv |
| `Basis` | Archiv mit adaptiver Termbasis |
| `Dataset` | Datensatz oder Residuen |
| `Millis` | Eine bis sieben Ziffern mit Wert 1 bis 3.600.000 |

Neue Operationen erhalten einen Eintrag in diesem Katalog. Damit stehen Vorschläge, Hilfetext und Argumentprüfung zur Verfügung. Beim Einführen neuer Typen oder Regeln für die Herkunft von Zielwerten auch [language.js](language.js) und [language.test.js](language.test.js) ergänzen. Die Tests laufen offline ab Node 20 mit `node --test tools/search-language/language.test.js`. Sie prüfen die Sprachfunktionen und die Einbindung mit einer simulierten Editor-API. Für den visuellen Test das Beispiel im Entwicklungsfenster öffnen.

## Debugger im Terminal

Mit JDK 25 im Checkout und einem Klassenpfad `CP` für das gebaute Mathematikmodul
einschließlich seiner Abhängigkeiten startet der Java-Quelltext direkt.

```sh
d=tools/search-language
java -cp "$CP" "$d/SearchConsole.java" "$d/residual.rsearch" "$d/sample.csv"
```

Die CSV-Datei enthält pro Zeile eine Beobachtung ohne Kopfzeile. Rechts steht
die Zielgröße, davor stehen durch Komma getrennte Eingaben mit Dezimalpunkt.
`continue` führt bis zum nächsten Haltepunkt aus. `print r` zeigt die Residuen,
`step` führt einen Befehl aus, `vars` zeigt alle Werte, `trace` die bisherigen
Kandidatenentscheidungen der laufenden Sitzung. `break 9` schaltet den Halt
vor Zeile 9 um. `finish` führt bis zur Rückgabe aus.

Am ersten Haltepunkt mit `save fit.rsc` eine neue Datei erstellen und mit
`quit` beenden. Im noch offenen Teil der Quelldatei beispielsweise `partition r`
durch `structure r` ersetzen. Die folgende Sitzung setzt nach dem Haltepunkt fort.

```sh
java -cp "$CP" "$d/SearchConsole.java" "$d/residual.rsearch" --resume fit.rsc
```

Lokale Speicherstände enthalten die Trainingsdaten. Nur vertrauenswürdige eigene
Dateien laden. Das Format ist auf portable Formeln beschränkt. Weitere Details
stehen in der [Sprachbeschreibung](../../docs/search-script.md).

[archive.rsearch](archive.rsearch) überträgt die 15 Stufen aus dem
[früheren Java-Versuch](../../research/benchmarks/architecture-flow/graph54/ArchiveProbe.java)
in benannte Archivschritte. Für den Transfer die Bibliothek als drittes Argument
nach Programm und CSV-Datei angeben. Ohne Bibliothek hat diese Stufe keine Familien.
Die letzte Zeile liefert den beschreibenden Sieger. Der historische Versuch
exportierte zusätzlich alle Einträge und wertete neue Eingaben separat aus.
