# Linux-Threadzeiten in OpenJDK

Messnotizen vom 21. Dezember 2026 für Regelsuche. Linux x86-64, vier Java-Builds. Die Laufzeitumgebung steht in versions.txt. Kein Benchmarkwert ist eine garantierte Eigenschaft der jeweiligen Java-Version.

## Was beobachtet wurde

Die User-Zeit des aktuellen Plattformthreads änderte sich bei CPU-Arbeit in den drei neueren Builds typischerweise etwa alle 4 ms. Der Kernel meldete dafür 4.000.000 ns nominelle Auflösung. Die Gesamtzeit meldete 1 ns. Diese Angabe garantiert keine Messgenauigkeit. Das exportierte USER_HZ von 100 ist eine andere Größe als CONFIG_HZ=250.

| Java | Kontrollmessungen User-Zeit | Außerhalb des nativen VIRT-Intervalls | Median des Abstands mit Rechenarbeit |
|---|---:|---:|---:|
| 21.0.13.1 | 263.168 | 263.168 | 16,019 ms |
| 25.0.5.1 | 1.276.098 | 0 | 4,001 ms |
| 27.0.1.1 | 1.491.145 | 0 | 4,001 ms |
| 28 EA+29 | 1.529.080 | 0 | 4,001 ms |

Java 21 ist eine Negativkontrolle. Der ältere Zugriff auf das proc-Dateisystem verwendet eine andere Darstellung und Zeitabrechnung. Die dort beobachteten Sprünge von 10 ms sind Zuwächse des Zählers. Der Abstand von rund 16 ms ist die verstrichene Zeit zwischen beobachteten Änderungen. Auch bei neueren Builds sind beide Größen verschieden. Die Tabelle verwendet den Median der drei Fenstermediane. Jede Version lief pro Testprogramm in einer JVM. Die Messung belegt den Zugriffspfad, keine Leistungsrangfolge.

## Reproduktion

Unter Linux x86-64 mit GCC, Python 3, JDK 25 samt JNI-Headern und den Java-Laufzeiten die Variablen J21, J25, J27 und J28 auf absolute Installationsverzeichnisse setzen. Mit `bash replay.sh /tmp/new-clock-run` ein neues Ergebnisverzeichnis erzeugen. Das Skript überschreibt die mitgelieferten Messdaten nicht.

- samples.csv ohne Kopfzeile enthält JDK, Runde, Typ (0 User, 1 Gesamt), Abfragen, Werte außerhalb der nativen Klammer, maximale Abweichung in ns, positive native Zuwächse, negative native Zuwächse, Minimum/oberer Median/Maximum der positiven nativen Zuwächse in ns. Fünf Fenster je 250 ms pro Typ nach einem Aufwärmdurchgang. Die Linux-Uhr -3 bezeichnet die User-Uhr des aktuellen Threads. Die JNI-Abfragen unmittelbar vor und nach dem MXBean-Aufruf begrenzen dessen möglichen Wert bei gleicher Zeitquelle. Die native Abfrage selbst beeinflusst die Zeitabrechnung.
- update.csv enthält JDK, Runde, Zahl der Recheniterationen je Abfrage, Abfragen, Änderungen, oberer Median der positiven Zuwächse, oberer Median der verstrichenen Abstände zwischen Änderungen, größter Abstand und Summe der positiven Zuwächse. Alle Zeiten in ns. Drei Fenster zu je 400 ms pro Variante nach einem Aufwärmdurchgang. Die erste beobachtete Änderung kann einen Teilabstand enthalten. Die Recheniteration ist keine festgelegte Zahl von Maschinenbefehlen.
- resolution.txt enthält die lokalen Kernelangaben. Hochfrequentes Abfragen selbst verbraucht Systemzeit. Der User-Zähler muss nicht bei jedem Tick steigen. Taktung und Virtualisierung anderer Rechner können abweichen.

## Quellpfade

