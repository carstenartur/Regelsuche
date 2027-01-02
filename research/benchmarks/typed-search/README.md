# Benannte Zwischenergebnisse im Suchprogramm

## Ergebnis

Alle 2 310 Vergleiche zwischen Java und DSL stimmen bitgenau überein.
Das umfasst 163 860 Werte auf Trainingszeilen und 66 240 auf Prüfzeilen in
drei Läufen. Das Maximum der gemessenen CPU-Zeit für Anpassung und Vorhersage
betrug 490 ms. Die neuen Residuenstrategien ändern die Prognosen deutlich.
Die Tabellen zeigen die Mediane der normierten Prüf-RMSE und die Zahl der
besseren, gleichen und schlechteren Ergebnisse in dieser Reihenfolge.

| 100 synthetische Blindaufgaben | Vergleichsplan | Median vorher | Mit Residuen | Besser / gleich / schlechter |
|---|---|---:|---:|---:|
| Zweite Struktursuche | Einmal Struktur | 0,5113 | 0,2214 | 98 / 0 / 2 |
| Polynom auf Residuen | Struktur und Polynom (SP) | 0,1276 | 0,1380 | 31 / 42 / 27 |
| Partition auf Residuen | Struktur und Partition (ST) | 0,3776 | 0,2304 | 86 / 0 / 14 |

| 54 bekannte Tabellen | Vergleichsplan | Median vorher | Mit Residuen | Besser / gleich / schlechter |
|---|---|---:|---:|---:|
| Zweite Struktursuche | Einmal Struktur | 0,6946 | 0,6993 | 33 / 1 / 20 |
| Polynom auf Residuen | SP | 1,5170 | 1,7565 | 17 / 22 / 15 |
| Partition auf Residuen | ST | 0,8099 | 0,7554 | 28 / 3 / 23 |

Die zusätzliche Struktursuche erhält innerhalb derselben Obergrenze einen
zweiten Suchschritt. Bei der Partition ändern sich ausschließlich Ziel und
Zusammensetzung der zweiten Stufe. Die beiden Suchoperationen bleiben dieselben.
Die Rangfolge hängt von der Aufgabe ab. So erzielt das einzelne Polynom auf
den Blindaufgaben einen Median von 0,1276 und schlägt dort die zweifache
Struktursuche 68-mal. Ein Wechsel der Standardstrategie ist nicht begründet.

Die DSL braucht in zwölf gepaarten Zeitblöcken 58,02 statt 52,87 CPU-Sekunden
(+9,74 %). Die drei JVMs zeigen −10,41 %, +18,35 % und +25,06 %. Das Ziel
von höchstens fünf Prozent zusätzlichem Aufwand ist damit verfehlt. Die große
Streuung spricht gegen eine präzise allgemeine Kostenschätzung.

Das Wiederaufnehmen dreier alternativer Fortsetzungen kostet in neun Blöcken
22,32 statt 30,41 CPU-Sekunden für drei vollständige Skriptdurchläufe
(26,60 % weniger). Die von Hand geteilte Java-Variante benötigt 21,62 Sekunden.
Der praktische Vorteil liegt im Wiederverwenden des Zwischenstands ohne
zusätzliche Java-Steuerung. Die Prognosen bleiben dabei gleich.
Bei der [zweiten lokalen Messreihe](sequential.csv) nach dem Hauptversuch
sinken die Zeiten von 26,28 auf 18,42 Sekunden (29,91 % weniger).
Die geteilte Java-Variante benötigt hier 19,11 Sekunden. Gegenüber manuell
geteilter Arbeit ist kein stabiler Vorsprung erkennbar.

## Prüfplan

**Gleicher Rechenaufwand als Obergrenze.** Jede Methode erhält pro Aufgabe
einen Kern, 710 MiB Java-Heap, 4 000 ms Prozess-CPU insgesamt und 1 500 ms
pro Suchoperation. Ein Überschreiten der Gesamtgrenze durch Anpassung und
Vorhersage bricht den Versuch ab. Die Grenzen werden kooperativ geprüft.
Ungenutzte Zeit wird weder künstlich verbraucht noch auf die nächste Aufgabe
übertragen. Der Vergleich gilt für warme, vorbereitete Pläne ohne Haltepunkte.
Er misst keine Startzeit und keine längeren Suchbudgets.

