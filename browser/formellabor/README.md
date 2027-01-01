# Formellabor · Aus Messwerten eine Formel finden

[Deutsch](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html) · [English](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en) · [Lokale Java-App](#vollständige-suche-auf-dem-eigenen-gerät)

Das Formellabor vergleicht Modelle für eigene Messreihen und berechnet Vorhersagen. Die einzelne HTML-Datei läuft offline. Der Browser verarbeitet die Daten lokal. Der normale Modellvergleich nutzt einen Web Worker. Auch beim Export wird keine Anfrage verschickt.

## Eine Messreihe auswerten

1. **Datei öffnen** liest XLSX (erste Tabelle, maximal 4 MiB) oder UTF-8-Text bis 1 MiB. Alternativ eine Tabelle einfügen. Unterstützt werden 2 bis 128 Spalten mit Tabulator, Semikolon oder Komma. Bei Dezimalkommas Tabulator oder Semikolon verwenden. Doppelte Anführungszeichen schützen Trennzeichen in einem Feld. Zeilenumbrüche innerhalb eines Feldes werden nicht unterstützt. Die automatisch erkannte Kopfzeile lässt sich übersteuern.
2. **Eingabe x** und **Ziel y** auswählen. Für eine zweite Eingabe **z** wählen. Nur die ausgewählten Spalten müssen numerisch sein. Der Browser vergleicht 10 bis 1.024 Messungen, bei wiederholten Eingaben startet die freie Suche. Für den optionalen Abschlusstest sind mindestens 12 Zeilen nötig.
3. Unter **Verfahren** den Schnellvergleich oder die symbolische Suche wählen. **Formeln vergleichen** zeigt die gewählte Formel, die Vorhersagen und die Fehler je Modell. **Neuen Wert vorhersagen** wertet dasselbe Modell an weiteren Eingabewerten aus. Der Hinweis zum Anpassungsbereich bezieht sich auf Minimum und Maximum jeder einzelnen Eingabe.
4. **Residuen anzeigen** zeigt Messwert minus Vorhersage. **Vorhersagen als CSV** speichert Quellzeile, Eingaben, Zielwert, Vorhersage, Residuum, Verwendung und Modell. Bei einer undefinierten Vorhersage im Abschlusstest bleiben Vorhersage und Residuum leer.

Das Beispiel **Kalibrierung** simuliert die Temperatur als Funktion einer Sensorspannung. **Leistung** kombiniert Spannung und Stromstärke zu einer Leistung. Beide Beispiele dienen zum Ausprobieren.

## Sensor kalibrieren

[DS18B20 im Labor öffnen](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#calibration) · [Kennlinien](calibration.md) · [Firmware und Tests](firmware.md) · [Vergleich an 30 realen Temperaturfühlern](calibration-study/README.md#ergebnisse)

1. Bei **Kalibrierung** die Spalten für Rohwert x und Referenz y wählen. Hier zählt genau ein Eingang. Weitere Spalten und die Operatorwahl betreffen die anderen Arbeitsbereiche. Im Beispiel stammen die 21 Mittelwerte aus [Fühler g0.ID0](calibration-study/data/README.md) von Janne Erik Torvela, University of Oulu, CC BY 4.0.
2. Für einen unabhängigen Test ganze Stufen aus dem Inneren des Messbereichs ans Ende stellen und **Letzte 20 %** aktivieren. Diese Zeilen bleiben bis zum Öffnen aus Anpassung, Auswahl, Diagramm und Ergebnisexporten ausgeschlossen. Bei sortierten Daten lägen die letzten Zeilen oft außerhalb des Bereichs. Dort liefert die Kalibrierung keine Vorhersage.
3. Absolute und relative Toleranzen, Richtung und Grenzen vor dem Vergleich festlegen. Das Labor sortiert die verbleibenden verschiedenen x-Werte und reserviert jeden vierten außer dem letzten für die Auswahl. Wiederholungen eines Werts bleiben zusammen. Mit weniger als fünf verschiedenen x-Werten dient der Anpassungsfehler als Ersatz. Im Beispiel ergeben sich 13 Anpassungswerte, vier zur Auswahl und vier zum Test. Die [Studie](calibration-study/README.md) rotiert dagegen je einen Prüfwert.
4. Optional **Kreuzvalidierung nach Messstufe** aktivieren. Sie prüft bei 6 bis 64 Anpassungsstufen auch die inneren Stufen einzeln und vergleicht eine gemischte Tabelle. Die [Ergebnisse an 135 Geräten und weiteren Sensortypen](calibration-study/README.md#kreuzvalidierung-nach-messstufe) zeigen Vorteile und Grenzen. Eine Kennlinie auswählen und die Residuen prüfen. Die Tabelle zeigt vor der Rundung die Fehler der Auswahl und je Zahlenformat den Aufwand. **Rohwert prüfen und Messungen planen** nennt bis zu drei mögliche weitere Prüfstellen. Wer nach Öffnen des Abschlusstests das Modell ändert, braucht frische Prüfwerte.
5. Mit **Bericht** ein eigenständiges HTML-Dokument speichern und bei Bedarf als PDF drucken. **Residuen** liefert die sichtbaren Messungen als CSV. Die Projektdateien des normalen Modellvergleichs enthalten keine Kalibrierung. Eingabetabelle separat aufheben.
6. Zielplattform und Zahlenformat wählen. Die drei Dateien im selben Verzeichnis speichern. Die [Anleitung](firmware.md) erläutert, wie sich Rundung, ADC-Einheiten, Testvektoren, Speicher und Laufzeit auf der eigenen Platine prüfen lassen.

## Vier Experimente zum Einstieg

| Beispiel | Was lässt sich prüfen? |
| --- | --- |
| [Abkühlung](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#cooling) | Vergleiche die kubische Näherung mit dem Exponentialmodell. Die simulierten Daten folgen $T(t)=20+60\exp(-t/30)$. 40 Zeilen dienen der Anpassung, neun der Auswahl, zwölf dem Abschlusstest. |
| [NIST-Kalibrierung](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#norris) | Vergleiche eine Gerade mit flexibleren Modellen an 36 Beobachtungen. Die [Originaldaten von J. Norris bei NIST](https://www.itl.nist.gov/div898/strd/lls/data/LINKS/DATA/Norris.dat) stehen hier in der Spaltenfolge x, y. NIST nutzt für die Referenzgerade alle Zeilen. Das Labor hält Zeilen zur Prüfung zurück. |
| [Schwingung](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#oscillation) | Ermittle Frequenz und Phase einer simulierten Spannung. Öffne den Abschlusstest erst nach der Modellwahl. |
| [Wiederholungen](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#repeats) | Vergleiche die Streuung dreier simulierter Messungen je Spannung mit einer Toleranz von 0,05 V. |

Die Web-App bietet je nach Browser die Installation oder das Hinzufügen zum Home-Bildschirm an.
Nach der ersten erfolgreichen Zwischenspeicherung lässt sie sich offline starten.
Der Offline-Speicher enthält nur die App und ihre Symbole. Eigene Daten vor dem Schließen als Projekt sichern.

## Speichern und Weitergeben

**Projekt speichern** schreibt eine editierbare JSON-Datei mit den Formeln, Einstellungen und
**allen** Tabellenspalten einschließlich verdeckter Testwerte. Diese Datei ist unverschlüsselt.
**Projekt öffnen** prüft die Struktur und berechnet die Vorhersagen neu. Die Herkunft der
Daten und die ursprüngliche Modellwahl bleiben ungeprüft.

**Bericht · HTML / Druck** erzeugt ein eigenständiges Dokument mit sichtbaren Messpunkten,
Kennzahlen, Formeln, Diagrammen und LaTeX. Für eine PDF-Datei den Bericht öffnen und im
Druckdialog als PDF speichern. **Diagramm · SVG** exportiert die gewählte Ansicht als Vektorgrafik.
Wer ausschließlich die Formel teilen will, wählt im Formelexport etwa LaTeX oder JSON.

## Vom Messwert zur verwendbaren Formel

**Symbolische Suche · offline** kombiniert Rechenoperationen, schätzt unter anderem Zeitkonstanten und Frequenzen und liefert bis zu 32 Vorschläge. Weitere Eingabespalten lassen sich direkt auswählen. Die externe JVM ist dafür optional. [Suchverfahren und Grenzen](discovery.md).

Wiederholte Eingabekombinationen bleiben im Entwicklungsdatensatz in einer Gruppe. Zur Auswahl dient jede fünfte Gruppe oder wahlweise das letzte Fünftel nach erstem Auftreten. Bei zeitlich sortierten Daten mit eindeutigen Eingaben ist letztere Option ein zeitlicher Block. Der optionale Abschlusstest trennt immer die letzten Zeilen ab, unabhängig von Wiederholungen. Für Tests an unabhängigen Proben vollständige Messreihen passend anordnen.

Ein Klick auf eine Tabellenzeile oder einen Punkt der Pareto-Front wechselt zwischen Formeln. Die gestrichelte Vergleichskurve, die [Diagnose und Messplanung](diagnostics.md) und die Vorhersage beziehen sich auf dieselbe Eingabereihenfolge. Der RMSE allein nach der Modellwahl beweist keinen funktionalen Zusammenhang.

**Formel kopieren oder exportieren** erstellt aus dem geprüften Ausdruck einen Formelbaum und gibt ihn unter anderem als LaTeX, MathML, Excel, Calc, Java, Python, NumPy oder SymPy aus. Im JSON-Format bleiben auch die Vorzeichen von Null erhalten. Der Schnellvergleich überprüft Vorhersagen gegen den Java-Worker, die lokale Suche den Anpassungsfehler gegen ihre interne Spaltenrechnung. Die direkte Java-Suche übergibt nur die Anzeigeformel des Gewinners. Deren Neuauswertung ist kein Äquivalenznachweis. Nicht lesbare Prädiktoren bleiben im Java-Bericht.

**Computeralgebra** erzeugt je nach Ausdruck Ableitungen, Stammfunktionen, Umkehrungen sowie für geeignete Polynome Nullstellen, Extremstellen, Wendepunkte und Grenzwerte. Hinweise zum Definitionsbereich beachten. Das Labor ersetzt kein allgemeines Beweissystem.

## Modellwahl im Schnellvergleich verstehen

Das Labor prüft Gerade, Parabel, kubische Kurve, Sinus, Wurzel, natürlichen Logarithmus, Kosinus, Exponentialfunktion und Tangens. Winkel sind im Bogenmaß angegeben, die Kreisfrequenz ist fest auf 1 gesetzt. Bei zwei Eingaben kommen eine lineare Ebene sowie Modelle für die Differenz, das Produkt und den Quotienten hinzu. Das Diagramm zeigt dann die Messzeilen in Eingabereihenfolge. Der blaue Verlauf bei einer Eingabe verbindet Vorhersagen an den Messstellen und kann Polstellen dazwischen überbrücken.

**Operatoren** begrenzt die mathematischen Ausdrücke vor der Anpassung. Der Kern prüft auch den fertigen Ausdruck. Wenn Addition oder Multiplikation fehlen, vergleicht das Labor die verbleibenden Grundformen ohne freien Faktor und Offset. Damit kann etwa bei allein zugelassener Division direkt x/z geprüft werden. Der Schnellvergleich erzeugt ausschließlich die angebotenen Familien. Er bildet x² und x³ durch Multiplikation. Die Einstellungen für Potenz, hyperbolischen Tangens, Arkustangens, Vorzeichen, Betrag und benannte Konstanten gelten für die freie Suche und die JVM.

Jede fünfte Zeile dient zur Modellwahl nach dem kleinsten RMSE in den Einheiten von y. Praktisch gleiche Fehler werden gemäß **Wie wird ausgewählt?** im Labor behandelt. Die Auswahlzeilen liefern daher keine unabhängige Güteaussage. Mit **Abschlusstest** bleiben die letzten 20 % der Messungen (abgerundet) von Anpassung, Auswahl und Toleranzberechnung ausgeschlossen. Erst **Abschlusstest öffnen** zeigt den Testfehler des aktuell gewählten Modells. Weitere Vergleiche auf diesem Test sind explorativ. Für eine erneute unabhängige Bewertung nach Änderungen am Modell sind neue Messungen nötig. Ein kleiner Fehler belegt keine Identität.

## Eine symbolische Suche vorbereiten

**API-Export** erlaubt 8 bis 1.024 Zeilen und bis zu 16 Eingabespalten. Die Angabe vor dem Download zeigt, wie viele Zeilen die Suche erhält. Bei aktiviertem **Abschlusstest** lassen die JSON-Anfrage und die Trainings-CSV die letzten 20 % der Messzeilen weg. Bei 23 Messungen erhalten beide Dateien also die ersten 19 Zeilen. Mindestens acht Zeilen müssen nach dem Abzug verbleiben. Das Ausschalten des Abschlusstests gibt alle Messungen zum Training frei. Die separate Datei **Vorhersagen als CSV** enthält die sichtbaren Messungen und kennzeichnet ihre Verwendung. Testzeilen erscheinen erst nach dem Öffnen des Abschlusstests. Die **Trainingsdaten als CSV** verwenden einen Dezimalpunkt und enthalten den Zielwert in der letzten Spalte. Die JSON-Datei enthält zusätzlich Profil, Zeitbudget, Verfahrensauswahl und Bereichszusage für die [Java-Workbench](../../docs/search-clients.md). Dort in **Formelsuche für Messwerte** die Datei über **Formellabor-JSON laden** öffnen und die Suche bei Bedarf starten.

Die Standardauswahl lässt die drei optionalen Felder weg. Änderungen erzeugen je nach Auswahl Listen für `allowedOperators`, `preferredOperators` und `allowedConstants`. Eine leere Liste erlaubter Konstanten schaltet alle benannten Konstanten aus.

**ERBench bevorzugen** gibt den neun Grundoperatoren aus dem [ERBench-Leitfaden](https://equation-discovery.ti2.fmi.uni-jena.de/submission/submission.html) in der Java-Suche Vorrang, soweit sie erlaubt sind. Bereits gesperrte Operatoren bleiben gesperrt. Der lokale Modellvergleich bleibt von dieser Präferenz unberührt.

**Nur bevorzugte erlauben** sperrt die übrigen Operatoren sowohl im Labor als auch in der exportierten Anfrage. Das kann passende Modelle ausschließen. Zum Ausprobieren das Beispiel **Wurzel** aufrufen und **ERBench bevorzugen** wählen. Das Wurzelmodell bleibt verfügbar. Erst **Nur bevorzugte erlauben** sperrt den Wurzeloperator. **Alle Operatoren freigeben** hebt die Sperren und Präferenzen auf. Die Auswahl der Konstanten bleibt erhalten.

Für die Suche ohne Server verarbeitet der SDK-Befehl `domains scientific run auftrag.json` dieselbe Datei lokal. Er schreibt den Ergebnisbericht als JSON auf die Standardausgabe. Die Reihenfolge der gewählten Eingabespalten bestimmt die Namen `x0`, `x1` usw. Die letzte Spalte enthält die Zielwerte.

## Offline-Datei erzeugen

Mit JDK 25 und Maven 3 ab 3.9.9 im Stammverzeichnis des Checkouts ausführen.

```sh
mvn -B -ntp -f browser/formellabor/pom.xml verify
```

Danach kann die Datei `browser/formellabor/target/Regelsuche-Formellabor.html` einzeln geöffnet oder weitergegeben werden. Beim ersten Build lädt Maven die Werkzeuge. Für bereits lokal vorhandene Abhängigkeiten kann Maven mit `-o` arbeiten.

Das eigenständige [Maven-Projekt](pom.xml) gehört nicht zum SDK- oder Release-Reaktor. [Build.java](Build.java) kompiliert die [Java-Brücke](src/main/java/de/regelsuche/formellabor/BrowserFit.java) mit den Quellpfaden von [Core](../../regelsuche-core/src/main/java) und [Math Algorithms](../../regelsuche-math-algorithms/src/main/java). Die JVM liefert den [gemeinsamen SDK-Katalog](../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/ScientificSearchCatalog.java) aus den Quellen desselben Checkouts. TeaVM übersetzt dieselben Klassen, die der JVM-Test zuvor verwendet hat. Der Browser ruft [ScientificFormulaFit.fit](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java) auf. Der Java-Code liefert auch die Aufteilung in Anpassungs- und Prüfzeilen für die Grafik.

Die sechs Referenzbeispiele stehen in [examples.json](examples.json). Die [HTML-Vorlage](index.template.html) bindet beim Bau [Stile](style.css), [Tabelleneingabe](data.js), [Vergleich](compare.js), [API-Export](catalog.js) und [Ereignisse](events.js) ein. Die HTML-Datei und der übersetzte Rechenkern entstehen ausschließlich unter `target/`.

## JVM und Browser vergleichen

Der Build prüft auf der JVM die ursprünglichen sechs Kurven, die neuen Familien, Operatorgrenzen und ungültige Eingaben. Er verändert die Zielwerte der Prüfzeilen und verlangt identische Formeln und Vorhersagen bei verändertem Prüffehler. Die JVM-Ergebnisse für die Beispiele stehen anschließend in `target/jvm-reference.json`.

Die zusätzliche Browserprüfung benötigt Python ab 3.10, Playwright und Chromium. Die folgenden Befehle verwenden eine eigene Python-Umgebung unter `target/`. Falls Chromium bereits installiert ist, kann `CHROMIUM` den Pfad zur ausführbaren Datei enthalten. Dann entfällt der Installationsschritt für den Browser.

```sh
cd browser/formellabor
python3 -m venv target/venv
target/venv/bin/python -m pip install playwright
target/venv/bin/python -m playwright install chromium
target/venv/bin/python browser_test.py
```

[Der Test](browser_test.py) öffnet das erzeugte HTML offline und beobachtet die Antworten seines Workers. Er prüft für 28 Anpassungen die Modellkennungen, beide Fehlermaße und 588 Vorhersagen mit einer absoluten Toleranz unter 10⁻¹⁰. Hinzu kommen Fehlerfälle, vier Trennzeichen, CSV-Import, Dezimalkommas, die neuen Funktionen, zwei Eingaben, Operatorgrenzen, Abschlusstest, Vorhersage, Trainingsdateien mit 16 frei gewählten Eingabespalten und ausgeschlossenen Testwerten, 1.024 Messungen sowie Ansichten von 320 bis 1.280 Pixeln Breite.

## Quellen und Lizenztexte

Das HTML enthält die [MIT-Lizenz](../../LICENSE) des Projekts sowie [Hinweise](notices/) zur verwendeten Klassenbibliothek. Die Lizenz und NOTICE von TeaVM stammen aus [Version 0.14.1](https://github.com/konsoletyper/teavm/tree/1b7e2445d6cca7d12a0ce88b717e800bc6327670). Die ergänzenden Hinweise behandeln Unicode, Datums- und Zeitklassen, Joda-Time und JZlib. Bei einer Aktualisierung von TeaVM sind auch die zugehörigen Lizenztexte zu prüfen. [Hinweise zum KI-Einsatz](../../docs/ai-use.md)

## Vollständige Suche auf dem eigenen Gerät

Die [Java-App vom letzten veröffentlichten Hauptzweig](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.jar) kann einzeln heruntergeladen werden. Der obige Build erzeugt sie auch lokal. Mit JDK 25 starten und die im Terminal ausgegebene lokale Adresse im Browser öffnen.

```sh
java -jar browser/formellabor/target/Regelsuche-Formellabor.jar
```

Bei einer heruntergeladenen Datei den Pfad im Befehl entsprechend anpassen. Unter **API-Export** die Eingaben, das Profil und die Verfahren einstellen. **Vollständige Java-Suche starten** führt den SDK-Auftrag direkt aus. Bei der direkten Suche bleiben im Unterschied zum exportierten SDK-Auftrag auch die Auswahlzeilen im Browser. Mindestens acht Zeilen müssen zur Anpassung verbleiben. Die Java-App zeigt den Gewinner und speichert auf Wunsch den JSON-Bericht mit ausgeführten Suchstufen und Kosten. Der Abschlusstest bleibt im Browser. Die Adresse gilt für diese Sitzung und bindet ausschließlich an 127.0.0.1. Die Anwendung mit Strg+C beenden. Die separat geöffnete HTML-Datei bleibt netzwerkfrei.


## Zusätzliche Prüfungen

Nach dem Build im Verzeichnis `browser/formellabor` die Tests mit Node.js und der oben beschriebenen Python-Umgebung ausführen.

```sh
node formula_test.js --jvm
node discovery_test.js
node diagnostics_test.js
node calibration_test.js
node firmware_test.js
python3 calibration_ui_test.py
python3 model_test.py
python3 xlsx_test.py
python3 projects_test.py
python3 pwa_test.py
python3 launcher_test.py
```

Der lokale XLSX-Import liest die erste Tabelle mit bis zu 1.024 Datenzeilen und 128 Spalten. Für komprimierte Arbeitsmappen wird ein Browser mit `DecompressionStream('deflate-raw')` benötigt. Es gelten 4 MiB Dateigröße und 1 MiB für die extrahierte Tabelle. Datumszellen sind numerische Serienwerte. Formelzellen zuerst durch Werte ersetzen.

[Zehn Messungen im Solar-Duell](solar/README.md) · Direktstart mit `#solar`.
