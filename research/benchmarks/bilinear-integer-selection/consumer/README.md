# Quadratwurzeln im Bouncy-Castle-Verbraucher

Bei `Fp2Element.sqrtOrNull()` allokierte die unveränderte Bouncy-Castle-Implementierung in allen drei JVMs im Median **1.881.073 Byte je Aufruf**. Der vom SDK statisch gewählte Drei-Produkt-Plan benötigte **1.944.822 Byte**. Die optionale Kalibrierung wählte jeweils die unveränderte Implementierung. Beim häufig aufgerufenen Feldprodukt wirkt sich die Entscheidung über Modularpotenzierung und Quadratwurzel bis zum vollständigen Anwendungsergebnis aus. [Einzelmessungen](results.tsv)

| JVM | Paarweise rotierte Messreihen, Median in ms je Quadratwurzel (original / statisch / kalibriert) | Suche und Kalibrierung | Einmalig allokiert | Rechnerische Amortisation in Aufrufen gegenüber statischem Plan, nach allokierten Bytes |
| --- | --- | --- | --- | --- |
| 1 | 1,861 / 1,947 / 1,866 | 227 ms | 54.502.848 B | 855 |
| 2 | 1,918 / 1,919 / 1,895 | 289 ms | 53.838.912 B | 845 |
| 3 | 1,967 / 2,024 / 1,996 | 248 ms | 60.975.984 B | 957 |

Der Schwellenwert ist die einmalige Allokation geteilt durch die stationäre Allokationsdifferenz von 63.749,875 Byte und aufgerundet. Gegenüber direkter Verwendung der Originalbibliothek benötigt die Kalibrierung zusätzliche Arbeit und wählt anschließend denselben Code. Hier gibt es keinen Amortisationspunkt gegenüber dem Original. Für die Latenz wird aus den drei geteilten JVM-Messreihen kein robuster Schwellenwert abgeleitet. Die Messung betrifft öffentlichen Benchmark-Input und die Kosten, sie qualifiziert keine kryptografische Implementierung für den Einsatz.

## Vergleich und Reproduktion

Der direkte Zweig führt `sqrtOrNull()` aus dem veröffentlichten `bcprov-jdk18on:1.85.2` aus. Für den zweiten Zweig liest der Versuchsaufbau die Originalklasse aus dem zugehörigen Maven-Quellarchiv und kontrolliert die SHA-256 des Quelltextes. In einer isolierten Kopie ersetzt er ausschließlich die Multiplikationsformel durch den direkt auf Komponenten umgeschriebenen SDK-Ausdruck und verwendet dieselbe Feldkonstante. Die Quadratwurzel, Modularpotenzierung und Quadrierung bleiben die Originalalgorithmen. Es erfolgt keine Änderung an der verwendeten Bibliothek. Beide Fassungen lieferten für sämtliche verglichenen Eingaben dieselben Feldkomponenten bzw. dasselbe Fehlen einer Wurzel. Zur Hälfte bestehen die Eingaben aus zufällig gewählten und anschließend quadrierten Elementen, die andere Hälfte wird direkt zufällig erzeugt.

Die Kalibrierung läuft nach JVM-Aufwärmung einmal für die gesamte Reihe. Ihre Kosten enthalten die Erzeugung des Trainingsstapels, die SDK-Suche und 640 Multiplikationen bei der Messung. Die Generierung und Kompilierung des statischen Ersatzes erfolgen vorab. Alle drei Arme verarbeiten dieselben 64 anschließend erzeugten Testoperanden je Runde. Sechs wechselnde Reihenfolgen und drei neue JVMs trennen die Messungen. Eingabekonvertierung und Vorabprüfung beider Arme finden außerhalb der Zeitmessung statt.

Mit Java 25 und Maven aus dem Projektstamm:

```bash
mvn -pl regelsuche-optimization-sdk -am compile
mvn dependency:get -Dartifact=org.bouncycastle:bcprov-jdk18on:1.85.2:jar:sources
mvn dependency:get -Dartifact=org.bouncycastle:bcprov-jdk18on:1.85.2
bash research/benchmarks/bilinear-integer-selection/consumer/run.sh /tmp/field-consumer
```