**Gleichwertigkeit.** [Probe.java](Probe.java) stellt fünf direkt in Java
konfigurierten `SearchFlow`-Plänen jeweils ein `SearchScript` gegenüber.
Beide verwenden denselben mathematischen Kern. Die Einzelstufen `structure`,
`polynomial` und `partition` sowie `structure` gefolgt von `polynomial` (SP)
oder `partition` (ST) wählen jeweils den kleinsten Trainingsfehler aus dem
kumulativen Archiv. Der Versuch verlangt bitgleiche Vorhersagen auf *allen*
Trainings- und Prüfzeilen. Dieser Vergleich prüft die Ablaufsteuerung,
nicht die Vollständigkeit des gesamten Befehlsvorrats.

**Neue Strategien.** Drei weitere Skripte suchen nach `structure` eine
zusätzliche Formel für die Residuen und addieren sie zum ersten Modell.
Der erste Vergleichspartner für die erneute Struktursuche ist die einzelne
Struktursuche. Bei Polynom und Partition dienen SP und ST mit derselben
Folge von Suchoperationen als Vergleich. Es gibt keine nachträgliche Auswahl
der günstigsten Strategie pro Aufgabe.

**Testdaten.** Die 54 bereits untersuchten [Tabellen](../architecture-flow/transfer54/manifest)
verwenden die bekannten gruppierten Teilungen mit 4 524 Trainingszeilen und
1 216 zurückgehaltenen Zeilen. Sie sind Entwicklungsdaten. Weitere 100 Aufgaben
sind synthetische Blindtests mit jeweils 64 Trainings- und 32 Prüfpunkten.
Der [Generator](experiment.py) erzeugt je 20 Aufgaben für fünf Funktionsfamilien
mit zwei Eingängen (quadratisch, trigonometrisch, Sprung mit Trend,
Wechselwirkung mit Betrag, Wurzelquotient) und je 25 Aufgaben für vier
Rauschstufen (0, 0,02, 0,1 und 0,3 Standardabweichung). Koeffizienten,
Trainingsdaten und Prüfzeilen haben getrennte Zufallsströme. Die Familien
sind bekannt. Die synthetischen Prüfzielwerte entstehen erst beim Auswerten
nach Abschluss der drei Vorhersageläufe. Keine Methode bekommt Prüfziele.
Die synthetischen Fälle sind keine unabhängig erhobenen Messdaten.

**Auswertung.** Der Fehler je Aufgabe ist der RMSE auf den Prüfzeilen,
geteilt durch die Standardabweichung der Trainingszielwerte. Bis einschließlich
1e-8 absoluter Differenz gilt Gleichstand. Die vor dem ersten Durchlauf
[festgehaltenen Dateien](protocol.sha256) prüfen Anzahl und Identität der
Aufgaben und Pläne, gültige Einzelwerte und die Wiederholbarkeit der
Vorhersagen. Die drei Durchgänge in getrennten JVMs variieren die Reihenfolge
der Aufgaben und Verfahren. Sie wiederholen dieselben Aufgaben und erhöhen
die Stichprobengröße nicht. Mit den [Einzelwerten](measurements.csv) lassen sich
die Mediane und Paarvergleiche nachrechnen. Die fünf gemeinsamen Fehler stehen
in den Spalten `dsl_*`, die Laufzeiten der 13 Verfahren separat in `ns_*`.

## Laufzeitmessungen

[Die gepaarten Zeitblöcke](timings.csv) folgen nach zehn Aufwärmaufgaben und
dem vollständigen Vorhersagelauf. In vier Blöcken pro JVM durchläuft jeder Arm
alle fünf Pläne auf allen 154 Aufgaben. Java und Skript wechseln die erste
Position. Pro Block misst die Betriebssystemuhr die Prozess-CPU für Anpassung,
Vorhersage und Prüfsumme, ohne Einlesen und Kompilieren. Einzelne CPU-Abfragen
haben hier eine Auflösung von 10 ms. Einzelwerte von null bedeuten entsprechend
keine messbare Zeitdifferenz. Für den relativen Aufwand zählen die Summen über
alle Blöcke.

