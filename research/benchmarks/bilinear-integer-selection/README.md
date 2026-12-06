# Gemessene Kosten der ganzzahligen Planauswahl

Der Versuch vergleicht den direkten Java-Rechenweg, den [früheren ersten gefundenen Plan](../bilinear-form-transfer/README.md) und die Auswahl des ganzzahligen SDKs. Die vier vorab festgelegten Aufgaben sind Zweiterm-Faltungen mit 256, 2048 und 8192 Bit sowie die beiden Ausgaben von `Fp2Element.mul` bei der Feldbreite von 381 Bit. Diese Aufgaben waren bereits aus der Entwicklung bekannt. Die Zeitmessung bewertet die ausgeführten Pläne. Erwerb und Wiederverwendung von Wissen erfordern einen [separaten Versuch](../bilinear-form-transfer/product-reuse.md).

## Protokoll

Der SDK-Aufruf erhält vier als Obergrenze für Produkte, höchstens 5.000 untersuchte Teilmengen, 100 Millionen Arbeitseinheiten, 100.000 Zellen und 60 s. Die Zahlen wurden vor Sichtung der neuen Messwerte festgelegt. Das Bitprofil verwendet die jeweilige Eingabebreite für alle vier Koeffizienten. Die Auswahl erfolgt vor der Messung. Der Renderer schreibt die vom SDK gewählten Operationsschritte und Ausgabeslots in ihrer vorgegebenen Reihenfolge in Java-Quelltext. Der ursprüngliche Ersttreffer wird mit demselben früheren Renderer reproduziert und sein generierter Code per SHA-256 an das aufgezeichnete frühere Ergebnis gebunden.

Alle drei Rechenkerne liefern ein Array mit exakten Ganzzahlen. Dieselbe Funktion reduziert beim Feldfall anschließend beide Ausgaben. Pro Fork vergleicht eine ungemessene Kontrolle alle Rohwerte der drei Varianten auf denselben 64 rotierenden Operandenpaaren und 81 Randfällen. Im Feldfall prüft sie zusätzlich alle reduzierten Werte gegen das veröffentlichte Bouncy-Castle-Artefakt `bcprov-jdk18on:1.85.2`. Der Zeitvergleich betrifft den arithmetischen Kern in derselben Arrayschnittstelle.

JMH 1.37, ein Messthread, drei JVM-Forks je Arm und Aufgabe. Pro Fork drei Aufwärm- und fünf Messintervalle von 500 ms. Heap 128–256 MiB. Der JMH-GC-Profiler erfasst normalisierte Allokation pro Aufruf. JIT, Speicherverwaltung und Auslastung der gemeinsam genutzten Maschine beeinflussen die Zeiten.

## Reproduktion

Mit JDK 25 und Maven in einem vollständigen Checkout:

```sh
mvn --batch-mode --no-transfer-progress -pl regelsuche-optimization-sdk -am -DskipTests install
bash research/benchmarks/bilinear-integer-selection/run.sh /tmp/bilinear-selection-results
```

Für vorbereitete Offline-Systeme kann `BILINEAR_BENCH_CLASSPATH` die gleichen Abhängigkeiten aus dem [Benchmark-POM](../bilinear-form-transfer/pom.xml) bereitstellen. Das Skript legt den erzeugten Java-Code, die Auswahlprotokolle und die JMH-Rohdaten im gewählten Ausgabeverzeichnis ab.

## Auswahl

Die [protokollierte Auswahl](selection.txt) schöpfte beide endlichen Formenkataloge aus. Bei der Faltung untersuchte sie 2.380 Teilmengen je Breite, bei der Feldrechnung 2.500. Der [erzeugte Quelltext](selected-source.txt) zeigt bei 256 Bit die vier direkten Produkte. Bei den beiden größeren Faltungen teilt der gewählte Plan drei Produkte und berechnet den Mittelkoeffizienten als `p2.subtract(p0.add(p1))`. Im Feldfall bildet er `u=a*(c+d)`, `v=b*(c-d)` und `w=(a+b)*d`. Daraus folgen die beiden Ausgaben `u-w` und `v+w`.

