# Hardwarezyklen je Kodierung auf GitHub Actions

Stand 22. Dezember 2026. Die [lokale Diagnose](COUNTERS.md) gilt für die damalige VM. Der CI-Job `parity-counters` prüft den Zugriff auf jeder neuen VM vor dem Benchmark.

## Messung

JMH 1.37, `qualification.Measure.encode`, ein Worker, zwei logische CPUs im Affinitätsbereich, G1, 256 MiB Heap, drei frische JVMs je Variante, je 20 × 1 s Aufwärmung und 6 × 1 s Messung. Eine Operation kodiert 17 × 4096 Byte in drei Paritätsteile. Die Aufbauphase bleibt außerhalb der Zeitmessung. Der Langzeitbenchmark mit variabler Gruppengröße ist dafür ungeeignet.

[hosted.csv](hosted.csv) enthält die JMH-Ergebnistabellen mit den von JMH ausgewiesenen 99,9-%-Fehlerhalbbreiten. [wall.csv](wall.csv) enthält die einzelnen Zeitwerte in µs pro Operation. 18 Zeitwerte stammen aus drei JVMs. Die Zähler haben jeweils nur drei Beobachtungen. Die sekundären Rohdatenfelder im JMH-JSON sind leer. Insbesondere die Streuung der Cache-Misses erlaubt keine belastbare Erklärung durch Cache-Effekte.

| Lauf auf Neoverse N2 | Variante | µs/op | Zyklen/op | Befehle/op |
|---|---|---:|---:|---:|
| [25.0.5.1+2](https://github.com/carstenartur/Regelsuche/actions/runs/51179999212/job/158071714759) | Packed | 44,506 | 151158 | 724324 |
| 25 | VectorShared | 60,637 | 205964 | 450710 |
| [28-ea+29-2360](https://github.com/carstenartur/Regelsuche/actions/runs/51180582893/job/158073782405) | Packed | 41,113 | 139717 | 634412 |
| 28 EA | VectorShared | 60,692 | 206222 | 455000 |
| [28 EA Wiederholung](https://github.com/carstenartur/Regelsuche/actions/runs/51181108902/job/158075552795) | Packed | 41,133 | 139712 | 634374 |
| 28 EA Wiederholung | VectorShared | 60,695 | 206224 | 454966 |

Die ersten beiden Vergleiche zeigen für VectorShared 36,3 % bzw. 47,6 % mehr Zyklen. Unter 28 EA sinkt die Zahl der Befehle pro Zyklus von 4,54 auf 2,21. Das beschreibt den Unterschied, erklärt aber keine mikroarchitektonische Ursache. Die Läufe auf verschiedenen VMs isolieren keinen JDK-Effekt. Bei gleichbleibenden warmen Kosten pro Aufruf kann VectorShared auf diesem System zusätzliche Aufbaukosten bei dieser Größe nicht amortisieren. Ein Kaltstart oder ein Übergang wurde hier nicht gemessen.

## Wiederholen

CI nach Verfügbarkeit auf dem Standardbranch manuell mit parity_jdk 25 oder 28 starten. Die ursprünglichen Läufe nutzten einen separaten Workflow. Die Grafik bezieht sich auf den ersten Lauf je JDK. [hosted.sh](hosted.sh) prüft jedes Ereignis einzeln. Falls nötig erhält nur eine temporäre Kopie des Systemprogramms perf in einem privaten Verzeichnis CAP_PERFMON. Die JVM läuft ohne Rootrechte. Der Kernelparameter bleibt unverändert. Ein Wrapper ergänzt bei ereignislosen perf-stat-Proben cycles:u, weil die implizite Ereignisgruppe auf ARM scheitern kann. [perfnorm.sh](perfnorm.sh) übergibt die expliziten Ereignisse an JMH. Die gezählten User-Mode-Ereignisse des JVM-Prozesses können auch JIT und GC enthalten. Keine Umrechnung einer Zeit oder Taktfrequenz in Zyklen.

Die Artefakte parity-counters-* enthalten Probe und Hostdaten, bei erfolgreicher Messung auch JMH-Log und JSON. NO_HARDWARE_CYCLES bedeutet fehlende Messwerte. Auf x64 lieferten [Xeon Platinum 8573C](https://github.com/carstenartur/Regelsuche/actions/runs/51179999212/job/158071714038) und [EPYC 7763](https://github.com/carstenartur/Regelsuche/actions/runs/51181108902/job/158075552293) keine verwertbaren Zyklen. Auf einem [Xeon 6975P-C](https://github.com/carstenartur/Regelsuche/actions/runs/51180582893/job/158073783164) gelang die Probe, der Download der Abhängigkeiten scheiterte mit HTTP 429. Der Folgelauf enthält einen Mirror als Ausweichquelle.
