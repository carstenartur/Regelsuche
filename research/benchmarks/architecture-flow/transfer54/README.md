# Transfer von 59 auf 54 Tabellen

**Kein allgemeiner Vorsprung.** Beim Beschreiben bekannter Messpunkte erreichen beide Versionen die empirische Untergrenze auf allen 54 Tabellen. Der neue Rechenweg spart 1,48 % direkte Operationen. Die gelernte Bibliothek verbessert den Median der Vorhersage auf unbekannten Eingabegruppen nicht.

## Vier Änderungen im Java-Kern

1. `TransferLibrary.learn(examples)` liest die lokalen Definitionen der 59 Gewinner aus [#1869](https://github.com/carstenartur/Regelsuche/pull/1869). `serialize()` und `parse(text)` speichern Formen und aggregierte Kennzahlen. Der Aufrufer übergibt den eingefrorenen Stand explizit mit `flow.fit(x, y, library)`.
2. Der paarweise Vergleich behält gemeinsame Operatoren und ersetzt andere Teilbäume sowie Blätter durch freie Parameter. Die 21 [Familien](library.tsv) mit mindestens zwei Quellaufgaben verwenden die vorhandene def-Syntax. Bei der Anwendung bindet eine feste Heuristik normalisierte Spalten, Nachbarspalten und Schwellen von −1, 0 und 1. Die Koeffizienten entstehen pro Aufgabe und Trainingsfalte neu.
3. `run rewrite 4000` sucht billigere Rechenwege über gleiche Wertvektoren von Eingängen und Teilbäumen sowie konstante Spalten. Vor der Aufnahme prüft der Kern alle Ausgaben einschließlich des Vorzeichens von Null, Kosten, Sprache und Definitionsbereich. Die Gleichheit gilt nur auf den bekannten Eingaben. Diese Operation ist für die Vorhersage ausgeschlossen.
4. `run transfer 3000` nutzt fünf Familien mit zusammen 18 Operatoren. Bewertet wird die relative Senkung der Fehlerquadratsumme gegenüber linearer Ridge-Regression in drei gruppierten Falten, begrenzt auf ±1 und über Aufgaben gemittelt. Die Priorität gewichtet mit log(1 + Anzahl Quellaufgaben) und dividiert durch geschätzte zusätzliche Basisoperationen. Das ist ein Kostenmodell. Die Prozesszeit wird separat gemessen. Die Strukturentdeckung kennt alle 59 Lernreihen, daher ist nur der neue Durchgang ein externer Test.

## Unbekannte Eingaben

Die [54 Tabellen](manifest) aus [Rdatasets](https://github.com/vincentarelbundock/Rdatasets/tree/master/csv) enthalten 5.740 Zeilen. Keine vorbereitete Datei stimmt mit einer der 59 Lern- oder 41 früheren Tabellen im SHA-256 überein. Jede Tabelle liefert eine Aufgabe. Enthalten sind auch historische und sozialwissenschaftliche Daten. Unterschiedliche Tabellen garantieren keine statistische Unabhängigkeit von Personen, Regionen oder Zeitpunkten. Die [Aufteilung](split.py) hält jede fünfte zufällig permutierte Gruppe identischer Eingaben zurück. 4.524 Zeilen dienen zum Anpassen und 1.216 zur Prüfung. Es handelt sich um einen einzelnen Gruppensplit ohne zeitliche oder personenbezogene Trennung.

`library.predictModel(x, y)` wählt auf inneren Trainingsfalten unter Mittelwert, linearer und quadratischer Ridge-Regression und fünf Erweiterungen der linearen Basis. Die Kontrolle ohne Bibliothek hat die ersten drei Optionen. Nur die Vorhersagefunktion wird hier gemessen. Der vollständige beschreibende Suchplan optimiert ein anderes Ziel.

| Vergleich | Siege | Gleich | Verluste | Median des Vergleichs |
|---|---:|---:|---:|---:|
| Ohne Bibliothek | 8 | 35 | 11 | 0,6877 |
| CatBoost | 25 | 0 | 29 | 0,6747 |
| Extra Trees | 26 | 0 | 28 | 0,6826 |
| Random Forest | 27 | 0 | 27 | 0,7519 |
| XGBoost | 28 | 0 | 26 | 0,7140 |
| Beste Referenz je Tabelle | 1 | 3 | 50 | 0,5221 |

Median mit Bibliothek 0,6956. Gemessen wird RMSE geteilt durch die Standardabweichung der Trainingszielwerte, Gleichstand bis 1e-8. Die vorab festgelegten [Kriterien](protocol.txt) verfehlt Regelsuche beide. Die beste Referenz je Tabelle ist eine nachträgliche Kombination der neun festen Verfahren und des Mittelwerts. Kein einzelnes Verfahren verfügt beim Einsatz über diese Auswahl. Die [Einzelwerte](forecast.csv) und [Gesamtergebnisse](scores) zeigen auch die direkten Vergleiche. Der einzige Sieg gegen diese Kombination gelingt bei crabs, wo die eigene Kontrolle ohne Transfer noch genauer ist.

**Nachträgliche Diagnose.** Auf 40 Tabellen hätte eine andere der acht Optionen einen kleineren Fehler. Mit Kenntnis der Prüfwerte erreicht die beste Menüwahl einen Median von 0,6037. Von 50 Niederlagen wären sechs Siege und drei Gleichstände erreichbar. Bei 41 fehlt im Menü ein gleichwertiger Kandidat. Die [Diagnose](diagnosis.csv) verwendet die Testwerte ausschließlich nach der Messung. Sie ist keine einsetzbare Auswahlregel. Sie betrifft nur die acht tatsächlich angebotenen Vorhersagemodelle.

## Bekannte Eingaben

Die [Vollanpassung](fits.csv) verwendet sämtliche Zeilen und normiert mit deren Zielstandardabweichung. Die Fehleruntergrenze ergibt sich aus dem Mittelwert je identischer Eingabe. Bei 27 Tabellen ist sie positiv. Beide Versionen schlagen den jeweils besten von elf Vergleichen sechsmal und liegen 48-mal gleichauf. Gegen die vier expliziten Formelverfahren Polynom, Ridge, dünn besetztes Polynom und gplearn ergeben sich 32 Siege und 22 Gleichstände. Bei diesen Gleichständen benötigt Regelsuche 14-mal weniger, zweimal gleich viele und sechsmal mehr ausgeschriebene Operationen. Baumknoten und Kernelzentren werden nicht als arithmetische Operationen verglichen.

Alle bisherigen Gewinner bleiben archiviert. Keiner der 270 Transferkandidaten gewinnt. Auf 18 Tabellen verkürzt rewrite den Sieger, auf 36 bleibt er gleich. Ausgeschriebene Operationen sinken von 27.576 auf 26.912, direkte von 17.927 auf 17.662. Alle 5.740 Werte bleiben bitgleich, auch beim [erneuten Einlesen](replayed.csv).

## Budget und Wiederholung

Pro Aufgabe und Verfahren gilt ein Kern mit höchstens 45 Prozess-CPU-Sekunden, im Suchplan 37 Sekunden kooperativ. Die Obergrenze ist gleich, die Ausschöpfung unterschiedlich. Maxima für die Vollanpassung waren 31,81 s zuvor, 8,75 s jetzt und 22,70 s bei den Referenzen. Java-Vollanpassungen enthalten JVM-Start und Export, Python misst die Modellarbeit, die Vorhersage läuft in warmen Prozessen. Keine Aussage über Beschleunigung. Die Bibliothek aus vorhandenen Programmen kostete separat rund 9,65 CPU-Sekunden, bei Wiederholung 4,40 s. Die historischen Suchläufe sind darin nicht enthalten. Die Referenzen sind feste Konfigurationen, keine vollständige Abdeckung aller Spitzenverfahren.

[Umgebung](../series59/versions.md) und [Skript](reproduce.sh) verwenden die vorherigen Referenzimplementierungen. In einem leeren Ordner raw/ mit Dateien Paket_Tabelle.csv entsprechend schema.json bereitstellen. OLD_CP und NEW_CP sind absolute Klassenpfade für #1869 und diesen Stand. TRAIN_DATA und PROGRAMS bezeichnen die 59 vorbereiteten CSV-Dateien und die zugehörigen .search-Dateien aus parameters59. FIRST_CPU benennt einen verfügbaren Kern. Dann bash mit dem Pfad zu reproduce.sh starten. Die ursprüngliche Messung verteilte unabhängige Prozesse auf verschiedene Kerne. Die Hashes prüfen Protokoll, Eingaben und Bibliothek. Zeitbegrenzte Suchen können auf anderer Hardware abweichen.