**Separater Zusatzversuch.** [Branches.java](Branches.java) vergleicht dieselben
drei Residuenvarianten pro Aufgabe als Bündel. Ein Arm startet jedes Skript neu,
ein zweiter setzt nach dem gemeinsamen Schritt `residuals` aus demselben
Speicherstand fort. Der dritte teilt diesen Schritt von Hand in Java. Jeder Arm
hat insgesamt 12 CPU-Sekunden pro Bündel und dieselben Suchfristen. Die Prüfung
schließt die Berechnung des gemeinsamen Anfangs ein und verlangt bitgleiche
Prüfprognosen. Nach einem vollständigen Aufwärmdurchgang rotiert die Reihenfolge
der Arme über alle Aufgaben und drei Messblöcke in jeder der drei separaten JVMs.
Die [Blockzeiten](branches.csv) sind in Nanosekunden angegeben. Die Messung
umfasst das Wiederaufnehmen im Arbeitsspeicher. Ein Dateiexport ist nicht enthalten.

Die Zeitmessung des Zusatzversuchs startete einmal separat und ein zweites Mal
durch das ergänzte Reproduktionsskript nach dem Hauptversuch. Beide lokalen
Aufrufe verwendeten denselben Ausgabepfad. Die ersten acht Zeilen der ersten
Serie stammen deshalb aus den bereits protokollierten Terminalausgaben.
Die letzte Zeile und die zweite Serie blieben in der Datei erhalten.
Das fertige Skript führt den Zusatzversuch einmal nach dem Hauptversuch aus.
Die Zeitwerte beziehen sich auf die interpretierte Ausführung der DSL.

## Reproduktion

Linux mit `taskset`, JDK 25 und Python 3 mit NumPy verwenden. Hier liefen
OpenJDK 25.0.5.1 (Zulu), Serial GC und NumPy 2.3.5 auf AMD EPYC 9V74.
Der Hauptversuch und der erste Zusatzversuch liefen zeitweise gleichzeitig
auf verschiedenen, jeweils einzeln zugewiesenen Kernen. Schwankungen durch
andere Prozesse, JIT und Speicherbereinigung sind möglich.

1. In einem leeren Arbeitsordner `data/` mit den 54 unveränderten vollständigen CSV-Dateien aus [transfer54](../architecture-flow/transfer54/README.md) bereitstellen. Das Skript prüft alle SHA-256-Werte und erzeugt die alten Teilungen erneut.
2. `CP` auf den absoluten Klassenpfad des gebauten Mathematikmoduls mit seinen Abhängigkeiten setzen. `FIRST_CPU` gibt den zulässigen logischen Kern an.
3. `bash /absoluter/pfad/zu/typed-search/reproduce.sh` starten. Verglichen werden die Ausgaben im Arbeitsordner. Die Zeitwerte hängen vom Rechner ab.

## Direkte Ausführung linearer Pläne

Nach dem ersten Vergleich wurde `SearchScript.asFlow()` ergänzt. Für einen
passenden Plan wird beim Übersetzen genau derselbe Typ `SearchFlow` erzeugt,
den der Java-Arm von Hand konfiguriert. Der Interpreter bleibt für die drei
Residuenprogramme aktiv. Das ist eine Zusatzmessung auf denselben Aufgaben.
Die Testwerte waren zu diesem Zeitpunkt bekannt.

Nach dem Hauptversuch führt `bash /absoluter/pfad/zu/typed-search/lower.sh`
in einem separaten Unterordner die drei JVMs erneut aus. Das Skript ändert
ausschließlich die Ausführung der fünf linearen Programme in einer Arbeitskopie
von Probe.java. Jede Ausgabe auf den zurückgehaltenen Zeilen muss auch mit
dem ersten Versuch übereinstimmen. Diese Prüfung und die Gleichheit der
Trainingsprognosen zwischen Java und direktem Plan bestanden.

Die [zwölf zusätzlichen Blöcke](lowered.csv) messen 47,66 CPU-Sekunden
für die manuell konfigurierten Pläne und 42,29 für die aus der DSL erzeugten.
Beide Seiten führen denselben Algorithmus aus. Der Unterschied von 11,27 %
zeigt die Grenzen der Zeitmessung und belegt keinen Geschwindigkeitsvorteil
der Übersetzung. Die reine Kompilierung liegt außerhalb der Messblöcke.
Die kritische Anwendung bleibt das Teilen teurer erster Schritte zwischen
mehreren Varianten.
