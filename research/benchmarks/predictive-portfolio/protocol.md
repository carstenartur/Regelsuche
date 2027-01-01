# Versuchsaufbau und Wiederholung

Stand 1. Januar 2027, Basis 572fd2dec48de480550a847719dfc774260ed281. Die Messung untersucht Vorhersagefehler. Exakte Gleichheit wird hier nicht behauptet. Alle Java-Einstiege sind optional. Vorhandene Clients verwenden weiterhin ihre bisherigen Methoden.

## Vergleich

- Eine CPU je Prozess und Variante. Maximal 45 Prozess-CPU-Sekunden pro Aufteilung inklusive Übergabe an Java, JVM-Start und Auswahl. Datensätze, Bibliotheksimporte und das nachträgliche Auswerten der Testfehler liegen außerhalb. Die neue Suche hat intern 39 CPU-Sekunden ab Beginn des Java-Auftrags. Die Zeitgrenzen sind kooperativ. Beim Überschreiten des äußeren Limits verwirft der Auswerter den Lauf. Die absolute Laufzeit hängt von der Systemlast ab.
- **old** ist die adaptive Kontrolle von #1858 mit drei Zusatzblöcken. **new** ist der Vorversuch mit separater Validierungswahl, Näherungssuche und ohne Zeitreserve oder allgemeines Profil. **reserve** ist die abschließende Variante. Sie reserviert ein Drittel des verbleibenden Zeitfensters für Anpassung und Auswahl, lässt zusätzlich SYMBOLIC_REGRESSION mit maximal zwei CPU-Sekunden innerhalb des Gesamtlimits zu und prüft dessen Endformel sowie höchstens drei portable Ränge. Die Unterschiede zwischen new und reserve umfassen beide Änderungen. Ein zusätzlicher Entwicklungslauf mit Profil diente der Fehlersuche. Er wird nicht als kontrollierte Vergleichsreihe gewertet.
- Die Kandidaten werden an Fitdaten angepasst und nur anhand der separaten Validierungszeilen verglichen. Zeitfenster, Gruppen und Betriebsbereiche stammen aus dem [Gruppenvergleich](../grouped-formulas/README.md). Der Aufrufer muss die Trennung von Training, Validierung und späterem Test sicherstellen. Bei der Batterie wird die logarithmische Vorhersage für die Auswahl in Zyklen umgerechnet. CO und NOₓ behalten die äußere lineare Kalibrierung des Vergleichs. Der Testfehler ist der gepoolte RMSE. Für NOₓ zählt 2015, 2013 und 2014 stehen als Zusatzkontrollen in measurements.csv.
- Die Referenzen der 13 vorhandenen Reihen stammen aus der Spalte ref_rmse des archivierten Vergleichs unter derselben CPU-Grenze. Die drei zusätzlichen Aufgaben nutzen lokale scikit-learn-Datensätze. Diabetes verwendet die zehn Eingänge des mitgelieferten Datensatzes, Iris die ersten drei Spalten zur Vorhersage der Blütenblattbreite und Linnerud die drei Übungswerte zur Vorhersage des Gewichts. Pro Reihe fünf sich überlappende Aufteilungen mit 60/20/20 Prozent. Jede Trainingszeile ist eine eigene Gruppe. Der kleine Linnerud-Datensatz hat nur 20 Beobachtungen. Die Referenzen Ridge, Extra Trees, Random Forest und Histogram Gradient Boosting wurden jeweils unter derselben Obergrenze neu gemessen. Die beste Referenzfamilie wird je Reihe nachträglich ermittelt. Es gibt keine Aussage über eine weltweite Bestleistung oder statistisch gesicherte Überlegenheit.
- Zwölf künstliche Gesetze mit drei Ziehungen, 96 Trainings-, 32 Validierungs- und 128 Testpunkten. Additives Rauschen mit σ = 0,001 auf den ersten beiden Teilen. Der Test misst gegen exakte Werte. Die ersten sechs Gesetze entsprechen der Suchgrammatik, die übrigen testen Übertragung. Die Auswahl der Gesetze erfolgte in Kenntnis des Verfahrens. Dieser Test vergleicht old mit new.
- Die Endmessung nutzt denselben Auswahlcode wie die Auslieferung. Danach wurde die Meldung stopped präzisiert, damit das Ende des Zeitfensters für die Erzeugung nur bei dort tatsächlich beobachtetem Abbruch zählt. Eine reine Diagnoseänderung führt zu keiner erneuten Messung.

## Nachrechnung

Mit pandas und NumPy im Verzeichnis der Tabellen ausführen.

```sh
python3 verify.py
```

Für die Neumessung die Module gemäß [Gruppenvergleich](../grouped-formulas/README.md) mit JDK 25 kompilieren und die dortigen 46 NPZ-Dateien vorbereiten. In einem leeren Arbeitsverzeichnis unter Linux mit einer verfügbaren CPU-Nummer starten. Getestet wurden NumPy 2.3.5, pandas 2.2.3, SciPy 1.17.0 und scikit-learn 1.8.0. Der Aufruf führt die Varianten seriell aus. Bei der ursprünglichen Messung arbeiteten mehrere getrennte Prozesse auf jeweils einem Kern. Die Zeitgrenze kann die gewählte Formel verändern.

```sh
bash "$REPO/research/benchmarks/predictive-portfolio/run.sh" "$NPZ_DIRECTORY" 0
```
