# Kleinere Formeln für dieselben 6.041 Messwerte

Gegenüber dem [Ausgangsplan aus #1867](../regions59/README.md) werden 45 von 59 Siegern kleiner. Die übrigen 14 bleiben unverändert. Die Vorhersagen aller 59 Sieger stimmen auf allen Zeilen bis auf das letzte Bit mit dem Ausgangslauf überein. Alle 59 Programme wurden exportiert, wieder eingelesen und auf sämtlichen Zeilen nachgerechnet.

| Plan, schrittweise ergänzt | Ausgeschrieben, Summe | Direkt, Summe | Median ausgeschrieben | Median direkt |
|---|---:|---:|---:|---:|
| Ausgangsplan | 51.061 | 29.950 | 435 | 270 |
| + share | 37.669 | 21.189 | 319 | 197 |
| + merge | 37.658 | 21.181 | 319 | 197 |
| + local | 28.131 | 17.885 | 245 | 164 |

Die Summen zählen jede Siegerformel einmal. Ausgeschrieben zählt jede Verwendung eines Ausdrucks. Direkt zählt die Kosten des ausführbaren Prädiktors pro Zeile einschließlich wiederverwendeter Zwischenwerte. Die Summen sinken um 44,9 % und 40,3 %. Die größten absoluten Rückgänge der ausgeschriebenen Operationen erreichen Boston (7.035 auf 3.853), Salaries (4.770 auf 2.565) und Transact (3.885 auf 2.059). [Einzelwerte und Kosten je Stufe](compression.csv)

Der frühere Median von 199 aus der Toleranzauswahl bezeichnet eine andere Auswahlregel. Wird erneut ein Mehrfehler von höchstens 10⁻⁸ der Zielstandardabweichung zugelassen, sinkt dieser Median auf 172. Für die Hauptmessung gilt keine solche Toleranz.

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
        """);
var trace = new SearchTrace();
var archive = trace.run(() -> flow.fit(x, y));
var winner = archive.bestKnown().orElseThrow();
```

Der [vollständige Messplan](CompressProbe.java) übernimmt alle vorherigen Erzeuger vor der Kompression. Die drei optionalen Operationen vereinfachen den aktuellen Sieger. Aufeinanderfolgende Schritte kombinieren die bisher aktivierten Verfahren am selben Ausgangsausdruck. Eine neu übernommene Lösung muss gegenüber der letzten akzeptierten Variante weniger ausgeschriebene und höchstens gleich viele direkte Operationen verwenden. Die Freigabe erfordert einen zulässigen Ausdruck, eine endliche Bereichsauswertung und identische Binärwerte auf jeder Messzeile. Der Ursprung bleibt im Archiv. Die Kompression sieht als Zielwerte nur die Vorhersagen des ursprünglichen Siegers.

- **share** vereinfacht Schwellwerttests in offenen Lücken und nutzt bereits gewählte Grenzen erneut, wenn sie in der jeweiligen Lücke liegen. Eine unabhängige [Strukturprüfung](selectors.csv) auf den 45 Baumsiegern trennt die Effekte. Kürzere Tests allein senken die direkten Kosten von 29.117 auf 23.665. Die Wiederverwendung senkt sie weiter auf 20.356 und hilft auf 29 Reihen.
- **merge** entfernt unbenutzte Zweige, prüft die Ausdehnung eines Teilmodells auf den benachbarten Bereich und fasst bei höchstens 2.048 Zeilen benachbarte gleiche Werte entlang einer Koordinate zusammen. Ein zusätzlicher Erfolg bei mcycle spart elf ausgeschriebene und acht direkte Operationen. Die Reihenfolge beeinflusst die Beiträge. Beim iris-Vorschlag stiegen die direkten Kosten von 706 auf 708. Eine nachträgliche Präzisierung der früheren Meldung REJECTED liefert im separaten Kontrolllauf HIGHER_DIRECT_COST. Die Auswahl ist identisch.
- **local** prüft für einzelne Regionen affine Funktionen je Koordinate. Die Suche vergleicht eine Gerade mit Achsenabschnitt und eine am Rand verankerte Darstellung. Jede muss die ursprünglichen Binärwerte auf der Region treffen. Bei 45 Reihen sinkt die Größe nochmals.

Die Suchstruktur von split bleibt während der Anpassung erhalten. Der Export enthält ausführbare Rechenschritte. Er erhält die Werte, rekonstruiert aber keine ursprüngliche Aufteilung zur erneuten strukturellen Kompression. Die Suche garantiert keine minimal mögliche Formel.

## Grenzen und Übertragbarkeit

Bitgleichheit gilt nur für die gegebenen Punkte. Ein verschobener Grenzwert, eine geänderte Gleichheitsbehandlung oder eine lokale Gerade kann zwischen ihnen andere Ergebnisse liefern. In der separaten [Gruppenprüfung](holdout.csv) auf den 25 früheren Problemfällen ändern sich 2.156 von 3.887 Vorhersagen gegenüber der isolierten alten Baumstufe. Der RMSE sinkt sechsmal und steigt 19-mal. Identische Eingaben sind immer gemeinsam zurückgehalten. Dieser Test vergleicht die Baumstufe mit und ohne Kompression auf den fünf bisherigen Gruppen. Die Prognosepipeline bleibt unverändert.

## Reproduktion

Gleiche Grenze von 45 Prozess-CPU-Sekunden pro Reihe einschließlich Java-Start und Export, 37 CPU-Sekunden kooperative Suchfrist, JDK 25, ein Kern, 710 MiB Heap. Der Kontrolllauf wurde aus #1867 übernommen. Der neue Lauf einschließlich der Kompression benötigte maximal 15,56 Sekunden, der bisherige maximal 16,21. Keine Suchstufe erreichte ihre Frist. Die Summen von 303,34 und 384,82 Sekunden stammen aus verschiedenen Läufen und begründen keine Aussage über Beschleunigung.

Für neue Messungen die [Umgebung und Eingaben](../series59/README.md) mit OLD_CP aus Commit e076392c7e3e8b28f12a815f06308dddd098a06d und dem hiesigen reproduce.sh verwenden. Zur Nachrechnung im ausgepackten Messordner die Verzeichnisse architecture-flow und series59 in PYTHONPATH aufnehmen und audit.py, compression.py sowie gates.py aus diesem Verzeichnis ausführen. Die Archive enthalten die [25.499 geprüften Entscheidungen](details.csv), Kosten und Vorhersagen. Die frühere Siegerformel wird vor jeder Kompression im neuen Archiv erneut identifiziert. Die Java-Nachrechnung und der Gruppentest sind separate Kontrollen und gehen nicht in die Modellwahl ein.