Die Messspalte »Auswahl« führt `selected()` aus, also den Plan mit dem niedrigsten geschätzten Rechenaufwand bei der gegebenen Breite. Die zusätzliche SDK-Auswahl `preferredWithoutAllocationIncrease()` ergab für alle vier Fälle exakt dieselben Schritte und Ausgabeslots wie die direkt berechnete SDK-Ausgangslösung. Die Spalte »Direkt« misst die handgeschriebene direkte Formel. Die logischen Speichergrößen des Modells und die vom JVM-Profiler gemessenen Bytezahlen verwenden unterschiedliche Einheiten.

## Ergebnisse

Die Tabelle zeigt die JMH-Zeit pro Aufruf in ns (Mittelwert ± 99,9-%-Fehlerhalbbreite) und die normalisierte Allokation in B/Aufruf. Die [JMH-Rohdaten](results.json.gz) enthalten die Einzelmessungen aller Forks.

| Aufgabe | Direkt | Früherer Ersttreffer | Auswahl |
|---|---:|---:|---:|
| Faltung 256 Bit | 199 ± 21 ns · 658 B | 260 ± 43 ns · 971 B | 205 ± 18 ns · 658 B |
| Faltung 2048 Bit | 5646 ± 568 ns · 3065 B | 4749 ± 509 ns · 4353 B | 4742 ± 641 ns · 4353 B |
| Faltung 8192 Bit | 82961 ± 7957 ns · 258543 B | 68586 ± 8493 ns · 200246 B | 64682 ± 5063 ns · 200206 B |
| Fp2 381 Bit | 1403 ± 166 ns · 1953 B | 1457 ± 249 ns · 2201 B | 1516 ± 238 ns · 2113 B |

Bei der Faltung mit 256 Bit stellt die Auswahl die niedrige Allokation des direkten Verfahrens wieder her. Mit 8192 Bit lag ihr Zeitmittel 22 % unter der direkten Formel. Alle drei ausgewählten Fork-Mittel (64.743, 64.151 und 65.153 ns) lagen unter den direkten (88.057, 80.033 und 80.792 ns). Die Fehlerintervalle der ausgewählten und der früheren Drei-Produkt-Fassung überschneiden sich. Die große Faltung zeigt zudem, dass interne temporäre Daten einer JVM-Multiplikation die gemessene Allokation erheblich beeinflussen können.

Für die Feldrechnung wählt das Rechenkostenmodell drei Produkte. Die Wahl spart 88 B/Aufruf gegenüber dem früheren Ersttreffer und verwendet 160 B mehr als die direkte Formel. Ein Laufzeitvorteil gegenüber den vier direkten Produkten ist bei 381 Bit nicht belegt. Eine Änderung an einem Bibliotheksaufrufer würde eine separate End-to-End-Messung erfordern.

## Wählt der kanonische Platzbedarf einen günstigen Java-Rechenweg?

Für jeden Fall vergleichen wir die vom SDK bereitgestellte direkte und die nach Rechenkosten gewählte Ausgabeberechnung. Die Java-Pläne werden über ihre Slots in Ausdrücke übersetzt. Alle Ausgaben bilden gemeinsam einen geordneten Wurzelknoten. Dadurch werden auch zwischen den Ausgaben geteilte Werte einmal gezählt. Die Auswahl verwendet die geringere Anzahl Bytes der kanonischen Darstellung. Gleiche Größen bleiben ein Gleichstand. Der wiedererzeugte Java-Quelltext der vier ausgewählten Pläne stimmt byteweise mit der oben gemessenen JMH-Fassung überein.

| Aufgabe | Kanonische Bytes direkt / Auswahl | Folge der Größenwahl für die gemessene Java-Allokation pro Aufruf |
|---|---:|---|
| Faltung 256 Bit | 242 / 242 | Gleicher Plan und 658 B in beiden Armen |
| Faltung 2048 Bit | 242 / 290 | Direkt spart 1.288 B, sein Zeitmittel liegt höher |
| Faltung 8192 Bit | 242 / 290 | Direkt allokiert 58.337 B mehr, sein Zeitmittel liegt ebenfalls höher |
| Bouncy Castle Fp2, 381 Bit | 258 / 306 | Direkt spart 160 B, die Zeitintervalle überlappen |