- [JDK-6435126 betrifft Windows](https://bugs.openjdk.org/browse/JDK-6435126) und die Option ForceTimeHighResolution. Status Won’t Fix.
- [OpenJDK-Änderung 8372584](https://github.com/openjdk/jdk/commit/858d2e434dd4eb8aa94784bb1cd115554eec5dff) und [Rückportierung nach 25u](https://github.com/openjdk/jdk25u/commit/864929f68c62a4640ab5b6680d0b5892f3a98929).
- [JDK 21.0.13.1](https://github.com/openjdk/jdk21u/blob/jdk-21.0.13.1%2B2/src/hotspot/os/linux/os_linux.cpp#L5372-L5432) und [25.0.4](https://github.com/openjdk/jdk25u/blob/jdk-25.0.4%2B7/src/hotspot/os/linux/os_linux.cpp#L5163-L5222) lesen die User-Zeit aus proc.
- [Temurin 25.0.5.1](https://github.com/adoptium/jdk25u/blob/1513e3f76ff3/src/hotspot/os/linux/os_linux.cpp#L5185-L5255), [27.0.1.1](https://github.com/openjdk/jdk27u/blob/03d8fb0da157/src/hotspot/os/linux/os_linux.cpp#L5112-L5183) und [28 EA+29](https://github.com/openjdk/jdk/blob/86090ad3b932/src/hotspot/os/linux/os_linux.cpp#L5139-L5210) verwenden clock_gettime.
- [ThreadImpl.c](https://github.com/openjdk/jdk/blob/86090ad3b932/src/java.management/share/native/libmanagement/ThreadImpl.c#L68-L87) und [management.cpp](https://github.com/openjdk/jdk/blob/86090ad3b932/src/hotspot/share/services/management.cpp#L2217-L2235) reichen die Auswahl des Zählers weiter.
- Linux 6.18.64 [Auflösung und Abfrage](https://github.com/gregkh/linux/blob/v6.18.64/kernel/time/posix-cpu-timers.c#L160-L211), [Tick-Abrechnung](https://github.com/gregkh/linux/blob/v6.18.64/kernel/sched/cputime.c#L475-L501), [task_cputime](https://github.com/gregkh/linux/blob/v6.18.64/kernel/sched/cputime.c#L844-L881), [Scheduler-Laufzeit](https://github.com/gregkh/linux/blob/v6.18.64/kernel/sched/core.c#L5509-L5546) und [getrusage](https://github.com/gregkh/linux/blob/v6.18.64/kernel/sys.c#L1864-L1866). Die Linux-Quellen beziehen sich auf das passende Stable-Tag. Lokale Kerneländerungen sind nicht ausgeschlossen.

## Replikation und Messstrategie

Die erste Serie liegt in samples.csv und update.csv. Die zweite Serie unter
replication/ enthält 4.526.308 weitere User-Abfragen der drei neueren JDKs
ohne Abweichung von der nativen Klammer. timeline.csv stammt aus der zweiten
Serie. Sie enthält nach einem Aufwärmdurchgang drei Durchgänge je JDK mit
801 Messpunkten in 80 ms. Die Sollabstände sind 100 µs. Die Grafik verwendet
die beobachteten Zeiten. Alle Zeiten sind Differenzen zum Beginn des Durchgangs.
Bei langen Unterbrechungen können mehrere Abfragen unmittelbar aufeinanderfolgen.

```sh
bash replay.sh /tmp/new-clock-run
python3 verify.py /tmp/new-clock-run
bash windows.sh /path/to/JavaReedSolomon /tmp/new-windows
```

Die letzte Zeile verwendet den [festgelegten Backblaze-Stand](../README.md).
Sie kompiliert den echten Regelsuche-Adapter und BenchmarkTiming aus
regelsuche-benchmarks, verifiziert die Parität und prüft je JDK beide
JFR-Ereignisse. Die protokollierten Ergebnisse stehen in replication/windows.txt.
Die Läufe mit JFR dienen der Funktionsprüfung. Sie sind kein Durchsatzvergleich.

Die CLI-Option `--native-scalar-diagnostics` schreibt zusätzlich
`aggregateTiming` für das gesamte Panel einschließlich Vorbereitung der
Einzelfälle, Beobachtungen und Prüfungen. Die einzelnen Zeitgrenzen
bleiben auf System.nanoTime() beschränkt. Der JFR-Ereignisname lautet
`de.regelsuche.BenchmarkWindow`. Bei aktiviertem JFR kann das Fenster mit
jdk.Compilation und jdk.GarbageCollection zeitlich verglichen werden.

- CURRENT_THREAD erfasst den aktuellen Plattformthread. Bei virtuellen
  Threads werden keine Trägerzeiten zugerechnet. PROCESS setzt voraus,
  dass der Aufrufer alle parallelen Arbeiten vor der Rückgabe beendet.
  Die Prozesszeit schließt JVM-Hintergrundarbeit ein.
- Die User-Zeit erscheint erst ab 100 ms gemessener Thread-CPU-Zeit.
  Dies ist eine vorsichtige Berichtsgrenze, keine Zusicherung der Genauigkeit.
  Fehlende, rückläufige oder inkonsistente Zähler erscheinen als null.
  Die Messung schaltet deaktivierte Thread-Zähler nicht eigenmächtig ein.
- Die optionale Systemzeit stammt aus getrusage(RUSAGE_THREAD) über einen
  explizit übergebenen Linux-Sensor. Der normale Java-Aufruf kommt ohne JNI
  aus und liefert dafür null. Die Differenz aus CPU- und User-Zeit wird
  nie als Systemzeit ausgegeben.
- GC- und Kompilierungszähler gelten für die JVM. Die Messpunkte liegen
  kurz außerhalb des Zeitfensters. Weder Zählersummen noch JFR-Ereignisse
  weisen eine bestimmte Verzögerung kausal nach.
