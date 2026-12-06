# Index und Parameter einer exakten Rekurrenz entdecken

Der öffentliche Java-25-Aufruf `RegelsucheDiscovery.discoverPolynomialRecurrence` verarbeitet aufeinanderfolgende ganze Zahlen mit bekanntem Anfangsindex. Mehrere Reihen dürfen verschiedene ganzzahlige Parameter und Anfangswerte haben. Gesucht wird ein gemeinsames Gesetz

\[
\sum_{j=0}^{r}p_j(n,x)a_{n+j}(x)=0.
\]

Der Index n bezeichnet das erste Folgenglied eines Fensters, x den konstanten Parameter der jeweiligen Reihe. Die Suchgrenzen legen Ordnung, Grade in n und x, Arbeit und Bitlänge fest. Grad null in beiden Variablen liefert eine Suche nach konstanten Koeffizienten mit denselben Eingaben. `discoverSequenceSpectrum` steht für die bisherige Spektralanalyse mit Faktorisierung weiter zur Verfügung.

```java
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.math.BigInteger;
import java.util.List;

var werte = List.of(1, 1, 2, 5, 14, 42, 132, 429, 1430, 4862).stream()
        .map(v -> BigInteger.valueOf(v)).toList();
var reihe = new PolynomialRecurrences.Sample(BigInteger.ZERO, 0, werte);
var grenzen = new PolynomialRecurrences.Limits(2, 2, 0, 1_000_000, 4096);
var befund = RegelsucheDiscovery.discoverPolynomialRecurrence(List.of(reihe), grenzen);
var modell = befund.model().orElseThrow();
var naechsterWert = modell.predict(9, BigInteger.ZERO, List.of(werte.getLast()));
// VALUE, 16796. Das Modell hat Ordnung eins.
```

Für diese Catalan-Zahlen gilt (n+2)a[n+1]=(4n+2)a[n]. `coefficient(j,i,k)` gibt den ganzzahligen Koeffizienten von n^i x^k bei Verschiebung j zurück. Gemeinsam mit der Ordnung und den beiden Graden lässt sich der gewählte Operator vollständig wiedergeben. Bei einer Suche über mehrere Parameter werden die Zahlenreihen einzeln behandelt. Fenster laufen niemals über das Ende einer Reihe hinaus.

## Auswahl, Prüfung und Kosten

Die Suche ordnet Modelle nach der Anzahl unbekannter Koeffizienten und bei Gleichstand nach Ordnung und Graden. Sie baut für jedes Modell ein exaktes homogenes lineares Gleichungssystem auf. Aus jeder ausreichend langen Reihe bleibt das letzte Fenster für die interne Prüfung zurück. Nur ein eindimensionaler Lösungsraum bestimmt einen Kandidaten bis auf einen Faktor. Die Koeffizienten werden als teilerfremde ganze Zahlen mit einheitlicher Orientierung ausgegeben. Die äußeren Verschiebungen müssen vertreten sein. Alle Originalfenster müssen die Gleichung exakt erfüllen und mindestens ein zurückgehaltenes Schlussfenster muss eine überprüfbare Vorhersage ermöglichen.

`FOUND` beschreibt ein an diesen endlichen Daten geprüftes Modell. `NO_MATCH` meldet eine abgeschlossene Suche innerhalb der angegebenen Grenzen. `LIMIT_REACHED` meldet einen Abbruch durch Arbeits- oder Bitgrenze oder eine Thread-Unterbrechung. Für die Arbeit werden deterministische Rechenoperationen mit einem von der Operandengröße abhängigen Gewicht gezählt. `work()` ermöglicht Vergleiche innerhalb dieses Suchers. Die maximale Breite des Gleichungssystems beträgt 512 Spalten. Eine Vorhersage hat ein eigenes Budget gemäß den Modellgrenzen. Sie unterscheidet einen ganzzahligen Wert, eine Nullstelle des Führungskoeffizienten, eine nichtganzzahlige Fortsetzung und ein erreichtes Arbeitslimit.

Bei einer externen Auswertung wird das Modell vor der ersten freigegebenen Fortsetzung festgehalten. Alle weiteren Fenster verwenden seine eigenen Vorhersagen. Für ganzzahlige Werte mit Formel in n und x lässt sich anschließend eine veröffentlichte Rekurrenz Koeffizient für Koeffizient vergleichen. Die Identifikation einer unendlichen Folge erfordert darüber hinaus passende Anfangsdaten und einen wohldefinierten Rekursionsschritt im beanspruchten Bereich. [Auswertung an einer veröffentlichten Rekurrenz und analytischer Konvergenzbeleg](../ramanujan-recurrences/README.md)
