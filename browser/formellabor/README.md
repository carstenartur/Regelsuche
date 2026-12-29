# Regelsuche im Browser

Das Formellabor passt sechs Kurvenfamilien an eigene Messwerte an. Die Rechnung läuft in einem Web Worker. Alle Daten bleiben im Browser. Die erzeugte HTML-Datei funktioniert auch offline.

## Messwerte vergleichen

Öffne die erzeugte Datei im Browser. Wähle ein Beispiel oder füge zwei Spalten mit 10 bis 128 Wertepaaren ein. Die x-Werte müssen verschieden sein. Für beide Spalten sind Zahlen von −10.000 bis 10.000 zulässig. Verwende bei Dezimalkommas einen Tabulator oder ein Semikolon als Spaltentrenner. Klicke auf **Formeln vergleichen**.

Die Tabelle zeigt für jede Kurve die Wurzel des mittleren quadratischen Fehlers (RMSE) in den Einheiten von y. Punkte kennzeichnen die Zeilen zur Anpassung, Quadrate jede fünfte Zeile zur Auswahl. Die blaue Linie verbindet die Vorhersagen. Die Auswahl bevorzugt die Kurve mit dem kleinsten Fehler auf diesen zurückgehaltenen Zeilen. Bei fast gleichen Fehlern gewinnt die im Labor früher aufgeführte Familie. Die genaue Regel steht unter **Wie wird ausgewählt?**.

Gerade, Parabel und kubische Kurve verwenden jeweils einen freien konstanten Term. Sinus, Quadratwurzel und natürlicher Logarithmus haben einen freien Faktor und einen konstanten Term. Der Sinus verwendet x im Bogenmaß mit fester Kreisfrequenz 1. Die Wurzel ist nur für x ≥ 0 verfügbar, der Logarithmus für x > 0.

Die Prüfzeilen beeinflussen die Modellwahl. Zur unabhängigen Bewertung sind zusätzliche Messungen erforderlich. Ein kleiner Fehler belegt keine symbolische Identität. Die [vollständige Suche auf der JVM](../../docs/search-clients.md) unterstützt weitere Variablen und Formelstrukturen.

## Offline-Datei erzeugen

Mit JDK 25 und Maven 3 ab 3.9.9 im Stammverzeichnis des Checkouts ausführen.

```sh
mvn -B -ntp -f browser/formellabor/pom.xml verify
```

Danach kann die Datei `browser/formellabor/target/Regelsuche-Formellabor.html` einzeln geöffnet oder weitergegeben werden. Beim ersten Build lädt Maven die Werkzeuge. Für bereits lokal vorhandene Abhängigkeiten kann Maven mit `-o` arbeiten.

Das eigenständige [Maven-Projekt](pom.xml) gehört nicht zum SDK- oder Release-Reaktor. [Build.java](Build.java) kompiliert die [Java-Brücke](src/main/java/de/regelsuche/formellabor/BrowserFit.java) mit den Quellpfaden von [Core](../../regelsuche-core/src/main/java) und [Math Algorithms](../../regelsuche-math-algorithms/src/main/java). TeaVM übersetzt dieselben Klassen, die der JVM-Test zuvor verwendet hat. Der Browser ruft [ScientificFormulaFit.fit](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormulaFit.java) auf. Der Java-Code liefert auch die Aufteilung in Anpassungs- und Prüfzeilen für die Grafik.

Die Beispiele stehen einmal in [examples.json](examples.json). Build und Browser lesen dieselben Werte. Bearbeite die [HTML-Vorlage](index.template.html) für Änderungen an der Oberfläche. Die HTML-Datei und der übersetzte Rechenkern entstehen ausschließlich unter `target/`.

## JVM und Browser vergleichen

Der Build prüft auf der JVM sechs bekannte Kurven sowie ungültige Eingaben. Er verändert die Zielwerte der Prüfzeilen und verlangt identische Formeln und Vorhersagen bei verändertem Prüffehler. Die JVM-Ergebnisse für die Beispiele stehen anschließend in `target/jvm-reference.json`.

Die zusätzliche Browserprüfung benötigt Python ab 3.10, Playwright und Chromium. Die folgenden Befehle verwenden eine eigene Python-Umgebung unter `target/`. Falls Chromium bereits installiert ist, kann `CHROMIUM` den Pfad zur ausführbaren Datei enthalten. Dann entfällt der Installationsschritt für den Browser.

```sh
cd browser/formellabor
python3 -m venv target/venv
target/venv/bin/python -m pip install playwright
target/venv/bin/python -m playwright install chromium
target/venv/bin/python browser_test.py
```

[Der Test](browser_test.py) öffnet das erzeugte HTML offline und beobachtet die Antworten seines Workers. Er prüft für 28 Anpassungen die Modellkennungen, beide Fehlermaße und 588 Vorhersagen mit einer absoluten Toleranz unter 10⁻¹⁰. Hinzu kommen Fehlerfälle, vier Trennzeichen, die Grenzen von 10 und 128 Wertepaaren und eine schmale Ansicht mit 375 Pixeln Breite.

## Quellen und Lizenztexte

Das HTML enthält die [MIT-Lizenz](../../LICENSE) des Projekts sowie [Hinweise](notices/) zur verwendeten Klassenbibliothek. Die Lizenz und NOTICE von TeaVM stammen aus [Version 0.14.1](https://github.com/konsoletyper/teavm/tree/1b7e2445d6cca7d12a0ce88b717e800bc6327670). Die ergänzenden Hinweise behandeln Unicode, Datums- und Zeitklassen, Joda-Time und JZlib. Bei einer Aktualisierung von TeaVM sind auch die zugehörigen Lizenztexte zu prüfen. [Hinweise zum KI-Einsatz](../../docs/ai-use.md)
