# Rekurrenzen aus Brüchen lernen

Der Java-25-Aufruf `RegelsucheDiscovery.discoverRationalPolynomialRecurrence` akzeptiert Folgen gekürzter rationaler Zahlen vom vorhandenen Typ `ExactRational`. Jede Folge hat einen ganzzahligen Anfangsindex und einen ganzzahligen Parameter. Mehrere Folgen können verschiedene Parameter und Anfangswerte haben. Der Aufruf liefert denselben Typ für das Ergebnis und denselben polynomialen Operator wie die [Suche mit ganzzahligen Beobachtungen](../index-recurrences/README.md). Eine Prognose aus rationalen Werten erfolgt über `model.predictRational`.

```java
var werte = IntStream.rangeClosed(1, 10)
        .mapToObj(n -> new ExactRational(BigInteger.ONE, BigInteger.valueOf(n)))
        .toList();
var reihe = new RationalRecurrences.Sample(BigInteger.ZERO, 1, werte);
var grenzen = new PolynomialRecurrences.Limits(1, 1, 0, 100_000L, 256);
var befund = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(reihe), grenzen);
var naechster = befund.model().orElseThrow()
        .predictRational(10, BigInteger.ZERO, List.of(werte.getLast()));
// VALUE, exakt 1/11
```

## Darstellung und Grenzen

Jedes Fenster der Ordnung r liefert eine homogene Gleichung aus r+1 beobachteten Werten. Multipliziert man deren Zähler mit den passenden Faktoren des kleinsten gemeinsamen Nenners, erhält man eine ganzzahlige Gleichung mit demselben Lösungsraum. Der Sucher berechnet den gemeinsamen Nenner für jede einzelne Fensterzeile. Damit kann er beispielsweise die Folge 1/2, 1/3, …, 1/64 bei einem 52-Bit-Limit verarbeiten, obwohl das kleinste gemeinsame Vielfache aller Nenner dieser Reihe über 52 Bit benötigt.

Die Suche nutzt die vorhandene Rangbestimmung, Modellauswahl und Prüfung am reservierten Schlussfenster. Sie belastet das gleiche Arbeitsbudget auch für ggT, Divisionen und Multiplikationen beim Beseitigen der Nenner. Die Bitgrenze gilt für die Eingabezähler und -nenner, lokale gemeinsame Nenner, skalierte Fensterwerte, Zwischenwerte der Elimination sowie Prognoserechnungen. Damit kann ein Lauf auch dann `LIMIT_REACHED` ergeben, wenn der vollständig vereinfachte Endwert noch unter die Grenze fiele. Jeder Prognoseaufruf erhält ein eigenes Budget gemäß den beim Fit angegebenen Grenzen. `predictRational` unterscheidet einen exakten Wert, einen verschwindenden Führungskoeffizienten und eine erschöpfte Grenze. Für einen rationalen Nachfolger kürzt es den Zähler mit beiden Nennerfaktoren, bevor es sie multipliziert. Die Ganzzahlmethode `predict` meldet bei einer echten Bruchprognose weiterhin `NON_INTEGRAL`.

## Transfer auf gewöhnliche Laguerre-Polynome

Die [ersten drei DLMF-Familien](../dlmf-recurrences/README.md) sowie die Wahl der Laguerre-Familie und die Voruntersuchung waren bei der Implementierung bekannt. Dieser nachträgliche Transfercheck erfasst eine zusätzliche Familie. Die Eingabe enthält die gewöhnlichen Werte von Lₙ(x) in ihrer publizierten Normierung einschließlich echter Brüche. Namen, Fakultätsfaktoren und Literaturregeln werden dem Sucher nicht übergeben.

Der Versuch übernimmt Datengröße, Parameteraufteilung und Suchgrenzen des früheren DLMF-Versuchs. Bei x ∈ {−3, −1, 0, 2, 4} erhält der Sucher je zwölf Werte ab n=0. Die Grenzen sind Ordnung 2, Indexgrad 2, Parametergrad 1, 100 Millionen Arbeitseinheiten und 32.768 Bit. Eine unabhängige endliche Summe erzeugt Eingaben und Sollwerte,

\[
L_n(x)=\sum_{j=0}^n\binom{n}{j}\frac{(-x)^j}{j!}.
\]

Der SDK-Fit verbraucht einschließlich Fensterumrechnung 31.379 Arbeitseinheiten. Er findet den Operator der Ordnung zwei und der Grade eins in n und x. Seine drei Koeffizienten stimmen exakt mit der publizierten Laguerre-Rekurrenz für α=0 überein,

\[
(n+2)L_{n+2}(x)=(2n+3-x)L_{n+1}(x)-(n+1)L_n(x).
\]

Der Führungskoeffizient n+2 ist für alle ganzen n≥0 positiv. Die Rekurrenz und die Startwerte L₀(x)=1 sowie L₁(x)=1−x legen damit die Folge in diesem Bereich fest. Der Vergleich mit der publizierten Gleichung erfolgt nach der Modellwahl. [Endliche Laguerre-Summe, DLMF 18.5.12](https://dlmf.nist.gov/18.5.E12) · [Dreigliedrige Rekurrenzen, DLMF Tabelle 18.9.1](https://dlmf.nist.gov/18.9.T1)

| Prüfung | Eingabe | Exakte Prognosen |
| --- | --- | ---: |
| Neue Indizes bei den fünf Trainingsparametern | n=0 bis 11 | 55/55 für n=12 bis 22 |
| Neue Parameter x ∈ {−4, 1, 3} | jeweils nur L₀ und L₁ | 63/63 für n=2 bis 22 |

Das Modell wird einmal bestimmt. Danach verwendet es beim schrittweisen Fortsetzen seine eigenen Vorhersagen. Weitere Tests verändern ein reserviertes Schlussglied, erzwingen einen singulären Index und erschöpfen Arbeits- oder Bitgrenzen.

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=RationalRecurrenceDiscoveryTest,PolynomialRecurrencesTest,DlmfPolynomialRecurrenceTest,OeisBlindRecurrencePanelTest,RamanujanRecurrenceDiscoveryTest -Dsurefire.failIfNoSpecifiedTests=false
```

[SDK-Integrationstest](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RationalRecurrenceDiscoveryTest.java)