Damit ist die Darstellungsgröße allein als allgemeine Laufzeit- oder Allokationsregel ungeeignet. Die Ein- und Ausgabebreite entscheidet wesentlich über die Kosten der einzelnen BigInteger-Operationen. Für die beiden großen Faltungen sind sogar die beiden gemessenen Darstellungsgrößen identisch, während die Allokationsentscheidung wechselt. Der Größenvergleich ist neu erhoben. Die Zeit- und Allokationsdaten stammen aus den eingangs beschriebenen JMH-Forks mit identischen Rechenkernen. Die Messung umfasst den Bouncy-Castle-Feldkern und drei Faltungsaufgaben.

JDK 25 und Maven, aus dem Repository-Stamm (bei abweichendem Maven-Cache `MAVEN_REPO_LOCAL` setzen):

```sh
mvn -pl regelsuche-discovery,regelsuche-optimization-sdk -am compile
bash research/benchmarks/bilinear-integer-selection/footprint.sh
```

[Alle Knoten- und Bytezähler](footprint.tsv) · [Unabhängige JMH-Rohdaten](results.json.gz)


## Auswahl mit gemessener Java-Allokation

Für eine Anwendung mit wiederholten Aufrufen kann das SDK die beiden geprüften Rechenpläne auf der tatsächlich verwendeten Implementierung vergleichen. `BilinearProgramSdk.chooseByMeasuredAllocation` nimmt eine bestehende Auswahl und einen Messaufruf für einen festen Eingabestapel entgegen. Fünf Paare wechseln die Ausführungsreihenfolge. Der nach Rechenarbeit ausgewählte Plan benötigt vier strikte Siege, sonst bleibt die direkte Rechnung. Bei gleichen Schritten und Ausgaben entstehen keine Messaufrufe. Fehlt die direkte Rechnung oder ein gültiger Messwert, liefert der Einstieg ein leeres Ergebnis. Das reguläre Kostenmodell bleibt unabhängig von JVM-Zählern.

Die Kalibrierung erhielt 64 Operandenpaare mit Seed 79919. Erst nach der Auswahl wurden zwei getrennte Stapel mit je 128 Operandenpaaren erzeugt (Seeds 91283 und 170141). Jede Konfiguration lief in drei frischen JVMs. Beide Rechenwege stammen aus dem SDK-Renderer. Die Faltungen wurden gegen die direkte Summenformel und die Feldoperation zusätzlich gegen Bouncy Castle 1.85.2 geprüft. Die Tabelle zeigt die mittleren, vom ausführenden Thread auf den getrennten Stapeln allokierten Bytes je Aufruf. Bei 381 Bit sind beide modularen Reduktionen enthalten. Die beiden Samen werden in jedem Fork wiederholt.

| Anwendung | Direkt (B) | Nach modellierter Rechenarbeit (B) | Wahl nach Kalibrierung |
|---|---:|---:|---|
| Faltung 256 Bit | 660 | 660 | Identische Schritte |
| Fp2 381 Bit | 1947 | 2107 | Direkt |
| Faltung 512 Bit | 996 | 1457 | Direkt |
| Faltung 1024 Bit | 1705 | 2434 | Direkt |
| Faltung 2048 Bit | 3052 | 4423 | Direkt |
| Faltung 3072 Bit | 31072 | 25645 | Drei Produkte |
| Faltung 4096 Bit | 40036 | 33073 | Drei Produkte |
| Faltung 8192 Bit | 258324 | 199815 | Drei Produkte |

Alle drei JVMs trafen dieselbe Wahl je Profil. Sie entschied bei allen sieben unterschiedlichen Planpaaren auf beiden getrennten Stapeln zugunsten des Arms mit weniger gemessenen Bytes. Das Experiment misst Allokation. Für Latenz und andere JVMs, Operandenverteilungen oder Backends ist eine eigene Messung erforderlich. Die Kosten für Suche, JIT-Aufwärmen und Kalibrierung sind separat zu tragen. Für ein verschiedenes Planpaar wurden nach dem Aufwärmen 640 Kernaufrufe bezahlt, für ein identisches Paar null. Die acht Profile stammen aus zwei Aufgabenfamilien.

Die [Rohmessungen](allocation.tsv) enthalten alle zehn Kalibrierwerte je unterschiedlichem Planpaar und die getrennten Testsummen. Für eine Reproduktion nach der Kompilierung des SDKs und mit dem Bouncy-Castle-Artefakt aus dem Benchmark-POM im Maven-Cache:

```sh
bash research/benchmarks/bilinear-integer-selection/allocation.sh /tmp/bilinear-allocation
```
